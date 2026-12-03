/* Alifia Station Web - penyimpanan lokal (IndexedDB), aksi bisnis, dan sinkronisasi Apps Script. */
(function (root) {
  'use strict';
  const C = root.AlifiaCore;

  // ---------- IndexedDB (key-value sederhana) ----------
  const idb = {
    db: null,
    open() {
      return new Promise((resolve, reject) => {
        if (!root.indexedDB) return reject(new Error('IndexedDB tidak tersedia'));
        const req = indexedDB.open('alifia-station', 1);
        req.onupgradeneeded = () => req.result.createObjectStore('kv');
        req.onsuccess = () => { idb.db = req.result; resolve(); };
        req.onerror = () => reject(req.error);
      });
    },
    get(key) {
      return new Promise((resolve, reject) => {
        const r = idb.db.transaction('kv').objectStore('kv').get(key);
        r.onsuccess = () => resolve(r.result);
        r.onerror = () => reject(r.error);
      });
    },
    set(key, val) {
      return new Promise((resolve, reject) => {
        const tx = idb.db.transaction('kv', 'readwrite');
        tx.objectStore('kv').put(val, key);
        tx.oncomplete = () => resolve();
        tx.onerror = () => reject(tx.error);
      });
    }
  };

  // ---------- State ----------
  const defaultSettings = () => ({
    theme: 'minimalis', syncUrl: '', syncToken: '', autoSync: true,
    ratePs3: C.DEFAULT_RATE_1H, ratePs3TwoHours: C.DEFAULT_RATE_2H
  });
  const emptyData = () => ({ products: [], monitors: C.starterMonitors(), transactions: [], kasbonEntries: [], archiveEntries: [] });
  const defaultMeta = () => ({
    initialized: false, revision: 0, dirty: false, mutations: 0, outbox: [], lastSyncMillis: 0, lastSyncStatus: 'Belum disinkronkan', alertFlags: {}
  });

  const Store = {
    data: emptyData(),
    settings: defaultSettings(),
    meta: defaultMeta(),
    cart: [],
    sync: { state: 'idle', message: '' },   // idle | syncing | ok | error | offline | conflict
    conflict: null,
    modalOpen: false,
    toastMsg: null,
    listeners: [],
    ready: false,

    subscribe(fn) { Store.listeners.push(fn); },
    emit() { Store.listeners.forEach((fn) => { try { fn(); } catch (e) { console.error(e); } }); },
    toast(msg) { Store.toastMsg = { msg, at: Date.now() }; Store.emit(); },

    async load() {
      try {
        await idb.open();
        const [d, s, m] = await Promise.all([idb.get('data'), idb.get('settings'), idb.get('meta')]);
        if (d) Store.data = Object.assign(emptyData(), d);
        if (s) Store.settings = Object.assign(defaultSettings(), s);
        if (m) Store.meta = Object.assign(defaultMeta(), m);
      } catch (e) {
        console.warn('Penyimpanan lokal gagal dibuka:', e);
        Store.persistBroken = true;
      }
      Store.ready = true;
      Store.emit();
    },
    _saveTimer: null,
    persist(now) {
      if (Store.persistBroken || !idb.db) return;
      const run = () => {
        Store._saveTimer = null;
        idb.set('data', Store.data).catch(console.error);
        idb.set('settings', Store.settings).catch(console.error);
        idb.set('meta', Store.meta).catch(console.error);
      };
      if (now) { clearTimeout(Store._saveTimer); run(); return; }
      if (!Store._saveTimer) Store._saveTimer = setTimeout(run, 250);
    },

    /** Semua perubahan data lewat sini: tandai belum tersinkron, catat event, simpan, render, jadwalkan sync. */
    mutate(fn, events) {
      fn(Store.data);
      Store.meta.dirty = true;
      Store.meta.mutations++;
      (events || []).forEach((e) => Store.meta.outbox.push({
        eventId: 'ev_' + C.uuid(), entityType: e[0], entityId: e[1], action: e[2], summary: e[3], payloadJson: '{}', createdAtMillis: Date.now()
      }));
      if (Store.meta.outbox.length > 500) Store.meta.outbox = Store.meta.outbox.slice(-500);
      Store.persist();
      Store.emit();
      Sync.schedule();
    },

    // ---------- lookup ----------
    product(id) { return Store.data.products.find((p) => p.id === id); },
    monitor(id) { return Store.data.monitors.find((m) => m.monitorId === id); },
    summary() { return C.computeSummary(Store.data.transactions, Store.data.kasbonEntries); },

    // ---------- Setup awal ----------
    startFresh() {
      Store.mutate((d) => {
        d.products = C.starterProducts();
        d.monitors = C.starterMonitors();
        d.transactions = C.starterCashSummary();
      });
      Store.meta.initialized = true;
      Store.persist(true);
      Store.emit();
    },
    addStarterData() {
      let addedP = 0, addedT = 0;
      Store.mutate((d) => {
        const have = new Set(d.products.map((p) => p.id));
        C.starterProducts().forEach((p) => { if (!have.has(p.id)) { d.products.push(p); addedP++; } });
        const haveT = new Set(d.transactions.map((t) => t.id));
        C.starterCashSummary().forEach((t) => { if (!haveT.has(t.id)) { d.transactions.push(t); addedT++; } });
        if (!d.monitors.length) d.monitors = C.starterMonitors();
      });
      Store.toast(addedP || addedT ? 'Ditambahkan ' + addedP + ' produk dan ' + addedT + ' catatan kas awal.' : 'Semua data awal sudah tersedia.');
    },

    // ---------- Rental ----------
    startMonitor(id, o) {
      const m = Store.monitor(id); if (!m) return;
      const s = Store.settings;
      const rate = m.hourlyRate > 0 ? m.hourlyRate : s.ratePs3;
      const prepaidCost = o.isPrepaid ? C.calculateFee(o.durationMinutes, rate, s.ratePs3TwoHours) : 0;
      Store.mutate(() => {
        Object.assign(m, {
          consoleType: m.consoleType || 'PS3', hourlyRate: rate, isActive: true, isPrepaid: !!o.isPrepaid,
          customerName: (o.customerName || '').trim(), startTimeMillis: Date.now(),
          durationMinutes: o.isPrepaid ? o.durationMinutes : 0, prepaidAmount: prepaidCost, ordersJson: '[]'
        });
      }, [['MONITOR', String(id), 'UPSERT', m.name + ' mulai']]);
      Store.toast(m.name + ' aktif (' + (o.isPrepaid ? o.durationMinutes + ' mnt · ' + C.formatRupiah(prepaidCost) : 'Open Billing') + ').');
    },
    extendMonitor(id, extra) {
      const m = Store.monitor(id); if (!m) return;
      const s = Store.settings;
      const rate = m.hourlyRate > 0 ? m.hourlyRate : s.ratePs3;
      const total = m.durationMinutes + extra;
      Store.mutate(() => {
        Object.assign(m, { isPrepaid: true, durationMinutes: total, prepaidAmount: C.calculateFee(total, rate, s.ratePs3TwoHours) });
        delete Store.meta.alertFlags[m.monitorId + ':' + m.startTimeMillis];
      }, [['MONITOR', String(id), 'UPSERT', m.name + ' +' + extra + ' mnt']]);
      Store.toast(m.name + ' ditambah +' + extra + ' mnt (Total ' + C.formatRupiah(m.prepaidAmount) + ').');
    },
    addOrderToMonitor(id, item) {
      const m = Store.monitor(id); if (!m) return;
      Store.mutate(() => { m.ordersJson = C.encodeOrders(C.mergeOrderInto(C.parseOrders(m.ordersJson), item)); },
        [['MONITOR', String(id), 'UPSERT', m.name + ' + pesanan ' + C.orderTitle(item)]]);
      Store.toast(C.orderTitle(item) + ' masuk tagihan ' + m.name + '.');
    },
    removeOrderFromMonitor(id, productId, withAddon) {
      const m = Store.monitor(id); if (!m) return;
      Store.mutate(() => {
        m.ordersJson = C.encodeOrders(C.parseOrders(m.ordersJson).filter((o) => !(o.productId === productId && o.withAddon === withAddon)));
      }, [['MONITOR', String(id), 'UPSERT', m.name + ' hapus pesanan']]);
    },
    _resetMonitor(m) {
      Object.assign(m, { isActive: false, customerName: '', startTimeMillis: 0, durationMinutes: 60, prepaidAmount: 0, ordersJson: '[]' });
    },
    moveSession(fromId, toId) {
      const a = Store.monitor(fromId), b = Store.monitor(toId);
      if (!a || !b) return;
      if (b.isActive) { Store.toast(b.name + ' sedang terisi.'); return; }
      Store.mutate(() => {
        Object.assign(b, {
          isActive: true, isPrepaid: a.isPrepaid, customerName: a.customerName, startTimeMillis: a.startTimeMillis,
          durationMinutes: a.durationMinutes, prepaidAmount: a.prepaidAmount, ordersJson: a.ordersJson
        });
        Store._resetMonitor(a);
      }, [['MONITOR', String(toId), 'UPSERT', 'Sesi dipindah ' + a.name + ' -> ' + b.name]]);
      Store.toast('Sesi dipindah dari ' + a.name + ' ke ' + b.name + '.');
    },
    cancelMonitor(id) {
      const m = Store.monitor(id); if (!m) return;
      Store.mutate(() => Store._resetMonitor(m), [['MONITOR', String(id), 'UPSERT', 'Sesi ' + m.name + ' dibatalkan']]);
      Store.toast('Sesi ' + m.name + ' dibatalkan.');
    },

    /** Kurangi stok barang terjual + bahan add-on, dan tambah qty terjual. */
    _deductStock(d, items) {
      const find = (id) => d.products.find((p) => p.id === id);
      items.forEach((it) => {
        if (it.productId && it.quantity > 0) {
          const p = find(it.productId);
          if (p) { p.stock = Math.max(0, p.stock - it.quantity); p.totalSoldQty += it.quantity; }
        }
        if (it.withAddon && it.addonIngredientProductId && it.quantity > 0) {
          const p = find(it.addonIngredientProductId);
          if (p) { p.stock = Math.max(0, p.stock - it.quantity); p.totalSoldQty += it.quantity; }
        }
      });
    },
    /** Catat pembayaran (TUNAI / QRIS / SPLIT / KASBON). Dipakai checkout monitor & kasir. */
    _recordSale(o) {
      const now = Date.now();
      const items = o.items;
      const total = Math.max(0, o.total);
      const cost = items.reduce((a, i) => a + C.orderTotalCost(i), 0);
      const base = { dateLabel: C.dateLabel(now), category: o.category, note: o.note, monitorId: o.monitorId || 0 };
      const events = [];
      let message = '';
      Store.mutate((d) => {
        if (o.method === 'KASBON') {
          const debtor = (o.kasbonName || '').trim() || o.defaultDebtor;
          const kb = {
            id: 'kb_' + C.uuid(), customerName: debtor, title: o.title, note: o.note, amount: total, costAmount: cost,
            createdAtMillis: now, isSettled: false, settledAtMillis: 0, settledMethod: ''
          };
          d.kasbonEntries.unshift(kb);
          events.push(['KASBON', kb.id, 'UPSERT', 'Kasbon ' + debtor + ': Rp' + total]);
          message = 'Masuk Kasbon ' + debtor + ' (' + C.formatRupiah(total) + ').';
        } else if (o.method === 'SPLIT') {
          const cashPart = Math.min(Math.max(o.splitCash || 0, 0), total);
          const qrisPart = Math.max(total - cashPart, 0);
          if (cashPart > 0) {
            const t = C.newTx(Object.assign({}, base, { timestampMillis: now, paymentMethod: 'TUNAI', title: o.title + ' [Split Tunai]', amount: cashPart, costAmount: cost }));
            d.transactions.unshift(t); events.push(['TX', t.id, 'UPSERT', t.title + ' (TUNAI Rp' + t.amount + ')']);
          }
          if (qrisPart > 0) {
            const t = C.newTx(Object.assign({}, base, { timestampMillis: now + 1, paymentMethod: 'QRIS', title: o.title + ' [Split QRIS]', amount: qrisPart, costAmount: cashPart === 0 ? cost : 0 }));
            d.transactions.unshift(t); events.push(['TX', t.id, 'UPSERT', t.title + ' (QRIS Rp' + t.amount + ')']);
          }
          message = 'Split bayar: Tunai ' + C.formatRupiah(cashPart) + ' + QRIS ' + C.formatRupiah(qrisPart) + '.';
        } else {
          const t = C.newTx(Object.assign({}, base, { timestampMillis: now, paymentMethod: o.method, title: o.title, amount: total, costAmount: cost }));
          d.transactions.unshift(t); events.push(['TX', t.id, 'UPSERT', t.title + ' (' + o.method + ' Rp' + t.amount + ')']);
          message = 'Lunas ' + C.formatRupiah(total) + ' · ' + o.method + '.';
        }
        Store._deductStock(d, items);
        if (o.afterSale) o.afterSale(d);
      }, events);
      Store.toast(message);
    },
    checkoutMonitor(id, o) {
      const m = Store.monitor(id); if (!m) return;
      const orders = C.parseOrders(m.ordersJson);
      const ordersTotal = orders.reduce((a, i) => a + C.orderSubtotal(i), 0);
      const grand = Math.max(0, (o.rentalFee || 0) + ordersTotal);
      const customer = (o.kasbonName || '').trim() || (m.customerName || '').trim();
      const orderSummary = orders.map((i) => i.quantity + 'x ' + C.orderTitle(i)).join(', ');
      const note = [m.isPrepaid ? 'Paket ' + m.durationMinutes + ' mnt' : 'Open Billing', orderSummary ? 'Kasir: ' + orderSummary : '', (o.note || '').trim()]
        .filter(Boolean).join(' · ');
      Store._recordSale({
        method: o.method, splitCash: o.splitCash, kasbonName: o.kasbonName, items: orders, total: grand,
        category: orders.length ? 'Rental + Kasir' : 'Rental', note, monitorId: m.monitorId,
        title: 'Rental ' + m.name + ' ' + m.consoleType + (customer ? ' (' + customer + ')' : ''),
        defaultDebtor: customer || 'Pelanggan ' + m.name,
        afterSale: () => {
          Store._resetMonitor(m);
          m.totalSessions += 1; m.totalRevenue += grand;
        }
      });
    },

    // ---------- Kasir ----------
    cartCount() { return Store.cart.reduce((a, i) => a + i.quantity, 0); },
    cartTotal() { return Store.cart.reduce((a, i) => a + C.orderSubtotal(i), 0); },
    addToCart(productId, withAddon) {
      const p = Store.product(productId); if (!p) return;
      const useAddon = !!withAddon && !!p.addonName && p.addonPrice > 0;
      C.mergeOrderInto(Store.cart, {
        productId: p.id, productName: p.name, unitPrice: p.sellPrice, quantity: 1, withAddon: useAddon, addonName: p.addonName,
        addonPrice: p.addonPrice, unitBuyPrice: p.buyPrice, addonIngredientProductId: p.addonIngredientProductId, addonCostPrice: p.addonCostPrice
      });
      Store.emit();
    },
    changeCartQty(productId, withAddon, delta) {
      Store.cart = Store.cart.map((i) => (i.productId === productId && i.withAddon === withAddon ? Object.assign({}, i, { quantity: i.quantity + delta }) : i))
        .filter((i) => i.quantity > 0);
      Store.emit();
    },
    clearCart() { Store.cart = []; Store.emit(); },
    checkoutCart(o) {
      const items = Store.cart.slice();
      if (!items.length) return;
      const qty = items.reduce((a, i) => a + i.quantity, 0);
      const itemText = items.map((i) => i.quantity + 'x ' + C.orderTitle(i)).join(', ');
      Store._recordSale({
        method: o.method, splitCash: o.splitCash, kasbonName: o.kasbonName, items, total: Store.cartTotal(), category: 'Kasir',
        note: [itemText, (o.note || '').trim()].filter(Boolean).join(' · '), title: 'Kasir · ' + qty + ' item', defaultDebtor: 'Pelanggan Kasir'
      });
      Store.cart = [];
      Store.emit();
    },
    sendCartToMonitor(id) {
      const m = Store.monitor(id); if (!m || !Store.cart.length) return;
      const n = Store.cartCount();
      const items = Store.cart.slice();
      Store.mutate(() => {
        const cur = C.parseOrders(m.ordersJson);
        items.forEach((i) => C.mergeOrderInto(cur, i));
        m.ordersJson = C.encodeOrders(cur);
      }, [['MONITOR', String(id), 'UPSERT', m.name + ' + ' + n + ' item kasir']]);
      Store.cart = [];
      Store.toast(n + ' item dimasukkan ke tagihan ' + m.name + '.');
    },

    // ---------- Kasbon ----------
    settleKasbon(id, method) {
      const k = Store.data.kasbonEntries.find((x) => x.id === id); if (!k) return;
      const now = Date.now();
      const tx = C.newTx({
        timestampMillis: now, dateLabel: C.dateLabel(now), paymentMethod: method, category: 'Pelunasan Kasbon', title: 'Lunas Kasbon · ' + k.customerName,
        note: [k.title, k.note].filter(Boolean).join(' · '), amount: k.amount, costAmount: k.costAmount
      });
      Store.mutate((d) => {
        Object.assign(k, { isSettled: true, settledAtMillis: now, settledMethod: method });
        d.transactions.unshift(tx);
      }, [['KASBON', id, 'SETTLE', 'Lunas kasbon ' + k.customerName + ' (' + method + ' Rp' + k.amount + ')']]);
      Store.toast('Kasbon ' + k.customerName + ' lunas (' + C.formatRupiah(k.amount) + ' · ' + method + ').');
    },
    deleteKasbon(id) {
      const k = Store.data.kasbonEntries.find((x) => x.id === id); if (!k) return;
      Store.mutate((d) => { d.kasbonEntries = d.kasbonEntries.filter((x) => x.id !== id); }, [['KASBON', id, 'DELETE', 'Hapus kasbon ' + id]]);
      Store.toast('Kasbon ' + k.customerName + ' dihapus.');
    },

    // ---------- Stok ----------
    saveProduct(o) {
      const existing = o.id ? Store.product(o.id) : null;
      const name = (o.name || '').trim().toUpperCase();
      if (!name) return;
      const addon = (o.addonName || '').trim();
      const prod = {
        id: existing ? existing.id : 'prod_' + C.uuid(), name, category: o.category || 'Lainnya',
        buyPrice: Math.max(0, +o.buyPrice || 0), sellPrice: Math.max(0, +o.sellPrice || 0), stock: Math.max(0, Math.trunc(+o.stock || 0)),
        addonName: addon, addonPrice: addon ? Math.max(0, +o.addonPrice || 0) : 0,
        sortOrder: existing ? existing.sortOrder : Store.data.products.length + 1,
        addonIngredientProductId: addon ? o.addonIngredientProductId || '' : '', addonCostPrice: addon ? Math.max(0, +o.addonCostPrice || 0) : 0,
        totalSoldQty: existing ? existing.totalSoldQty : 0
      };
      Store.mutate((d) => {
        const i = d.products.findIndex((p) => p.id === prod.id);
        if (i >= 0) d.products[i] = prod; else d.products.push(prod);
      }, [['PRODUCT', prod.id, 'UPSERT', 'Produk ' + prod.name + ' (Stok ' + prod.stock + ')']]);
      Store.toast('Produk ' + name + ' disimpan.');
    },
    deleteProduct(id) {
      const p = Store.product(id); if (!p) return;
      Store.mutate((d) => { d.products = d.products.filter((x) => x.id !== id); }, [['PRODUCT', id, 'DELETE', 'Hapus produk ' + p.name]]);
      Store.toast('Produk ' + p.name + ' dihapus.');
    },
    adjustStock(id, delta) {
      const p = Store.product(id); if (!p) return;
      Store.mutate(() => { p.stock = Math.max(0, p.stock + delta); }, [['PRODUCT', id, 'STOCK_ADJUST', 'Ubah stok ' + id + ' (' + (delta >= 0 ? '+' : '') + delta + ')']]);
    },
    setStock(id, n) {
      const p = Store.product(id); if (!p) return;
      Store.mutate(() => { p.stock = Math.max(0, Math.trunc(n)); }, [['PRODUCT', id, 'STOCK_OPNAME', 'SO stok ' + id + ' = ' + n]]);
      Store.toast('SO stok fisik diperbarui menjadi ' + Math.max(0, Math.trunc(n)) + '.');
    },

    // ---------- Buku kas ----------
    recordManualTx(o) {
      const amount = Math.trunc(+o.amount || 0);
      if (amount <= 0) return;
      const isEx = o.type === 'EXCHANGE';
      const defTitle = o.type === 'EXPENSE' ? 'Pengeluaran' : isEx ? 'Tukar Cash' : 'Pemasukan';
      const tx = C.newTx({
        type: o.type, paymentMethod: isEx ? 'QRIS' : o.method, category: isEx ? 'Tukar Cash' : o.category,
        title: (o.title || '').trim() || defTitle, note: (o.note || '').trim(), amount
      });
      Store.mutate((d) => d.transactions.unshift(tx), [['TX', tx.id, 'UPSERT', tx.title + ' (Rp' + tx.amount + ')']]);
      Store.toast(isEx ? 'Tukar cash ' + C.formatRupiah(amount) + ' dicatat.' : 'Catatan kas disimpan (' + C.formatRupiah(amount) + ').');
    },
    correctTx(id, f) {
      const tx = Store.data.transactions.find((t) => t.id === id); if (!tx) return;
      Store.mutate(() => {
        Object.assign(tx, {
          type: f.type, paymentMethod: f.method, category: f.category, title: (f.title || '').trim() || tx.title, note: (f.note || '').trim(),
          amount: Math.max(0, Math.trunc(+f.amount || 0)), isCorrected: true, correctionReason: (f.reason || '').trim() || 'Koreksi nominal/rincian'
        });
      }, [['TX', id, 'UPSERT', tx.title + ' (Rp' + tx.amount + ')']]);
      Store.toast('Koreksi transaksi berhasil disimpan.');
    },
    deleteTx(id) {
      Store.mutate((d) => { d.transactions = d.transactions.filter((t) => t.id !== id); }, [['TX', id, 'DELETE', 'Hapus transaksi ' + id]]);
      Store.toast('Transaksi dihapus dari buku kas.');
    },

    // ---------- Pengaturan ----------
    setTheme(t) { Store.settings.theme = t; Store.persist(); Store.emit(); },
    saveSyncConfig(url, token, auto) {
      Store.settings.syncUrl = (url || '').trim(); Store.settings.syncToken = (token || '').trim(); Store.settings.autoSync = !!auto;
      Store.persist(true); Store.emit();
    },
    saveRates(r1, r2) {
      const a = Math.max(1000, Math.trunc(+r1 || 0)); const b = Math.max(a, Math.trunc(+r2 || 0));
      Store.settings.ratePs3 = a; Store.settings.ratePs3TwoHours = b;
      Store.mutate((d) => d.monitors.forEach((m) => { if (!m.isActive) { m.hourlyRate = a; m.consoleType = 'PS3'; } }),
        [['MONITOR', '*', 'UPSERT', 'Tarif rental ' + a + '/' + b]]);
      Store.toast('Tarif rental disimpan.');
    },
    exportJson() { return JSON.stringify(C.encodePayload(Store.data, Store.settings, Store.meta.revision), null, 2); },
    restoreFromJson(raw) {
      const p = C.normalizePayload(JSON.parse(raw));
      Store.applyPayload(p, true);
      Store.meta.dirty = true; Store.meta.mutations++;
      Store.persist(true); Store.emit(); Sync.schedule();
      return 'Pemulihan berhasil: ' + p.products.length + ' produk, ' + p.transactions.length + ' kas, ' + p.kasbonEntries.length + ' kasbon, ' + p.archiveEntries.length + ' arsip.';
    },
    importArchive(raw) {
      const p = C.normalizePayload(JSON.parse(raw));
      if (!p.archiveEntries.length) throw new Error("File JSON tidak berisi array 'archiveEntries' atau 'arsip'.");
      let added = 0;
      Store.mutate((d) => {
        const have = new Set(d.archiveEntries.map((a) => a.id));
        p.archiveEntries.forEach((a) => { if (!have.has(a.id)) { d.archiveEntries.push(a); added++; } });
      });
      return 'Berhasil mengimpor ' + added + ' entri arsip baru.';
    },
    /** Ganti data lokal dengan payload (dari server atau file backup). */
    applyPayload(p, keepRevision) {
      Store.data = {
        products: p.products.length ? p.products : Store.data.products,
        monitors: p.monitors.length ? p.monitors : (Store.data.monitors.length ? Store.data.monitors : C.starterMonitors()),
        transactions: p.transactions, kasbonEntries: p.kasbonEntries, archiveEntries: p.archiveEntries
      };
      if (p.settings) {
        if (+p.settings.ratePs3 > 0) Store.settings.ratePs3 = +p.settings.ratePs3;
        if (+p.settings.ratePs3TwoHours > 0) Store.settings.ratePs3TwoHours = +p.settings.ratePs3TwoHours;
      }
      Store.meta.initialized = true;
      if (!keepRevision) Store.meta.revision = p.revision;
    },
    resetLocal() {
      Store.data = emptyData(); Store.meta = defaultMeta(); Store.cart = []; Store.conflict = null;
      Store.persist(true); Store.emit();
    },

    // ---------- Alarm rental (khusus perangkat ini, tidak ikut sync) ----------
    checkTimers(now, notify) {
      Store.data.monitors.forEach((m) => {
        if (!m.isActive || !m.isPrepaid || !(m.startTimeMillis > 0)) return;
        const key = m.monitorId + ':' + m.startTimeMillis + ':' + m.durationMinutes;
        const f = Store.meta.alertFlags[key] || (Store.meta.alertFlags[key] = {});
        const remaining = m.durationMinutes * 60 - Math.floor((now - m.startTimeMillis) / 1000);
        if (remaining <= 0 && !f.done) { f.done = true; f.warned = true; notify('WAKTU HABIS: ' + m.name + '!', true); Store.persist(); }
        else if (remaining > 0 && remaining <= 300 && !f.warned) { f.warned = true; notify(m.name + ' tinggal kurang dari 5 menit.', false); Store.persist(); }
      });
      const keys = Object.keys(Store.meta.alertFlags);
      if (keys.length > 60) keys.slice(0, keys.length - 60).forEach((k) => delete Store.meta.alertFlags[k]);
    }
  };

  // ---------- Sinkronisasi Google Apps Script ----------
  const Sync = {
    busy: false, queued: false, timer: null, poll: null,
    configured() { return !!(Store.settings.syncUrl && Store.settings.syncToken); },
    status(state, message) {
      Store.sync = { state, message };
      if (state === 'ok') { Store.meta.lastSyncMillis = Date.now(); Store.meta.lastSyncStatus = message; Store.persist(); }
      Store.emit();
    },
    schedule() {
      if (!Sync.configured() || !Store.settings.autoSync) return;
      clearTimeout(Sync.timer);
      Sync.timer = setTimeout(() => Sync.run(), 2500);
    },
    async _fetchJson(url, opts) {
      const ctrl = new AbortController();
      const t = setTimeout(() => ctrl.abort(), 30000);
      let res;
      try { res = await fetch(url, Object.assign({ redirect: 'follow', signal: ctrl.signal }, opts)); }
      catch (e) {
        const err = new Error(navigator.onLine === false ? 'Offline' : 'Tidak bisa terhubung ke Apps Script (cek URL / koneksi)');
        err.offline = navigator.onLine === false; throw err;
      } finally { clearTimeout(t); }
      const text = await res.text();
      let json;
      try { json = JSON.parse(text); } catch (e) { throw new Error('Respon server bukan JSON. Pastikan deployment Apps Script diatur "Anyone" (siapa saja).'); }
      if (!res.ok) throw new Error('Server menolak permintaan (HTTP ' + res.status + ').');
      if (json.error || json.ok === false) throw new Error(json.error || json.message || 'Token ditolak.');
      return json;
    },
    async pull() {
      const u = new URL(Store.settings.syncUrl);
      u.searchParams.set('action', 'pull'); u.searchParams.set('token', Store.settings.syncToken);
      const json = await Sync._fetchJson(u.toString(), { method: 'GET' });
      const payload = C.normalizePayload(json);
      payload.revision = Math.trunc(+json.revision || payload.revision || 0);
      payload.isEmpty = !payload.products.length && !payload.transactions.length && !payload.kasbonEntries.length && !payload.archiveEntries.length;
      return payload;
    },
    async push() {
      const snapshot = Store.meta.mutations;
      const events = Store.meta.outbox.slice();
      const body = { action: 'push', token: Store.settings.syncToken, revision: Store.meta.revision, events,
        data: C.encodePayload(Store.data, Store.settings, Store.meta.revision) };
      const json = await Sync._fetchJson(Store.settings.syncUrl, {
        method: 'POST', headers: { 'Content-Type': 'text/plain;charset=utf-8' }, body: JSON.stringify(body)
      });
      Store.meta.revision = Math.trunc(+json.revision || Store.meta.revision + 1);
      Store.meta.outbox = Store.meta.outbox.slice(events.length);
      if (Store.meta.mutations === snapshot) Store.meta.dirty = false;
      Store.persist(true);
      return json;
    },
    /** Satu putaran: tarik dulu, lalu dorong kalau ada perubahan lokal. */
    async run(opts) {
      opts = opts || {};
      if (!Sync.configured()) { if (opts.manual) Store.toast('Isi URL Apps Script dan token dulu di Menu.'); return; }
      if (Sync.busy) { Sync.queued = true; return; }
      if (Store.conflict) return;
      Sync.busy = true;
      Sync.status('syncing', 'Menyinkronkan...');
      try {
        const remote = await Sync.pull();
        if (!Store.meta.dirty) {
          if (!Store.meta.initialized || remote.revision !== Store.meta.revision) {
            if (!Store.modalOpen || opts.manual) {
              if (remote.isEmpty && Store.meta.initialized) { /* server kosong, data lokal dipertahankan */ }
              else Store.applyPayload(remote);
            }
          }
          Store.persist(true);
          Sync.status('ok', 'Tersinkron · Rev ' + Store.meta.revision);
        } else if (remote.isEmpty || remote.revision === Store.meta.revision) {
          const r = await Sync.push();
          Sync.status('ok', 'Tersinkron · Rev ' + Store.meta.revision + ' (' + (r.message || 'terkirim') + ')');
        } else {
          Store.conflict = { remote };
          Sync.status('conflict', 'Data di server lebih baru dari data HP ini.');
        }
      } catch (e) {
        Sync.status(e.offline ? 'offline' : 'error', e.message);
      } finally {
        Sync.busy = false;
        if (Sync.queued) { Sync.queued = false; Sync.schedule(); }
      }
    },
    async resolveConflict(choice) {
      const c = Store.conflict; if (!c) return;
      Store.conflict = null;
      try {
        if (choice === 'server') {
          Store.meta.dirty = false; Store.meta.outbox = [];
          Store.applyPayload(c.remote);
        } else {
          if (choice === 'merge') {
            const merged = C.mergeUnion(Store.data, c.remote);
            Store.data = Object.assign({}, Store.data, merged);
          }
          Store.meta.revision = c.remote.revision;   // sadar revisi server terbaru, lalu timpa/gabung
          Sync.busy = true; Sync.status('syncing', 'Mengirim...');
          const r = await Sync.push();
          Sync.status('ok', 'Tersinkron · Rev ' + Store.meta.revision + ' (' + (r.message || 'terkirim') + ')');
        }
      } catch (e) { Sync.status(e.offline ? 'offline' : 'error', e.message); }
      finally { Sync.busy = false; Store.persist(true); Store.emit(); }
    },
    start() {
      const go = () => { if (Sync.configured() && Store.settings.autoSync) Sync.run(); };
      document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') go(); else Store.persist(true); });
      window.addEventListener('online', go);
      window.addEventListener('pagehide', () => Store.persist(true));
      Sync.poll = setInterval(() => { if (document.visibilityState === 'visible') go(); }, 45000);
      go();
    }
  };

  root.AlifiaStore = Store;
  root.AlifiaSync = Sync;
})(typeof globalThis !== 'undefined' ? globalThis : this);
