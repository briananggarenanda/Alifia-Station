/* Alifia Station Web - logika inti (murni, tanpa DOM) — dipakai browser & tes Node.
   Port dari versi Android: RentalPricing, ringkasan kas, laporan periode, codec backup. */
(function (root) {
  'use strict';

  // ---------- Format ----------
  function formatRupiah(n) {
    n = Math.round(Number(n) || 0);
    const neg = n < 0;
    const s = String(Math.abs(n)).replace(/\B(?=(\d{3})+(?!\d))/g, '.');
    return (neg ? '-Rp' : 'Rp') + s;
  }
  const p2 = (x) => String(x).padStart(2, '0');
  function dateLabel(ms) {
    const d = new Date(ms == null ? Date.now() : ms);
    return d.getFullYear() + '-' + p2(d.getMonth() + 1) + '-' + p2(d.getDate());
  }
  function timeOnly(ms) {
    if (!ms || ms <= 0) return '-';
    const d = new Date(ms);
    return p2(d.getHours()) + ':' + p2(d.getMinutes());
  }
  const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'Mei', 'Jun', 'Jul', 'Agu', 'Sep', 'Okt', 'Nov', 'Des'];
  const DAYS = ['Min', 'Sen', 'Sel', 'Rab', 'Kam', 'Jum', 'Sab'];
  function displayDateTime(ms) {
    if (!ms || ms <= 0) return '-';
    const d = new Date(ms);
    return p2(d.getDate()) + ' ' + MONTHS[d.getMonth()] + ' ' + d.getFullYear() + ' · ' + timeOnly(ms);
  }
  function durationHMS(totalSeconds) {
    const s = Math.max(0, Math.floor(totalSeconds));
    return p2(Math.floor(s / 3600)) + ':' + p2(Math.floor((s % 3600) / 60)) + ':' + p2(s % 60);
  }
  function uuid() {
    if (root.crypto && root.crypto.randomUUID) return root.crypto.randomUUID();
    return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
      const r = (Math.random() * 16) | 0;
      return (c === 'x' ? r : (r & 3) | 8).toString(16);
    });
  }

  // ---------- Tarif rental ----------
  const DEFAULT_RATE_1H = 6000;
  const DEFAULT_RATE_2H = 10000;
  function calculateFee(durationMinutes, rate1Hour, rate2Hours) {
    if (durationMinutes <= 0) return 0;
    const safe1h = Math.max(rate1Hour == null ? DEFAULT_RATE_1H : rate1Hour, 1000);
    const safe2h = Math.max(rate2Hours == null ? DEFAULT_RATE_2H : rate2Hours, safe1h);
    const blocks = Math.floor(durationMinutes / 120);
    const remaining = durationMinutes % 120;
    const blockCost = blocks * safe2h;
    let remainderCost = 0;
    if (remaining !== 0) {
      const raw = (remaining / 60.0) * safe1h;
      const rounded = Math.max(Math.ceil(raw / 500.0) * 500, 1000);
      remainderCost = Math.min(rounded, safe2h);
    }
    return Math.max(blockCost + remainderCost, 1000);
  }
  function calculateOpenFeeMillis(elapsedMillis, rate1Hour, rate2Hours) {
    const minutes = Math.ceil(Math.max(elapsedMillis, 60000) / 60000.0);
    return calculateFee(minutes, rate1Hour, rate2Hours);
  }
  /** Biaya berjalan sebuah monitor (sama dengan calculateOpenRentalFee di Android). */
  function openRentalFee(mon, now, settings) {
    if (!mon.isActive || !(mon.startTimeMillis > 0)) return 0;
    if (mon.isPrepaid) return mon.prepaidAmount;
    const elapsed = Math.max(now - mon.startTimeMillis, 60000);
    const r1 = mon.hourlyRate > 0 ? mon.hourlyRate : settings.ratePs3;
    return calculateOpenFeeMillis(elapsed, r1, settings.ratePs3TwoHours);
  }

  // ---------- Item pesanan ----------
  function orderLineUnitPrice(i) { return i.unitPrice + (i.withAddon && i.addonName ? i.addonPrice : 0); }
  function orderSubtotal(i) { return orderLineUnitPrice(i) * i.quantity; }
  function orderTotalCost(i) { return (i.unitBuyPrice + (i.withAddon && i.addonName ? i.addonCostPrice : 0)) * i.quantity; }
  function orderTitle(i) { return i.withAddon && i.addonName ? i.productName + ' + ' + i.addonName : i.productName; }
  function mergeOrderInto(list, incoming) {
    const idx = list.findIndex((x) => x.productId === incoming.productId && x.withAddon === incoming.withAddon);
    if (idx >= 0) list[idx] = Object.assign({}, list[idx], { quantity: list[idx].quantity + incoming.quantity });
    else list.push(Object.assign({}, incoming));
    return list;
  }
  function parseOrders(json) {
    if (!json) return [];
    try {
      const arr = JSON.parse(json);
      if (!Array.isArray(arr)) return [];
      return arr.map((o) => ({
        productId: o.productId || '', productName: o.productName || '', unitPrice: +o.unitPrice || 0,
        quantity: o.quantity == null ? 1 : +o.quantity, withAddon: !!o.withAddon, addonName: o.addonName || '',
        addonPrice: +o.addonPrice || 0, unitBuyPrice: +o.unitBuyPrice || 0,
        addonIngredientProductId: o.addonIngredientProductId || '', addonCostPrice: +o.addonCostPrice || 0
      }));
    } catch (e) { return []; }
  }
  const encodeOrders = (items) => JSON.stringify(items);

  // ---------- Data awal ----------
  const ID_TELUR = 'prod_21_telur_bahan';
  const ID_ES = 'prod_20_es_batu';
  function P(id, name, category, buy, sell, addonName, addonPrice, sortOrder, ingId, addonCost) {
    return {
      id, name, category, buyPrice: buy, sellPrice: sell, stock: 0, addonName: addonName || '', addonPrice: addonPrice || 0,
      sortOrder, addonIngredientProductId: ingId || '', addonCostPrice: addonCost || 0, totalSoldQty: 0
    };
  }
  function starterProducts() {
    return [
      P('prod_01_indomie', 'INDOMIE', 'Makanan', 3500, 7000, 'Telur', 5000, 1, ID_TELUR, 2500),
      P('prod_02_indomie_goreng', 'INDOMIE GORENG', 'Makanan', 3500, 7000, 'Telur', 5000, 2, ID_TELUR, 2500),
      P('prod_03_gday_merah', 'G.DAY MERAH', 'Minuman', 2000, 5000, 'Es', 1000, 3, ID_ES, 500),
      P('prod_04_gday_capp', 'G.DAY CAPPUCCINO', 'Minuman', 2500, 6000, 'Es', 1000, 4, ID_ES, 500),
      P('prod_05_kapal_api', 'KAPAL API', 'Minuman', 1800, 4000, '', 0, 5),
      P('prod_06_kopi_abc', 'KOPI ABC SUSU', 'Minuman', 2000, 5000, 'Es', 1000, 6, ID_ES, 500),
      P('prod_07_nutrisari', 'NUTRISARI', 'Minuman', 1700, 4000, 'Es', 1000, 7, ID_ES, 500),
      P('prod_08_es_teh', 'ES TEH MANIS', 'Minuman', 1500, 4000, '', 0, 8),
      P('prod_09_teh_pucuk', 'TEH PUCUK', 'Minuman', 3200, 5000, '', 0, 9),
      P('prod_10_le_minerale', 'LE MINERALE 600ML', 'Minuman', 2800, 5000, '', 0, 10),
      P('prod_11_aqua_gelas', 'AQUA GELAS', 'Minuman', 700, 1500, '', 0, 11),
      P('prod_12_floridina', 'FLORIDINA', 'Minuman', 3000, 5000, '', 0, 12),
      P('prod_13_mizone', 'MIZONE', 'Minuman', 4200, 6000, '', 0, 13),
      P('prod_14_extra_joss', 'EXTRA JOSS SUSU', 'Minuman', 3000, 6000, '', 0, 14),
      P('prod_15_kuku_bima', 'KUKU BIMA SUSU', 'Minuman', 3000, 6000, '', 0, 15),
      P('prod_16_pop_mie', 'POP MIE', 'Makanan', 5200, 8000, '', 0, 16),
      P('prod_17_roti_aoka', 'ROTI AOKA', 'Makanan', 2200, 4000, '', 0, 17),
      P('prod_18_kacang_garuda', 'KACANG GARUDA', 'Snack & Lainnya', 1500, 3000, '', 0, 18),
      P('prod_19_chitato', 'CHITATO MINI', 'Snack & Lainnya', 2500, 5000, '', 0, 19),
      P(ID_ES, 'ES BATU CUP', 'Bahan Add-on', 500, 1000, '', 0, 20),
      P(ID_TELUR, 'TELUR (ADD-ON)', 'Bahan Add-on', 2500, 5000, '', 0, 21)
    ];
  }
  function newMonitor(id, rate) {
    return {
      monitorId: id, name: 'TV 0' + id, consoleType: 'PS3', hourlyRate: rate == null ? DEFAULT_RATE_1H : rate,
      isActive: false, isPrepaid: true, customerName: '', startTimeMillis: 0, durationMinutes: 60, prepaidAmount: 0,
      ordersJson: '[]', totalSessions: 0, totalRevenue: 0
    };
  }
  function starterMonitors() { return [1, 2, 3, 4, 5, 6].map((i) => newMonitor(i)); }
  const STARTER_DATE = '2026-12-03';
  const STARTER_BASE_MS = 1796281200000;
  function newTx(o) {
    return Object.assign({
      id: 'tx_' + uuid(), dateLabel: dateLabel(), timestampMillis: Date.now(), type: 'INCOME', paymentMethod: 'TUNAI',
      category: 'Belum dirinci', title: 'Transaksi', note: '', amount: 0, isCorrected: false, correctionReason: '',
      isStarterData: false, costAmount: 0, monitorId: 0
    }, o);
  }
  function starterCashSummary() {
    return [
      newTx({ id: 'init_20261203_tunai', dateLabel: STARTER_DATE, timestampMillis: STARTER_BASE_MS + 3000, type: 'INCOME', paymentMethod: 'TUNAI', title: 'Ringkasan Pemasukan Tunai (3 Des 2026)', note: 'Saldo awal ringkasan kas 3 Desember 2026', amount: 110000, isStarterData: true }),
      newTx({ id: 'init_20261203_qris', dateLabel: STARTER_DATE, timestampMillis: STARTER_BASE_MS + 2000, type: 'INCOME', paymentMethod: 'QRIS', title: 'Ringkasan Pemasukan QRIS (3 Des 2026)', note: 'Saldo awal ringkasan QRIS 3 Desember 2026', amount: 80000, isStarterData: true }),
      newTx({ id: 'init_20261203_keluar', dateLabel: STARTER_DATE, timestampMillis: STARTER_BASE_MS + 1000, type: 'EXPENSE', paymentMethod: 'TUNAI', title: 'Ringkasan Pengeluaran (3 Des 2026)', note: 'Catatan pengeluaran awal 3 Desember 2026', amount: 2000, isStarterData: true })
    ];
  }

  // ---------- Ringkasan kas ----------
  /** Belanja stok memotong kas, tapi tidak ikut mengurangi profit (modalnya sudah dihitung lewat HPP). */
  const STOCK_CATEGORY = 'Belanja Stok';
  function isStockBuy(tx) { return tx.type === 'EXPENSE' && tx.category === STOCK_CATEGORY; }
  function classifyIncome(tx, acc) {
    if (/rental/i.test(tx.category)) acc.rental += tx.amount;
    else if (String(tx.category).toLowerCase() === 'kasir') acc.canteen += tx.amount;
    else acc.other += tx.amount;
  }
  const SUM_KEYS = ['cashIn', 'qrisIn', 'expense', 'cogs', 'unCash', 'unQris', 'unExp', 'rental', 'canteen', 'other', 'cashExpense', 'qrisExpense', 'exchangeTotal', 'exchangeCount', 'stockExpense'];
  function computeSummary(transactions, kasbon, months) {
    const s = {
      cashIn: 0, qrisIn: 0, expense: 0, cogs: 0, unCash: 0, unQris: 0, unExp: 0, rental: 0, canteen: 0, other: 0,
      cashExpense: 0, qrisExpense: 0, exchangeTotal: 0, exchangeCount: 0, unpaidKasbonTotal: 0, unpaidKasbonCount: 0, stockExpense: 0
    };
    (months || []).forEach((m) => SUM_KEYS.forEach((k) => { s[k] += Number(m[k]) || 0; }));
    transactions.forEach((tx) => {
      const unit = String(tx.category).toLowerCase() === 'belum dirinci';
      if (tx.type === 'EXCHANGE') { s.exchangeTotal += tx.amount; s.exchangeCount++; }
      else if (tx.type === 'EXPENSE') {
        s.expense += tx.amount;
        if (isStockBuy(tx)) s.stockExpense += tx.amount;
        if (tx.paymentMethod === 'QRIS') s.qrisExpense += tx.amount; else s.cashExpense += tx.amount;
        if (unit) s.unExp += tx.amount;
      } else {
        s.cogs += tx.costAmount;
        if (tx.paymentMethod === 'QRIS') { s.qrisIn += tx.amount; if (unit) s.unQris += tx.amount; }
        else { s.cashIn += tx.amount; if (unit) s.unCash += tx.amount; }
        classifyIncome(tx, s);
      }
    });
    const unpaid = kasbon.filter((k) => !k.isSettled);
    s.unpaidKasbonTotal = unpaid.reduce((a, k) => a + k.amount, 0);
    s.unpaidKasbonCount = unpaid.length;
    s.income = s.cashIn + s.qrisIn;
    s.net = s.income - s.expense;
    s.profit = s.income - s.cogs - (s.expense - s.stockExpense);
    s.cashDrawer = s.cashIn - s.cashExpense - s.exchangeTotal;
    s.qrisBalance = s.qrisIn - s.qrisExpense + s.exchangeTotal;
    return s;
  }
  function computeInsights(monitors, products, transactions) {
    const topMonitors = monitors.slice().sort((a, b) => b.totalRevenue - a.totalRevenue);
    const topProducts = products.filter((p) => p.totalSoldQty > 0).sort((a, b) => b.totalSoldQty - a.totalSoldQty).slice(0, 6);
    const buckets = [
      ['Pagi (08-11)', [8, 9, 10, 11]], ['Siang (12-15)', [12, 13, 14, 15]], ['Sore (16-18)', [16, 17, 18]],
      ['Malam (19-21)', [19, 20, 21]], ['Larut (22-03)', [22, 23, 0, 1, 2, 3]]
    ];
    const inc = transactions.filter((t) => t.type === 'INCOME' && !t.isStarterData);
    const peakHours = buckets.map(([label, hours]) => {
      const m = inc.filter((t) => hours.indexOf(new Date(t.timestampMillis).getHours()) >= 0);
      return { hourLabel: label, txCount: m.length, revenue: m.reduce((a, t) => a + t.amount, 0) };
    });
    return { topMonitors, topProducts, peakHours };
  }

  // ---------- Laporan periode ----------
  const PERIODS = { HARI: { label: 'Harian', count: 14 }, MINGGU: { label: 'Mingguan', count: 8 }, BULAN: { label: 'Bulanan', count: 12 } };
  function periodStart(ms, period) {
    const d = new Date(ms);
    d.setHours(0, 0, 0, 0);
    if (period === 'MINGGU') d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
    else if (period === 'BULAN') d.setDate(1);
    return d.getTime();
  }
  function shift(startMs, period, dir) {
    const d = new Date(startMs);
    if (period === 'HARI') d.setDate(d.getDate() + dir);
    else if (period === 'MINGGU') d.setDate(d.getDate() + 7 * dir);
    else d.setMonth(d.getMonth() + dir);
    return d.getTime();
  }
  function periodLabel(period, start) {
    const d = new Date(start);
    if (period === 'HARI') return DAYS[d.getDay()] + ', ' + d.getDate() + ' ' + MONTHS[d.getMonth()];
    if (period === 'BULAN') return MONTHS[d.getMonth()] + ' ' + d.getFullYear();
    const e = new Date(shift(start, period, 1)); e.setDate(e.getDate() - 1);
    return d.getMonth() === e.getMonth()
      ? d.getDate() + '-' + e.getDate() + ' ' + MONTHS[d.getMonth()]
      : d.getDate() + ' ' + MONTHS[d.getMonth()] + ' - ' + e.getDate() + ' ' + MONTHS[e.getMonth()];
  }
  function shortLabel(period, start) {
    const d = new Date(start);
    if (period === 'HARI') return String(d.getDate());
    if (period === 'MINGGU') return d.getDate() + '/' + (d.getMonth() + 1);
    return MONTHS[d.getMonth()];
  }
  function makeBucket(txs, period, start, end) {
    const b = {
      startMillis: start, endMillis: end, label: periodLabel(period, start), cashIn: 0, qrisIn: 0, expense: 0, cogs: 0,
      rental: 0, canteen: 0, other: 0, exchangeTotal: 0, exchangeCount: 0, incomeCount: 0, stockExpense: 0, transactions: txs
    };
    txs.forEach((tx) => {
      if (tx.type === 'EXPENSE') { b.expense += tx.amount; if (isStockBuy(tx)) b.stockExpense += tx.amount; }
      else if (tx.type === 'EXCHANGE') { b.exchangeTotal += tx.amount; b.exchangeCount++; }
      else {
        b.incomeCount++; b.cogs += tx.costAmount;
        if (tx.paymentMethod === 'QRIS') b.qrisIn += tx.amount; else b.cashIn += tx.amount;
        classifyIncome(tx, b);
      }
    });
    b.omzet = b.cashIn + b.qrisIn;
    b.profit = b.omzet - b.cogs - (b.expense - b.stockExpense);
    b.netCash = b.omzet - b.expense;
    return b;
  }
  /** Daftar periode dari TERBARU ke terlama; yang pertama = periode berjalan. */
  /** Ringkasan satu hari (dateStr 'YYYY-MM-DD', waktu lokal). */
  function dayBucket(transactions, dateStr) {
    const [y, m, d] = String(dateStr).split('-').map(Number);
    const start = new Date(y, (m || 1) - 1, d || 1).getTime();
    const end = shift(start, 'HARI', 1);
    const txs = transactions.filter((t) => t.timestampMillis >= start && t.timestampMillis < end).sort((a, b) => b.timestampMillis - a.timestampMillis);
    return makeBucket(txs, 'HARI', start, end);
  }
  function buildPeriods(transactions, period, nowMs) {
    const count = PERIODS[period].count;
    const starts = [];
    let cur = periodStart(nowMs == null ? Date.now() : nowMs, period);
    for (let i = 0; i < count; i++) { starts.push(cur); cur = shift(cur, period, -1); }
    const endNewest = shift(starts[0], period, 1);
    return starts.map((start, i) => {
      const end = i === 0 ? endNewest : starts[i - 1];
      const txs = transactions.filter((t) => t.timestampMillis >= start && t.timestampMillis < end)
        .sort((a, b) => b.timestampMillis - a.timestampMillis);
      return makeBucket(txs, period, start, end);
    });
  }

  // ---------- Backup JSON (format sama dengan app Android) ----------
  const num = (v, d) => (v == null || v === '' || isNaN(+v) ? d : +v);
  const str = (v, d) => (v == null ? d : String(v));
  const bool = (v, d) => (v == null ? d : v === true || v === 'true' || v === 1);
  function normalizePayload(raw) {
    const root = raw || {};
    const data = root.data && typeof root.data === 'object' ? root.data : root;
    const arr = (...keys) => { for (const k of keys) if (Array.isArray(data[k])) return data[k]; return []; };
    const products = arr('products', 'produk').map((o, i) => ({
      id: str(o.id, 'prod_' + uuid()), name: str(o.name != null ? o.name : o.nama, 'Produk'),
      category: str(o.category != null ? o.category : o.kategori, 'Lainnya'),
      buyPrice: num(o.buyPrice != null ? o.buyPrice : o.hargaBeli, 0), sellPrice: num(o.sellPrice != null ? o.sellPrice : o.hargaJual, 0),
      stock: Math.trunc(num(o.stock != null ? o.stock : o.stok, 0)), addonName: str(o.addonName, ''), addonPrice: num(o.addonPrice, 0),
      sortOrder: Math.trunc(num(o.sortOrder, i + 1)), addonIngredientProductId: str(o.addonIngredientProductId, ''),
      addonCostPrice: num(o.addonCostPrice, 0), totalSoldQty: Math.trunc(num(o.totalSoldQty, 0))
    }));
    const monitors = arr('monitors').map((o, i) => ({
      monitorId: Math.trunc(num(o.monitorId, i + 1)), name: str(o.name, 'TV 0' + (i + 1)), consoleType: str(o.consoleType, 'PS3'),
      hourlyRate: num(o.hourlyRate, DEFAULT_RATE_1H), isActive: bool(o.isActive, false), isPrepaid: bool(o.isPrepaid, true),
      customerName: str(o.customerName, ''), startTimeMillis: num(o.startTimeMillis, 0), durationMinutes: Math.trunc(num(o.durationMinutes, 60)),
      prepaidAmount: num(o.prepaidAmount, 0), ordersJson: str(o.ordersJson, '[]'), totalSessions: Math.trunc(num(o.totalSessions, 0)),
      totalRevenue: num(o.totalRevenue, 0)
    }));
    const transactions = arr('transactions', 'transaksi').map((o) => ({
      id: str(o.id, 'tx_' + uuid()), dateLabel: str(o.dateLabel != null ? o.dateLabel : o.tanggal, STARTER_DATE),
      timestampMillis: num(o.timestampMillis, Date.now()), type: str(o.type, 'INCOME').toUpperCase(),
      paymentMethod: str(o.paymentMethod, 'TUNAI').toUpperCase(), category: str(o.category, 'Belum dirinci'),
      title: str(o.title != null ? o.title : o.keterangan, 'Transaksi'), note: str(o.note != null ? o.note : o.catatan, ''),
      amount: num(o.amount != null ? o.amount : o.nominal, 0), isCorrected: bool(o.isCorrected, false),
      correctionReason: str(o.correctionReason, ''), isStarterData: bool(o.isStarterData, false),
      costAmount: num(o.costAmount, 0), monitorId: Math.trunc(num(o.monitorId, 0))
    }));
    const kasbonEntries = arr('kasbonEntries', 'kasbon').map((o) => ({
      id: str(o.id, 'kb_' + uuid()), customerName: str(o.customerName, 'Pelanggan'), title: str(o.title, 'Kasbon'), note: str(o.note, ''),
      amount: num(o.amount, 0), costAmount: num(o.costAmount, 0), createdAtMillis: num(o.createdAtMillis, Date.now()),
      isSettled: bool(o.isSettled, false), settledAtMillis: num(o.settledAtMillis, 0), settledMethod: str(o.settledMethod, '')
    }));
    const archiveEntries = arr('archiveEntries', 'arsip').map((o, i) => ({
      id: str(o.id, 'arch_' + (i + 1) + '_' + uuid()), dateLabel: str(o.dateLabel != null ? o.dateLabel : o.tanggal, ''),
      source: str(o.source, 'Maboek v1.3 · Pemasukan ps.xlsx'), category: str(o.category != null ? o.category : o.kategori, 'Arsip Kas'),
      description: str(o.description != null ? o.description : o.keterangan, ''), cashIn: num(o.cashIn != null ? o.cashIn : o.tunai, 0),
      qrisIn: num(o.qrisIn != null ? o.qrisIn : o.qris, 0), expenseOut: num(o.expenseOut != null ? o.expenseOut : o.pengeluaran, 0)
    }));
    const stockEntries = arr('stockEntries', 'barangMasuk').map((o) => ({
      id: str(o.id, 'stk_' + uuid()), kind: str(o.kind, 'IN'), timestampMillis: num(o.timestampMillis, Date.now()), store: str(o.store, ''), note: str(o.note, ''),
      lines: (Array.isArray(o.lines) ? o.lines : []).map((l) => ({ productId: str(l.productId, ''), productName: str(l.productName, ''), quantity: Math.trunc(num(l.quantity, 0)),
        unitCost: num(l.unitCost, 0), before: Math.trunc(num(l.before, 0)), after: Math.trunc(num(l.after, 0)) })),
      total: num(o.total, 0), payMethod: str(o.payMethod, ''), txId: str(o.txId, '')
    }));
    const deleted = arr('deleted').map((o) => ({ k: str(o.k, ''), id: str(o.id, ''), at: num(o.at, Date.now()) })).filter((o) => o.k && o.id);
    const monthSummaries = arr('monthSummaries').map((o) => {
      const m = { id: str(o.id, 'm_' + str(o.month, '')), month: str(o.month, ''), txCount: Math.trunc(num(o.txCount, 0)), incomeCount: Math.trunc(num(o.incomeCount, 0)), archivedAt: num(o.archivedAt, Date.now()) };
      SUM_KEYS.forEach((k) => { m[k] = num(o[k], 0); });
      return m;
    }).filter((m) => /^\d{4}-\d{2}$/.test(m.month));
    const settings = data.settings && typeof data.settings === 'object' ? data.settings : null;
    return {
      revision: Math.trunc(num(root.revision != null ? root.revision : data.revision, 1)), products, monitors, transactions, kasbonEntries,
      archiveEntries, stockEntries, deleted, monthSummaries, settings
    };
  }
  function encodePayload(state, settings, revision) {
    return {
      app: 'Alifia Station', version: 'web-1.0', revision: revision, exportedAtMillis: Date.now(),
      products: state.products, monitors: state.monitors, transactions: state.transactions,
      kasbonEntries: state.kasbonEntries, archiveEntries: state.archiveEntries, stockEntries: state.stockEntries || [],
      deleted: state.deleted || [], monthSummaries: state.monthSummaries || [],
      settings: { ratePs3: settings.ratePs3, ratePs3TwoHours: settings.ratePs3TwoHours }
    };
  }
  /** Gabungkan data lokal & server berdasarkan id; kalau id sama, versi lokal menang. */
  const TOMB_KEEP_MS = 90 * 24 * 3600 * 1000;
  function mergeUnion(local, remote) {
    const byId = (a, b, key) => {
      const map = new Map();
      b.forEach((x) => map.set(x[key], x));
      a.forEach((x) => map.set(x[key], x));
      return Array.from(map.values());
    };
    // catatan penghapusan dari dua sisi digabung; data yang pernah dihapus tidak dihidupkan lagi
    const tm = new Map();
    (remote.deleted || []).concat(local.deleted || []).forEach((t) => tm.set(t.k + ':' + t.id, t));
    const tombs = Array.from(tm.values()).filter((t) => Date.now() - t.at < TOMB_KEEP_MS);
    const gone = (k) => new Set(tombs.filter((t) => t.k === k).map((t) => t.id));
    const gTx = gone('tx'), gKb = gone('kb'), gProd = gone('prod'), gStk = gone('stk');
    return {
      products: byId(local.products, remote.products, 'id').filter((x) => !gProd.has(x.id)).sort((x, y) => x.sortOrder - y.sortOrder),
      monitors: byId(local.monitors, remote.monitors, 'monitorId').sort((x, y) => x.monitorId - y.monitorId),
      transactions: byId(local.transactions, remote.transactions, 'id').filter((x) => !gTx.has(x.id)).sort((x, y) => y.timestampMillis - x.timestampMillis),
      kasbonEntries: byId(local.kasbonEntries, remote.kasbonEntries, 'id').filter((x) => !gKb.has(x.id)),
      archiveEntries: byId(local.archiveEntries, remote.archiveEntries, 'id'),
      stockEntries: byId(local.stockEntries || [], remote.stockEntries || [], 'id').filter((x) => !gStk.has(x.id)).sort((x, y) => y.timestampMillis - x.timestampMillis),
      monthSummaries: byId(local.monthSummaries || [], remote.monthSummaries || [], 'month'),
      deleted: tombs
    };
  }
  /** Rencana arsip: bulan-bulan penuh yang sudah lebih tua dari keepDays. Mengembalikan [{month, txs}] urut lama→baru. */
  function planArchive(transactions, nowMs, keepDays) {
    const cutoff = nowMs - (keepDays == null ? 60 : keepDays) * 86400000;
    const groups = new Map();
    transactions.forEach((t) => {
      const d = new Date(t.timestampMillis);
      const monthEnd = new Date(d.getFullYear(), d.getMonth() + 1, 1).getTime();
      if (monthEnd > cutoff) return;
      const key = d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0');
      if (!groups.has(key)) groups.set(key, []);
      groups.get(key).push(t);
    });
    return Array.from(groups.keys()).sort().map((month) => ({ month, txs: groups.get(month) }));
  }
  /** Ringkasan satu bulan dari daftar transaksinya (dipakai sebagai saldo awal setelah arsip). */
  function summarizeMonth(month, txs) {
    const sm = computeSummary(txs, []);
    const m = { id: 'm_' + month, month, txCount: txs.length, incomeCount: txs.filter((t) => t.type !== 'EXPENSE' && t.type !== 'EXCHANGE').length, archivedAt: Date.now() };
    SUM_KEYS.forEach((k) => { m[k] = sm[k]; });
    return m;
  }
  function addMonthSummary(list, add) {
    const cur = list.find((m) => m.month === add.month);
    if (!cur) return list.concat([add]);
    return list.map((m) => { if (m.month !== add.month) return m; const o = Object.assign({}, m, { txCount: m.txCount + add.txCount, incomeCount: m.incomeCount + add.incomeCount, archivedAt: add.archivedAt }); SUM_KEYS.forEach((k) => { o[k] = m[k] + add[k]; }); return o; });
  }
  function encodePayload(state, settings, revision) {
    return {
      app: 'Alifia Station', version: 'web-1.0', revision: revision, exportedAtMillis: Date.now(),
      products: state.products, monitors: state.monitors, transactions: state.transactions,
      kasbonEntries: state.kasbonEntries, archiveEntries: state.archiveEntries, stockEntries: state.stockEntries || [],
      deleted: state.deleted || [], monthSummaries: state.monthSummaries || [],
      settings: { ratePs3: settings.ratePs3, ratePs3TwoHours: settings.ratePs3TwoHours }
    };
  }
  // ---------- Rekap WhatsApp ----------
  function buildRecap(state, settings, now) {
    const today = buildPeriods(state.transactions, 'HARI', now)[0];
    const sum = computeSummary(state.transactions, state.kasbonEntries);
    const ins = computeInsights(state.monitors, state.products, state.transactions);
    const dayKey = dateLabel(now);
    const insDay = computeInsights(state.monitors, state.products, state.transactions.filter((t) => dateLabel(t.timestampMillis) === dayKey));
    const topTv = ins.topMonitors.find((m) => m.totalRevenue > 0);
    const topProd = ins.topProducts[0];
    const peak = insDay.peakHours.slice().sort((a, b) => b.revenue - a.revenue)[0];
    const L = [];
    L.push('*REKAP ALIFIA STATION*');
    L.push('Tanggal: ' + dateLabel(now));
    L.push('-------------------------');
    L.push('Tunai Masuk : ' + formatRupiah(today.cashIn));
    L.push('QRIS Masuk  : ' + formatRupiah(today.qrisIn));
    L.push('Total Omzet : ' + formatRupiah(today.omzet));
    L.push('Pengeluaran : ' + formatRupiah(today.expense));
    L.push('Saldo Kas   : ' + formatRupiah(today.netCash));
    L.push('HPP Kantin  : ' + formatRupiah(today.cogs));
    L.push('Est. Profit : ' + formatRupiah(today.profit));
    if (today.exchangeCount > 0) L.push('Tukar Cash  : ' + today.exchangeCount + 'x (' + formatRupiah(today.exchangeTotal) + ')');
    if (sum.unpaidKasbonCount > 0) L.push('Kasbon Aktif: ' + sum.unpaidKasbonCount + ' org (' + formatRupiah(sum.unpaidKasbonTotal) + ')');
    L.push('-------------------------');
    L.push('Rental      : ' + formatRupiah(today.rental));
    L.push('Kantin      : ' + formatRupiah(today.canteen));
    if (topTv) L.push('TV Paling Cuan: ' + topTv.name + ' (' + topTv.totalSessions + ' sesi · ' + formatRupiah(topTv.totalRevenue) + ')');
    if (topProd) L.push('Menu Terlaris : ' + topProd.name + ' (' + topProd.totalSoldQty + 'x)');
    if (peak && peak.revenue > 0) L.push('Jam Ramai     : ' + peak.hourLabel + ' (' + formatRupiah(peak.revenue) + ')');
    return L.join('\n');
  }

  root.AlifiaCore = {
    formatRupiah, dateLabel, timeOnly, displayDateTime, durationHMS, uuid, MONTHS,
    calculateFee, calculateOpenFeeMillis, openRentalFee, DEFAULT_RATE_1H, DEFAULT_RATE_2H,
    orderLineUnitPrice, orderSubtotal, orderTotalCost, orderTitle, mergeOrderInto, parseOrders, encodeOrders,
    ID_TELUR, ID_ES, starterProducts, starterMonitors, starterCashSummary, newMonitor, newTx,
    computeSummary, computeInsights, PERIODS, buildPeriods, dayBucket, planArchive, summarizeMonth, addMonthSummary, SUM_KEYS, shortLabel, STOCK_CATEGORY, isStockBuy,
    normalizePayload, encodePayload, mergeUnion, buildRecap
  };
  if (typeof module !== 'undefined' && module.exports) module.exports = root.AlifiaCore;
})(typeof globalThis !== 'undefined' ? globalThis : this);
