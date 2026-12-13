const test = require('node:test');
const assert = require('node:assert');
const C = require('../js/core.js');

test('tarif rental sama dengan app Android', () => {
  const f = (m) => C.calculateFee(m, 6000, 10000);
  assert.strictEqual(f(0), 0);
  assert.strictEqual(f(1), 1000);
  assert.strictEqual(f(30), 3000);
  assert.strictEqual(f(60), 6000);
  assert.strictEqual(f(90), 9000);
  assert.strictEqual(f(110), 10000); // sisa < 2 jam dibatasi harga paket 2 jam
  assert.strictEqual(f(120), 10000);
  assert.strictEqual(f(150), 13000);
  assert.strictEqual(f(180), 16000); // cocok dengan "Rental TV 06 PS3 (TUNAI Rp16000)" di Sheets
  assert.strictEqual(f(240), 20000);
});

test('open billing minimal 1 menit & pembulatan ke atas', () => {
  assert.strictEqual(C.calculateOpenFeeMillis(10_000, 6000, 10000), 1000);
  assert.strictEqual(C.calculateOpenFeeMillis(61_000, 6000, 10000), C.calculateFee(2, 6000, 10000));
  assert.strictEqual(C.calculateOpenFeeMillis(3 * 3600_000, 6000, 10000), 16000);
});

test('openRentalFee: prepaid pakai nominal prepaid', () => {
  const s = { ratePs3: 6000, ratePs3TwoHours: 10000 };
  const m = Object.assign(C.newMonitor(1), { isActive: true, isPrepaid: true, startTimeMillis: 1, prepaidAmount: 6000 });
  assert.strictEqual(C.openRentalFee(m, 999999, s), 6000);
  assert.strictEqual(C.openRentalFee(C.newMonitor(2), 5, s), 0);
});

test('formatRupiah', () => {
  assert.strictEqual(C.formatRupiah(0), 'Rp0');
  assert.strictEqual(C.formatRupiah(188000), 'Rp188.000');
  assert.strictEqual(C.formatRupiah(-1500), '-Rp1.500');
});

test('data awal: 21 produk, 6 monitor, 3 catatan kas awal (Rp188.000 saldo)', () => {
  assert.strictEqual(C.starterProducts().length, 21);
  assert.strictEqual(C.starterMonitors().length, 6);
  const s = C.computeSummary(C.starterCashSummary(), []);
  assert.strictEqual(s.cashIn, 110000);
  assert.strictEqual(s.qrisIn, 80000);
  assert.strictEqual(s.expense, 2000);
  assert.strictEqual(s.net, 188000);
});

test('tukar cash: bukan omzet/pengeluaran, memindahkan tunai ke QRIS', () => {
  const txs = C.starterCashSummary().concat([C.newTx({ type: 'EXCHANGE', paymentMethod: 'QRIS', category: 'Tukar Cash', amount: 50000 })]);
  const s = C.computeSummary(txs, []);
  assert.strictEqual(s.income, 190000);
  assert.strictEqual(s.expense, 2000);
  assert.strictEqual(s.exchangeTotal, 50000);
  assert.strictEqual(s.cashDrawer, 110000 - 2000 - 50000);
  assert.strictEqual(s.qrisBalance, 80000 + 50000);
  assert.strictEqual(s.net, 188000);
});

test('laporan periode: harian/mingguan/bulanan memisahkan transaksi per periode', () => {
  const now = new Date(2026, 11, 4, 12, 0, 0).getTime(); // Jum 4 Des 2026
  const at = (d, h, o) => C.newTx(Object.assign({ timestampMillis: new Date(2026, 11, d, h, 0, 0).getTime() }, o));
  const txs = [
    at(4, 9, { amount: 10000, category: 'Rental', costAmount: 0 }),
    at(4, 10, { amount: 5000, category: 'Kasir', paymentMethod: 'QRIS', costAmount: 2000 }),
    at(4, 11, { type: 'EXPENSE', amount: 3000 }),
    at(4, 13, { type: 'EXCHANGE', paymentMethod: 'QRIS', amount: 20000, category: 'Tukar Cash' }),
    at(3, 9, { amount: 7000, category: 'Rental' }),
    at(1, 9, { amount: 4000, category: 'Rental' }),   // Selasa minggu yang sama
    at(30 - 30 + 29, 9, {})                           // placeholder (nominal 0)
  ];
  txs[txs.length - 1].timestampMillis = new Date(2026, 10, 29, 9).getTime(); // 29 Nov (minggu lalu)
  txs[txs.length - 1].amount = 9000;

  const hari = C.buildPeriods(txs, 'HARI', now);
  assert.strictEqual(hari.length, 14);
  const h0 = hari[0];
  assert.strictEqual(h0.cashIn, 10000);
  assert.strictEqual(h0.qrisIn, 5000);
  assert.strictEqual(h0.omzet, 15000);
  assert.strictEqual(h0.expense, 3000);
  assert.strictEqual(h0.cogs, 2000);
  assert.strictEqual(h0.profit, 15000 - 2000 - 3000);
  assert.strictEqual(h0.exchangeTotal, 20000);
  assert.strictEqual(h0.rental, 10000);
  assert.strictEqual(h0.canteen, 5000);
  assert.strictEqual(hari[1].omzet, 7000);
  assert.strictEqual(hari[0].label, 'Jum, 4 Des');

  const minggu = C.buildPeriods(txs, 'MINGGU', now);
  assert.strictEqual(minggu[0].label, '30 Nov - 6 Des'); // Senin 30 Nov .. Minggu 6 Des
  assert.strictEqual(minggu[0].omzet, 15000 + 7000 + 4000);
  assert.strictEqual(minggu[1].omzet, 9000);            // 29 Nov masuk minggu sebelumnya

  const bulan = C.buildPeriods(txs, 'BULAN', now);
  assert.strictEqual(bulan[0].label, 'Des 2026');
  assert.strictEqual(bulan[0].omzet, 26000);
  assert.strictEqual(bulan[1].label, 'Nov 2026');
  assert.strictEqual(bulan[1].omzet, 9000);
});

test('normalizePayload membaca format backup Android & alias lama', () => {
  const p = C.normalizePayload({ ok: true, revision: 3, data: {
    products: [{ id: 'a', name: 'X', sellPrice: 5000 }],
    transaksi: [{ id: 't', nominal: 1000, tanggal: '2026-12-03', type: 'exchange' }],
    kasbon: [{ id: 'k', amount: 7000 }],
    arsip: [{ id: 'r', tunai: 5 }]
  } });
  assert.strictEqual(p.revision, 3);
  assert.strictEqual(p.products[0].sellPrice, 5000);
  assert.strictEqual(p.transactions[0].amount, 1000);
  assert.strictEqual(p.transactions[0].type, 'EXCHANGE');
  assert.strictEqual(p.kasbonEntries[0].amount, 7000);
  assert.strictEqual(p.archiveEntries[0].cashIn, 5);
  assert.strictEqual(C.normalizePayload({}).products.length, 0);
});

test('mergeUnion: gabung per id, versi lokal menang', () => {
  const a = { products: [{ id: 'p1', stock: 1, sortOrder: 1 }], monitors: [], transactions: [{ id: 't1', amount: 1, timestampMillis: 1 }], kasbonEntries: [], archiveEntries: [] };
  const b = { products: [{ id: 'p1', stock: 9, sortOrder: 1 }, { id: 'p2', stock: 2, sortOrder: 2 }], monitors: [],
    transactions: [{ id: 't1', amount: 99, timestampMillis: 1 }, { id: 't2', amount: 5, timestampMillis: 2 }], kasbonEntries: [], archiveEntries: [] };
  const m = C.mergeUnion(a, b);
  assert.strictEqual(m.products.length, 2);
  assert.strictEqual(m.products.find((p) => p.id === 'p1').stock, 1);
  assert.strictEqual(m.transactions.length, 2);
  assert.strictEqual(m.transactions.find((t) => t.id === 't1').amount, 1);
});

test('order helpers: add-on, subtotal, HPP', () => {
  const it = { productId: 'a', productName: 'INDOMIE', unitPrice: 7000, quantity: 2, withAddon: true, addonName: 'Telur', addonPrice: 5000, unitBuyPrice: 3500, addonIngredientProductId: 'e', addonCostPrice: 2500 };
  assert.strictEqual(C.orderSubtotal(it), 24000);
  assert.strictEqual(C.orderTotalCost(it), 12000);
  assert.strictEqual(C.orderTitle(it), 'INDOMIE + Telur');
  const list = C.mergeOrderInto([it], Object.assign({}, it, { quantity: 1 }));
  assert.strictEqual(list.length, 1);
  assert.strictEqual(list[0].quantity, 3);
});

test('belanja stok memotong kas tapi tidak profit; dayBucket per tanggal', () => {
  const C = require('../js/core.js');
  const t = (o) => C.newTx(Object.assign({ timestampMillis: new Date(2026, 11, 5, 10).getTime() }, o));
  const txs = [
    t({ type: 'INCOME', paymentMethod: 'TUNAI', category: 'Kasir', amount: 10000, costAmount: 4000 }),
    t({ type: 'EXPENSE', paymentMethod: 'TUNAI', category: C.STOCK_CATEGORY, amount: 30000 }),
    t({ type: 'EXPENSE', paymentMethod: 'TUNAI', category: 'Lainnya', amount: 1000 }),
    t({ type: 'INCOME', paymentMethod: 'TUNAI', category: 'Rental', amount: 6000, timestampMillis: new Date(2026, 11, 6, 10).getTime() })
  ];
  const s = C.computeSummary(txs, []);
  assert.equal(s.cashDrawer, 10000 + 6000 - 31000);
  assert.equal(s.profit, 16000 - 4000 - 1000);
  const d = C.dayBucket(txs, '2026-12-05');
  assert.equal(d.transactions.length, 3); assert.equal(d.canteen, 10000); assert.equal(d.rental, 0); assert.equal(d.profit, 10000 - 4000 - 1000);
  assert.equal(C.dayBucket(txs, '2026-12-06').rental, 6000);
});

test('hapus lalu Gabungkan: data yang dihapus tidak hidup lagi (tombstone)', () => {
  const C = require('../js/core.js');
  const mk = (id) => C.newTx({ id, title: id, amount: 1000 });
  const remote = { products: [], monitors: [], transactions: [mk('a'), mk('b')], kasbonEntries: [], archiveEntries: [], stockEntries: [], deleted: [], monthSummaries: [] };
  const local = { products: [], monitors: [], transactions: [mk('a')], kasbonEntries: [], archiveEntries: [], stockEntries: [], deleted: [{ k: 'tx', id: 'b', at: Date.now() }], monthSummaries: [] };
  const m = C.mergeUnion(local, remote);
  assert.deepEqual(m.transactions.map((t) => t.id), ['a']);
  assert.equal(m.deleted.length, 1);
  // sebaliknya: remote yang menghapus
  const m2 = C.mergeUnion(Object.assign({}, remote, { deleted: [] }), Object.assign({}, local, { transactions: [mk('a')] }));
  assert.deepEqual(m2.transactions.map((t) => t.id), ['a']);
});

test('arsip bulanan: saldo total tetap sama setelah transaksi lama diarsipkan', () => {
  const C = require('../js/core.js');
  const now = new Date(2026, 11, 7, 10).getTime();
  const mk = (y, m, d, o) => C.newTx(Object.assign({ timestampMillis: new Date(y, m, d, 12).getTime(), type: 'INCOME', paymentMethod: 'TUNAI', category: 'Kasir', amount: 10000, costAmount: 4000 }, o));
  const txs = [mk(2026, 8, 5), mk(2026, 8, 20, { paymentMethod: 'QRIS' }), mk(2026, 9, 3), mk(2026, 10, 15, { type: 'EXPENSE', category: 'Operasional', amount: 3000 }),
    mk(2026, 11, 6), mk(2026, 8, 9, { type: 'EXCHANGE', paymentMethod: 'QRIS', amount: 20000 })];
  const before = C.computeSummary(txs, []);
  const plan = C.planArchive(txs, now, 60);
  assert.deepEqual(plan.map((g) => g.month), ['2026-09']);               // Sep penuh sudah > 60 hari; Okt belum
  assert.equal(plan[0].txs.length, 3);
  let months = [];
  plan.forEach((g) => { months = C.addMonthSummary(months, C.summarizeMonth(g.month, g.txs)); });
  const keep = txs.filter((t) => !plan[0].txs.includes(t));
  const after = C.computeSummary(keep, [], months);
  ['cashIn', 'qrisIn', 'expense', 'cogs', 'cashDrawer', 'qrisBalance', 'profit', 'exchangeTotal'].forEach((k) => assert.equal(after[k], before[k], k));
  assert.equal(C.normalizePayload({ monthSummaries: months }).monthSummaries[0].month, '2026-09');
});

test('rekap WA mengikuti tanggal yang dipilih', () => {
  const C = require('../js/core.js');
  const mk = (d, o) => C.newTx(Object.assign({ timestampMillis: new Date(2026, 11, d, 13).getTime(), type: 'INCOME', paymentMethod: 'TUNAI', category: 'Kasir', amount: 10000 }, o));
  const state = { transactions: [mk(10), mk(10, { amount: 5000, paymentMethod: 'QRIS' }), mk(12, { amount: 7000 })], kasbonEntries: [], monitors: [], products: [] };
  const r10 = C.buildRecap(state, {}, new Date(2026, 11, 10, 12).getTime());
  assert.match(r10, /Tanggal: 2026-12-10/); assert.match(r10, /Tunai Masuk : Rp10\.000/); assert.match(r10, /QRIS Masuk  : Rp5\.000/);
  const r12 = C.buildRecap(state, {}, new Date(2026, 11, 12, 12).getTime());
  assert.match(r12, /Tunai Masuk : Rp7\.000/); assert.match(r12, /QRIS Masuk  : Rp0/);
});
