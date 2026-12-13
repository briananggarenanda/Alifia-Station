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
  const emptyData = () => ({ products: [], monitors: C.starterMonitors(), transactions: [], kasbonEntries: [], archiveEntries: [], stockEntries: [], deleted: [], monthSummaries: [] });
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
    runtimeError: '',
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
      try { if (navigator.storage && navigator.storage.persist) navigator.storage.persist(); } catch (e) { /* abaikan */ }
      Store.ready = true;
      Store.emit();
    },
    _tomb(d, kind, id) { (d.deleted = d.deleted || []).push({ k: kind, id, at: Date.now() }); },
    _saveTimer: null,
    persist(now) {
      if (Store.persistBroken || !idb.db) return;
      const run = () => {
        Store._saveTimer = null;
        const fail = (e) => { console.error(e); if (!Store.persistBroken) { Store.persistBroken = true; Store.emit(); } };
        idb.set('data', Store.data).catch(fail);
        idb.set('settings', Store.settings).catch(fail);
        idb.set('meta', Store.meta).catch(fail);
      };
      if (now) { clearTimeout(Store._saveTimer); run(); return; }
      if (!Store._saveTimer) Store._saveTimer = setTimeout(run, 250);
    },

    /** Semua perubahan data lewat sini: tandai belum tersinkron, catat event, simpan, render, jadwalkan sync. */
    /** Kunci global: selama ada masalah apa pun, tidak ada transaksi yang boleh dicatat. */
    lock() {
      if (!Store.ready || !Store.meta.initialized) return null;
      if (Store.persistBroken) return { kind: 'fault', title: 'PENYIMPANAN HP BERMASALAH', msg: 'Data tidak bisa disimpan di HP ini. Transaksi baru bisa hilang. Jangan dipakai dulu; unduh backup lalu muat ulang atau pakai browser lain.' };
      if (Store.runtimeError) return { kind: 'fault', title: 'TERJADI KESALAHAN APLIKASI', msg: Store.runtimeError, reload: true };
      if (!Sync.configured()) return { kind: 'fault', title: 'SINKRON BELUM DIATUR', msg: 'Isi URL Apps Script dan token supaya semua transaksi tersimpan di Google Sheets.', form: true };
      const st = Store.sync.state;
      if (st === 'error') return { kind: 'fault', title: 'SINKRON GAGAL', msg: Store.sync.message, form: true, retry: true };
      if (st === 'conflict') return { kind: 'fault', title: 'DATA BERBEDA DENGAN SERVER', msg: Store.sync.message, retry: true };
      if (st === 'offline') return { kind: 'fault', title: 'TIDAK ADA INTERNET', msg: 'Transaksi dikunci supaya tidak ada data yang tertinggal di satu HP saja. Nyalakan internet, sistem mencoba lagi otomatis.', retry: true };
      if (!Sync.everOk && st !== 'ok' && st !== 'offline') return { kind: 'wait', title: 'Menyinkronkan data terbaru...', msg: 'Tunggu sebentar sebelum mencatat transaksi.' };
      return null;
    },
    mutate(fn, events) {
      const L = Store.lock();
      if (L) { Store.emit(); const e = new Error('Ditolak: ' + L.title); e.locked = true; throw e; }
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
    summary() { return C.computeSummary(Store.data.transactions, Store.data.kasbonEntries, Store.data.monthSummaries); },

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
    /** Catat pembayaran (TUNAI / QRIS / SPLIT / KASBON). Tiap bagian (rental, kasir) jadi catatan kas sendiri dengan kategorinya. */
    _recordSale(o) {
      const now = o.whenMillis || Date.now();
      const items = o.items || [];
      const parts = o.parts.filter((p) => p.amount > 0);
      const total = parts.reduce((a, p) => a + p.amount, 0);
      const cost = o.parts.reduce((a, p) => a + (p.cost || 0), 0);
      const events = [];
      let message = '';
      Store.mutate((d) => {
        let seq = 0;
        const mk = (part, method, amount, suffix, withCost) => {
          const t = C.newTx({
            timestampMillis: now + (seq++), dateLabel: C.dateLabel(now), paymentMethod: method, category: part.category,
            title: part.title + (suffix || ''), note: part.note || '', amount, costAmount: withCost ? part.cost || 0 : 0, monitorId: o.monitorId || 0
          });
          d.transactions.unshift(t); events.push(['TX', t.id, 'UPSERT', t.title + ' (' + method + ' Rp' + t.amount + ')']);
        };
        if (o.method === 'KASBON') {
          const debtor = (o.kasbonName || '').trim() || o.defaultDebtor;
          const kb = {
            id: 'kb_' + C.uuid(), customerName: debtor, title: o.kasbonTitle, note: parts.map((p) => p.note).filter(Boolean).join(' · '), amount: total,
            costAmount: cost, createdAtMillis: now, isSettled: false, settledAtMillis: 0, settledMethod: ''
          };
          d.kasbonEntries.unshift(kb);
          events.push(['KASBON', kb.id, 'UPSERT', 'Kasbon ' + debtor + ': Rp' + total]);
          message = 'Masuk Kasbon ' + debtor + ' (' + C.formatRupiah(total) + ').';
        } else if (o.method === 'SPLIT') {
          let cashLeft = Math.min(Math.max(o.splitCash || 0, 0), total);
          const cashTotal = cashLeft;
          parts.forEach((part) => {
            const c = Math.min(cashLeft, part.amount); cashLeft -= c;
            const q = part.amount - c;
            if (c > 0) mk(part, 'TUNAI', c, ' [Split Tunai]', true);
            if (q > 0) mk(part, 'QRIS', q, ' [Split QRIS]', c === 0);
          });
          message = 'Split bayar: Tunai ' + C.formatRupiah(cashTotal) + ' + QRIS ' + C.formatRupiah(total - cashTotal) + '.';
        } else {
          parts.forEach((part) => mk(part, o.method, part.amount, '', true));
          message = 'Lunas ' + C.formatRupiah(total) + ' · ' + o.method + (parts.length > 1 ? ' (rental & kasir tercatat terpisah)' : '') + '.';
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
      const rentalFee = Math.max(0, o.rentalFee || 0);
      const customer = (o.kasbonName || '').trim() || (m.customerName || '').trim();
      const orderSummary = orders.map((i) => i.quantity + 'x ' + C.orderTitle(i)).join(', ');
      const userNote = (o.note || '').trim();
      const parts = [{
        title: 'Rental ' + m.name + ' ' + m.consoleType + (customer ? ' (' + customer + ')' : ''), category: 'Rental', amount: rentalFee, cost: 0,
        note: [m.isPrepaid ? 'Paket ' + m.durationMinutes + ' mnt' : 'Open Billing', userNote].filter(Boolean).join(' · ')
      }];
      if (orders.length) {
        parts.push({
          title: 'Kasir ' + m.name + ' · ' + orders.reduce((a, i) => a + i.quantity, 0) + ' item' + (customer ? ' (' + customer + ')' : ''), category: 'Kasir', amount: ordersTotal,
          cost: orders.reduce((a, i) => a + C.orderTotalCost(i), 0), note: orderSummary
        });
      }
      Store._recordSale({
        whenMillis: o.whenMillis, method: o.method, splitCash: o.splitCash, kasbonName: o.kasbonName, items: orders, parts, monitorId: m.monitorId,
        kasbonTitle: 'Rental ' + m.name + ' ' + m.consoleType + (orders.length ? ' + Kasir' : ''), defaultDebtor: customer || 'Pelanggan ' + m.name,
        afterSale: () => { Store._resetMonitor(m); m.totalSessions += 1; m.totalRevenue += rentalFee + ordersTotal; }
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
        whenMillis: o.whenMillis, method: o.method, splitCash: o.splitCash, kasbonName: o.kasbonName, items, defaultDebtor: 'Pelanggan Kasir', kasbonTitle: 'Kasir · ' + qty + ' item',
        parts: [{ title: 'Kasir · ' + qty + ' item', category: 'Kasir', amount: Store.cartTotal(), cost: items.reduce((a, i) => a + C.orderTotalCost(i), 0),
          note: [itemText, (o.note || '').trim()].filter(Boolean).join(' · ') }]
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
    /** Lunaskan beberapa kasbon satu orang sekaligus: satu transaksi pemasukan dengan total, rinciannya di catatan. */
    settleKasbonGroup(ids, method) {
      const ks = Store.data.kasbonEntries.filter((x) => ids.includes(x.id) && !x.isSettled); if (!ks.length) return;
      const now = Date.now(); const name = ks[0].customerName;
      const amount = ks.reduce((a, k) => a + k.amount, 0), cost = ks.reduce((a, k) => a + (k.costAmount || 0), 0);
      const tx = C.newTx({
        timestampMillis: now, dateLabel: C.dateLabel(now), paymentMethod: method, category: 'Pelunasan Kasbon', title: 'Lunas Kasbon · ' + name,
        note: ks.length + ' kasbon: ' + ks.map((k) => (k.note || k.title)).join('; '), amount, costAmount: cost
      });
      Store.mutate((d) => {
        ks.forEach((k) => Object.assign(k, { isSettled: true, settledAtMillis: now, settledMethod: method }));
        d.transactions.unshift(tx);
      }, ks.map((k) => ['KASBON', k.id, 'SETTLE', 'Lunas kasbon ' + name + ' (' + method + ' Rp' + k.amount + ')']));
      Store.toast('Kasbon ' + name + ' lunas semua (' + C.formatRupiah(amount) + ' · ' + method + ').');
    },
    deleteKasbon(id) {
      const k = Store.data.kasbonEntries.find((x) => x.id === id); if (!k) return;
      Store.mutate((d) => { d.kasbonEntries = d.kasbonEntries.filter((x) => x.id !== id); Store._tomb(d, 'kb', id); }, [['KASBON', id, 'DELETE', 'Hapus kasbon ' + id]]);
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
      const before = existing ? existing.stock : 0;
      Store.mutate((d) => {
        const i = d.products.findIndex((p) => p.id === prod.id);
        if (i >= 0) d.products[i] = prod; else d.products.push(prod);
        if (existing && before !== prod.stock) Store._logSO(d, prod, before, prod.stock);
      }, [['PRODUCT', prod.id, 'UPSERT', 'Produk ' + prod.name + ' (Stok ' + prod.stock + ')']]);
      Store.toast('Produk ' + name + ' disimpan.');
    },
    deleteProduct(id) {
      const p = Store.product(id); if (!p) return;
      Store.mutate((d) => { d.products = d.products.filter((x) => x.id !== id); Store._tomb(d, 'prod', id); }, [['PRODUCT', id, 'DELETE', 'Hapus produk ' + p.name]]);
      Store.toast('Produk ' + p.name + ' dihapus.');
    },
    _logSO(d, p, before, after) {
      d.stockEntries.unshift({ id: 'stk_' + C.uuid(), kind: 'SO', timestampMillis: Date.now(), store: '', note: 'Koreksi/SO stok', total: 0, payMethod: '', txId: '',
        lines: [{ productId: p.id, productName: p.name, quantity: after - before, unitCost: 0, before, after }] });
    },
    /** Catat barang masuk (belanja). o: {store, note, whenMillis, lines:[{productId, quantity, unitCost}], updateBuyPrice, payMethod: ''|'TUNAI'|'QRIS'} */
    addStockIn(o) {
      const lines = (o.lines || []).map((l) => ({ p: Store.product(l.productId), q: Math.trunc(+l.quantity || 0), c: Math.max(0, +l.unitCost || 0) })).filter((l) => l.p && l.q > 0);
      if (!lines.length) return false;
      const when = o.whenMillis || Date.now();
      const total = lines.reduce((a, l) => a + l.q * l.c, 0);
      const store = (o.store || '').trim();
      const entry = {
        id: 'stk_' + C.uuid(), kind: 'IN', timestampMillis: when, store, note: (o.note || '').trim(), total, payMethod: total > 0 ? o.payMethod || '' : '', txId: '',
        lines: lines.map((l) => ({ productId: l.p.id, productName: l.p.name, quantity: l.q, unitCost: l.c, before: l.p.stock, after: l.p.stock + l.q }))
      };
      const events = [['STOCK', entry.id, 'UPSERT', 'Barang masuk ' + lines.length + ' item (Rp' + total + ')']];
      Store.mutate((d) => {
        lines.forEach((l) => { const p = d.products.find((x) => x.id === l.p.id); p.stock += l.q; if (o.updateBuyPrice && l.c > 0) p.buyPrice = l.c; });
        if (entry.payMethod) {
          const tx = C.newTx({
            timestampMillis: when, dateLabel: C.dateLabel(when), type: 'EXPENSE', paymentMethod: entry.payMethod, category: C.STOCK_CATEGORY,
            title: 'Belanja stok' + (store ? ' · ' + store : ''), note: lines.map((l) => l.q + 'x ' + l.p.name).join(', '), amount: total
          });
          entry.txId = tx.id; d.transactions.unshift(tx); events.push(['TX', tx.id, 'UPSERT', tx.title + ' (Rp' + total + ')']);
        }
        d.stockEntries.unshift(entry);
      }, events);
      Store.toast('Barang masuk dicatat: ' + lines.length + ' item' + (total ? ' · ' + C.formatRupiah(total) : '') + '.');
      return true;
    },
    deleteStockEntry(id) {
      const e = Store.data.stockEntries.find((x) => x.id === id); if (!e) return;
      Store.mutate((d) => {
        if (e.kind === 'IN') e.lines.forEach((l) => { const p = d.products.find((x) => x.id === l.productId); if (p) p.stock = Math.max(0, p.stock - l.quantity); });
        if (e.txId) { d.transactions = d.transactions.filter((t) => t.id !== e.txId); Store._tomb(d, 'tx', e.txId); }
        d.stockEntries = d.stockEntries.filter((x) => x.id !== id); Store._tomb(d, 'stk', id);
      }, [['STOCK', id, 'DELETE', 'Hapus riwayat stok ' + id]]);
      Store.toast(e.kind === 'IN' ? 'Riwayat dihapus, stok dikembalikan.' : 'Riwayat SO dihapus.');
    },
    adjustStock(id, delta) {
      const p = Store.product(id); if (!p) return;
      Store.mutate(() => { p.stock = Math.max(0, p.stock + delta); }, [['PRODUCT', id, 'STOCK_ADJUST', 'Ubah stok ' + id + ' (' + (delta >= 0 ? '+' : '') + delta + ')']]);
    },
    setStock(id, n) {
      const p = Store.product(id); if (!p) return;
      const before = p.stock;
      Store.mutate((d) => { p.stock = Math.max(0, Math.trunc(n)); if (before !== p.stock) Store._logSO(d, p, before, p.stock); }, [['PRODUCT', id, 'STOCK_OPNAME', 'SO stok ' + id + ' = ' + n]]);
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
      if (o.whenMillis) { tx.timestampMillis = o.whenMillis; tx.dateLabel = C.dateLabel(o.whenMillis); }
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
        if (f.whenMillis && C.dateLabel(f.whenMillis) !== C.dateLabel(tx.timestampMillis)) { tx.timestampMillis = f.whenMillis; tx.dateLabel = C.dateLabel(f.whenMillis); }
      }, [['TX', id, 'UPSERT', tx.title + ' (Rp' + tx.amount + ')']]);
      Store.toast('Koreksi transaksi berhasil disimpan.');
    },
    deleteTx(id) {
      Store.mutate((d) => { d.transactions = d.transactions.filter((t) => t.id !== id); Store._tomb(d, 'tx', id); }, [['TX', id, 'DELETE', 'Hapus transaksi ' + id]]);
      Store.toast('Transaksi dihapus dari buku kas.');
    },

    // ---------- Pengaturan ----------
    setTheme(t) { Store.settings.theme = t; Store.persist(); Store.emit(); },
    saveSyncConfig(url, token, auto) {
      Store.settings.syncUrl = (url || '').trim(); Store.settings.syncToken = (token || '').trim(); 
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
        transactions: p.transactions, kasbonEntries: p.kasbonEntries, archiveEntries: p.archiveEntries, stockEntries: p.stockEntries || [],
        deleted: p.deleted || [], monthSummaries: p.monthSummaries || []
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
    busy: false, queued: false, timer: null, poll: null, everOk: false,
    configured() { return !!(Store.settings.syncUrl && Store.settings.syncToken); },
    status(state, message) {
      Store.sync = { state, message };
      if (state === 'ok') { Sync.everOk = true; Store.meta.lastSyncMillis = Date.now(); Store.meta.lastSyncStatus = message; Store.persist(); }
      Store.emit();
    },
    schedule() {
      if (!Sync.configured()) return;
      clearTimeout(Sync.timer);
      Sync.timer = setTimeout(() => Sync.run(), 1500);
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
      if (json.conflict) { const e = new Error('Server berubah saat mengirim'); e.conflict = true; throw e; }
      if (json.revision == null) throw new Error('Server tidak mengonfirmasi penyimpanan (Apps Script lama? Tempel Code.gs terbaru dan deploy ulang).');
      Store.meta.revision = Math.trunc(+json.revision);
      Store.meta.outbox = Store.meta.outbox.slice(events.length);
      if (Store.meta.mutations === snapshot) Store.meta.dirty = false;
      Store.persist(true);
      return json;
    },
    /** Satu putaran: tarik dulu, gabungkan kalau berbeda, lalu dorong. Server menolak kalau revisi sudah berubah (CAS), maka diulang. */
    async run(opts) {
      opts = opts || {};
      if (!Sync.configured()) { if (opts.manual) Store.toast('Isi URL Apps Script dan token dulu di Menu.'); return; }
      if (Sync.busy) { Sync.queued = true; return; }
      Sync.busy = true;
      Sync.status('syncing', 'Menyinkronkan...');
      try {
        for (let attempt = 0; attempt < 4; attempt++) {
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
            return;
          }
          let note = 'terkirim';
          if (!remote.isEmpty && remote.revision !== Store.meta.revision) {
            Store.data = Object.assign({}, Store.data, C.mergeUnion(Store.data, remote));
            Store.meta.revision = remote.revision; Store.persist(true);
            note = 'digabung dengan data terbaru';
          }
          try {
            const r = await Sync.push();
            Sync.status('ok', 'Tersinkron · Rev ' + Store.meta.revision + ' (' + (r.message || note) + ')');
            return;
          } catch (e) { if (!e.conflict) throw e; }
        }
        throw new Error('Server terus berubah. Coba lagi sebentar.');
      } catch (e) {
        Sync.status(e.offline ? 'offline' : 'error', e.message);
      } finally {
        Sync.busy = false; Store.emit();
        if (Sync.queued) { Sync.queued = false; Sync.schedule(); }
      }
    },
    /** Arsipkan bulan-bulan lama ke tab Sheets "Arsip_YYYY-MM". Data lokal baru dihapus setelah server mengonfirmasi jumlahnya. */
    async archiveOld(keepDays) {
      const plan = C.planArchive(Store.data.transactions, Date.now(), keepDays || 60);
      if (!plan.length) return 'Tidak ada bulan yang perlu diarsipkan.';
      await Sync.run({ manual: true });
      if (Store.sync.state !== 'ok' || Store.meta.dirty) throw new Error('Sinkron dulu sampai hijau sebelum mengarsipkan.');
      for (const g of plan) {
        const json = await Sync._fetchJson(Store.settings.syncUrl, { method: 'POST', headers: { 'Content-Type': 'text/plain;charset=utf-8' },
          body: JSON.stringify({ action: 'archive_put', token: Store.settings.syncToken, month: g.month, txs: g.txs }) });
        if (!json.ok || json.count !== g.txs.length) throw new Error('Server belum mengonfirmasi arsip ' + g.month + '. Tidak ada data yang dihapus.');
      }
      Store.mutate((d) => {
        plan.forEach((g) => {
          const ids = new Set(g.txs.map((t) => t.id));
          d.transactions = d.transactions.filter((t) => !ids.has(t.id));
          d.monthSummaries = C.addMonthSummary(d.monthSummaries || [], C.summarizeMonth(g.month, g.txs));
          g.txs.forEach((t) => Store._tomb(d, 'tx', t.id));
        });
      }, plan.map((g) => ['ARCHIVE', g.month, 'ARCHIVE', 'Arsip ' + g.month + ' (' + g.txs.length + ' transaksi)']));
      return 'Diarsipkan: ' + plan.map((g) => g.month + ' (' + g.txs.length + ')').join(', ') + '. Saldo tetap sama.';
    },
    start() {
      const go = () => { if (Sync.configured()) Sync.run(); };
      document.addEventListener('visibilitychange', () => { if (document.visibilityState === 'visible') go(); else Store.persist(true); });
      window.addEventListener('online', () => { go(); });
      window.addEventListener('pagehide', () => Store.persist(true));
      let n = 0;
      Sync.poll = setInterval(() => { n++; if (document.visibilityState !== 'visible') return; if (Store.lock() || n % 3 === 0) go(); }, 15000);
      go();
    }
  };

  window.addEventListener('error', (e) => {
    const m = String((e && e.message) || ''); if (/ResizeObserver/i.test(m)) return;
    Store.runtimeError = 'Kesalahan: ' + m; Store.emit();
  });
  window.addEventListener('unhandledrejection', (e) => {
    const r = e && e.reason; if (r && r.locked) return;
    Store.runtimeError = 'Kesalahan: ' + String((r && r.message) || r); Store.emit();
  });

  root.AlifiaStore = Store;
  root.AlifiaSync = Sync;
})(typeof globalThis !== 'undefined' ? globalThis : this);
