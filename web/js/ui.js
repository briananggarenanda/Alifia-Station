/* Alifia Station Web - antarmuka. Render ulang tampilan saat state berubah; modal terpisah agar input tidak hilang. */
(function () {
  'use strict';
  const C = AlifiaCore, S = AlifiaStore, Y = AlifiaSync;
  const $ = (s, r) => (r || document).querySelector(s);
  const esc = (v) => String(v == null ? '' : v).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  const rp = C.formatRupiah;

  const ui = { tab: 'home', kasTab: 'kas', period: 'HARI', stokTab: 'stok', sinFilter: 'Semua', kasDate: '', stokFilter: 'Semua', kasFilter: 'Semua', selBucket: null, search: '', stokSearch: '', modalFn: null, kasirCat: 'Semua', showSettled: false, kbOpen: {} };

  const NAV = [['home', '🎮', 'Beranda'], ['kasir', '🛒', 'Kasir'], ['stok', '📦', 'Stok'], ['kas', '📒', 'Buku Kas'], ['menu', '⚙️', 'Menu']];
  const CATS = ['Rental', 'Kasir', 'Lainnya', 'Belum dirinci'];

  // ---------- util DOM ----------
  function preserveFocus(fn) {
    const a = document.activeElement;
    const id = a && a.id, s = a && a.selectionStart, e = a && a.selectionEnd;
    fn();
    if (id) { const n = document.getElementById(id); if (n) { n.focus(); try { n.setSelectionRange(s, e); } catch (x) {} } }
  }
  function openModal(html, mount) {
    const m = $('#modal'); m.innerHTML = '<div class="sheet">' + html + '</div>'; m.hidden = false;
    S.modalOpen = true; ui.modalFn = mount || null; if (mount) mount(m);
  }
  function closeModal() { const m = $('#modal'); m.hidden = true; m.innerHTML = ''; S.modalOpen = false; ui.modalFn = null; }
  function toastShow(msg) {
    const t = $('#toast'); t.textContent = msg; t.hidden = false;
    clearTimeout(toastShow.t); toastShow.t = setTimeout(() => { t.hidden = true; }, 3200);
  }
  const num = (id) => Math.trunc(+(($('#' + id) || {}).value || 0)) || 0;
  const val = (id) => (($('#' + id) || {}).value || '').trim();

  // ---------- header & nav ----------
  const IC = {
    home: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="12" rx="2"/><path d="M8 20h8M12 16v4"/></svg>',
    kasir: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="7" y="3" width="10" height="5" rx="1"/><path d="M4 12h16l1 7H3z"/><path d="M8 15h.01M12 15h.01M16 15h.01"/></svg>',
    stok: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="4" rx="1"/><path d="M5 8v11h14V8M10 12h4"/></svg>',
    kas: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M6 6h12a2 2 0 0 1 2 2v12H8a2 2 0 0 1-2-2z"/><path d="M4 18V4h12"/></svg>',
    menu: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="12" cy="12" r="3"/><path d="M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M4.9 19.1L7 17M17 7l2.1-2.1"/></svg>',
    share: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><circle cx="18" cy="5" r="3"/><circle cx="6" cy="12" r="3"/><circle cx="18" cy="19" r="3"/><path d="M8.6 10.5l6.8-4M8.6 13.5l6.8 4"/></svg>',
    sync: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M20 12a8 8 0 0 1-14 5.3M4 12a8 8 0 0 1 14-5.3"/><path d="M18 3v4h-4M6 21v-4h4"/></svg>',
    search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><circle cx="11" cy="11" r="7"/><path d="M20 20l-4-4"/></svg>',
    edit: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 20h4L19 9l-4-4L4 16z"/></svg>'
  };
  function renderTop() {
    const st = S.sync;
    const titles = {
      home: ['Alifia Station', 'v1.0 · Rev ' + S.meta.revision + ' · Minimalist UI'],
      kasir: ['Kasir', S.data.products.filter((p) => p.category !== 'Bahan Add-on').length + ' produk · Tunai, QRIS, Split, Kasbon'],
      stok: ['Stok & SO', 'Stok produk, riwayat barang masuk, dan koreksi stok'],
      kas: ['Statistik & Kas', 'Buku kas aktif, kasbon, analitik omzet, & arsip'],
      menu: ['Pengaturan', 'Alifia Station Web v1.0 · Minimalist UI']
    };
    const t = S.meta.initialized ? titles[ui.tab] : ['Alifia Station', 'Setup awal'];
    const dirty = S.meta.dirty;
    const state = !Y.configured() ? '' : st.state === 'idle' ? (dirty ? 'pending' : 'ok') : st.state === 'ok' && dirty ? 'pending' : st.state;
    const syncLabel = { '': 'Atur sync', ok: 'Tersinkron', pending: 'Menunggu', syncing: 'Sinkron...', offline: 'Offline', error: 'Gagal sync', conflict: 'Konflik' }[state] || 'Sync';
    $('#top').innerHTML = '<div class="ttl"><h1>' + esc(t[0]) + '</h1><p>' + esc(t[1]) + '</p></div>' +
      (S.meta.initialized ? '<button class="rbtn" data-act="recap" aria-label="Rekap">' + IC.share + '</button>' : '') +
      '<button class="spill ' + esc(state || 'none') + '" data-act="syncnow" aria-label="Sinkron">' + IC.sync + '<span>' + esc(syncLabel) + '</span></button>';
    document.body.dataset.theme = 'minimalis';
    $('#themeColor').content = '#f7f7f5';
  }
  function renderNav() {
    const unpaid = S.data.kasbonEntries.filter((k) => !k.isSettled).length;
    $('#nav').innerHTML = NAV.map((n) => '<button class="' + (ui.tab === n[0] ? 'on' : '') + '" data-act="tab" data-v="' + n[0] + '"><span class="ic">' + IC[n[0]] + '</span>' + n[2] +
      (n[0] === 'kas' && unpaid ? '<span class="badge">' + unpaid + '</span>' : '') + '</button>').join('');
  }

  // ---------- Setup awal ----------
  function viewSetup() {
    return '<div class="hero"><div style="font-size:56px">🎮</div><h2>Selamat datang di Alifia Station</h2>' +
      '<p class="muted">Pilih cara mulai. Kalau HP ini sudah pernah dipakai, tarik data dari Google Sheets supaya langsung muncul data terakhir.</p></div>' +
      '<div class="card"><h3>Sudah punya data di Google Sheets?</h3>' +
      '<label>URL Apps Script</label><input id="su_url" placeholder="https://script.google.com/macros/s/.../exec" value="' + esc(S.settings.syncUrl) + '">' +
      '<label>Token (ALIFIA_TOKEN)</label><input id="su_tok" type="password" autocomplete="off" value="' + esc(S.settings.syncToken) + '">' +
      '<button class="p full" style="margin-top:12px" data-act="setuppull">Tarik data dari Sheets</button>' +
      '<p class="small muted">' + esc(S.sync.state === 'error' || S.sync.state === 'offline' ? S.sync.message : '') + '</p></div>' +
      '<div class="card"><h3>Mulai dari nol</h3><p class="small muted">Isi menu kantin standar, 6 TV, dan saldo awal. Bisa dihubungkan ke Sheets nanti di Menu.</p>' +
      '<button class="full" data-act="setupfresh">Mulai dengan data awal</button></div>' +
      '<div class="card"><h3>Punya file backup JSON?</h3><input id="su_file" type="file" accept=".json,application/json"></div>';
  }

  // ---------- Beranda ----------
  function monitorState(m, now) {
    if (!m.isActive) return { cls: '', main: 'Kosong', sub: '', fee: 0, remain: null };
    const el = Math.floor((now - m.startTimeMillis) / 1000);
    if (m.isPrepaid) {
      const rem = m.durationMinutes * 60 - el;
      return { cls: rem <= 0 ? 'late' : rem <= 300 ? 'warn' : 'active', main: rem >= 0 ? C.durationHMS(rem) : '+' + C.durationHMS(-rem),
        sub: 'Paket ' + m.durationMinutes + ' mnt · ' + rp(m.prepaidAmount), fee: m.prepaidAmount, remain: rem };
    }
    return { cls: 'active', main: C.durationHMS(Math.max(el, 0)), sub: 'Open Billing', fee: C.openRentalFee(m, now, S.settings), remain: null };
  }
  function monCard(m, now) {
    const st = monitorState(m, now);
    const orders = C.parseOrders(m.ordersJson);
    const ot = orders.reduce((a, i) => a + C.orderSubtotal(i), 0);
    if (!m.isActive) {
      const r1 = m.hourlyRate > 0 ? m.hourlyRate : S.settings.ratePs3;
      return '<div class="card mon"><div class="row between"><div class="nm"><span class="dot"></span><span data-act="start" data-id="' + m.monitorId + '">' + esc(m.name) + '</span></div><span class="pill">' + esc(m.consoleType) + '</span></div>' +
        '<div class="rate">1j ' + rp(r1) + ' · 2j ' + rp(S.settings.ratePs3TwoHours) + '</div>' +
        '<div class="qb"><button class="soft" data-act="qstart" data-id="' + m.monitorId + '" data-v="60">1j</button><button class="soft" data-act="qstart" data-id="' + m.monitorId + '" data-v="120">2j</button><button data-act="qstart" data-id="' + m.monitorId + '" data-v="open">Loss</button></div></div>';
    }
    return '<div class="card mon full ' + st.cls + '" data-mon="' + m.monitorId + '"><div class="row between"><div class="nm"><span class="dot g"></span>' + esc(m.name) +
      (m.customerName ? ' <span class="small muted" style="font-weight:400">· ' + esc(m.customerName) + '</span>' : '') + '</div><span class="pill in">AKTIF · ' + C.timeOnly(m.startTimeMillis) + '</span></div>' +
      '<div class="timer" data-timer="' + m.monitorId + '">' + st.main + '</div><div class="small muted">' + esc(st.sub) + '</div>' +
      '<div class="small" style="margin:6px 0 10px">Sewa <b data-fee="' + m.monitorId + '">' + rp(st.fee) + '</b>' + (ot ? ' · Pesanan <b>' + rp(ot) + '</b> (' + orders.length + ')' : '') + '</div>' +
      '<div class="chips"><button class="sm p" data-act="checkout" data-id="' + m.monitorId + '">Checkout</button>' +
      '<button class="sm soft" data-act="extend" data-id="' + m.monitorId + '" data-v="30">+30m</button><button class="sm soft" data-act="extend" data-id="' + m.monitorId + '" data-v="60">+1j</button>' +
      '<button class="sm" data-act="order" data-id="' + m.monitorId + '">+ Pesanan</button><button class="sm" data-act="move" data-id="' + m.monitorId + '">Pindah</button>' +
      '<button class="sm o" data-act="cancel" data-id="' + m.monitorId + '">Batal</button></div></div>';
  }
  function spark(vals) {
    const w = 300, h = 60, n = vals.length, max = Math.max.apply(null, vals.concat([1])), min = Math.min.apply(null, vals.concat([0]));
    const pts = vals.map((v, i) => [i * (w / (n - 1)), h - 6 - ((v - min) / ((max - min) || 1)) * (h - 14)]);
    let d = 'M' + pts[0][0] + ',' + pts[0][1];
    for (let i = 1; i < n; i++) { const cx = (pts[i - 1][0] + pts[i][0]) / 2; d += ' C' + cx + ',' + pts[i - 1][1] + ' ' + cx + ',' + pts[i][1] + ' ' + pts[i][0] + ',' + pts[i][1]; }
    return '<svg class="spark" viewBox="0 0 ' + w + ' ' + h + '" preserveAspectRatio="none"><defs><linearGradient id="sg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#5b8dd6" stop-opacity=".25"/><stop offset="1" stop-color="#5b8dd6" stop-opacity="0"/></linearGradient></defs>' +
      '<path d="' + d + ' L' + w + ',' + h + ' L0,' + h + ' Z" fill="url(#sg)"/><path d="' + d + '" fill="none" stroke="#5f8ac1" stroke-width="2.5" stroke-linecap="round" vector-effect="non-scaling-stroke"/></svg>';
  }
  function viewHome() {
    const now = Date.now();
    const sum = S.summary();
    const active = S.data.monitors.filter((m) => m.isActive).length;
    const series = C.buildPeriods(S.data.transactions, 'HARI', now).slice().reverse().map((b) => b.netCash);
    const nProd = S.data.products.filter((p) => p.category !== 'Bahan Add-on').length;
    return '<div class="card"><div class="row between"><div class="small muted">Saldo Kas Bersih</div><span class="pill"><span class="dot' + (active ? ' g' : '') + '"></span> ' + active + '/' + S.data.monitors.length + ' Aktif</span></div>' +
      '<div class="big" style="margin-top:4px">' + rp(sum.net) + '</div>' + spark(series) +
      '<div class="grid3"><div><div class="small muted"><span class="dot g"></span> Tunai</div><b>' + rp(sum.cashIn) + '</b></div><div><div class="small muted"><span class="dot b"></span> QRIS</div><b>' + rp(sum.qrisIn) + '</b></div><div style="text-align:right"><div class="small muted"><span class="dot r"></span> Keluar</div><b>' + rp(sum.expense) + '</b></div></div></div>' +
      '<div class="pgrid2"><div class="card" style="margin:0"><div class="small muted">Profit Bersih</div><div style="font-size:20px;font-weight:600;margin:4px 0">' + rp(sum.profit) + '</div><div class="small ok">' + S.data.transactions.length + ' catatan kas</div></div>' +
      '<div class="card" style="margin:0" data-act="tab" data-v="kasir"><div class="small muted">Kasir Kantin</div><div style="font-size:20px;font-weight:600;margin:4px 0">' + nProd + ' Menu</div><div class="small" style="color:var(--primary-d)">Ketuk untuk pesan →</div></div></div>' +
      '<div style="margin:18px 2px 10px"><div style="font-size:21px;font-weight:600">' + S.data.monitors.length + ' Monitor Rental</div><div class="small muted">1-tap mulai (1j / 2j / Loss) atau ketuk nama TV untuk atur durasi</div></div>' +
      '<div class="mgrid">' + S.data.monitors.map((m) => monCard(m, now)).join('') + '</div>';
  }
  function tickTimers() {
    const now = Date.now();
    S.data.monitors.forEach((m) => {
      const t = document.querySelector('[data-timer="' + m.monitorId + '"]');
      if (!t || !m.isActive) return;
      const st = monitorState(m, now);
      t.textContent = st.main;
      const f = document.querySelector('[data-fee="' + m.monitorId + '"]'); if (f) f.textContent = rp(st.fee);
      const card = t.closest('.mon'); if (card) card.className = 'card mon full ' + st.cls;
    });
    S.checkTimers(now, alarm);
  }
  function alarm(msg, loud) {
    toastShow(msg);
    try { if (navigator.vibrate) navigator.vibrate(loud ? [400, 150, 400, 150, 600] : [200]); } catch (e) {}
    try {
      const A = window.AudioContext || window.webkitAudioContext; if (!A) return;
      alarm.ctx = alarm.ctx || new A(); const c = alarm.ctx; if (c.state === 'suspended') c.resume();
      const n = loud ? 5 : 2;
      for (let i = 0; i < n; i++) {
        const o = c.createOscillator(), g = c.createGain(); o.connect(g); g.connect(c.destination);
        o.frequency.value = loud ? 880 : 660; g.gain.value = 0.15; const t0 = c.currentTime + i * 0.35; o.start(t0); o.stop(t0 + 0.2);
      }
    } catch (e) {}
    if (loud && window.Notification && Notification.permission === 'granted') { try { new Notification('Alifia Station', { body: msg }); } catch (e) {} }
  }

  // ---------- Kasir ----------
  function productCard(p) {
    const out = p.stock <= 0;
    return '<div class="prod ' + (out ? 'out' : '') + '" data-act="addcart" data-id="' + esc(p.id) + '" data-w="0"><div><span class="pill ' + (out ? 'o' : 'g') + '">Stok ' + p.stock + '</span></div><div class="nm">' + esc(p.name) + '</div><div class="pr">' + rp(p.sellPrice) + '</div>' +
      (p.addonName && p.addonPrice > 0 ? '<button class="ad" data-act="addcart" data-id="' + esc(p.id) + '" data-w="1"><span>+ ' + esc(p.addonName) + '</span><span>+' + rp(p.addonPrice) + '</span></button>' : '') + '</div>';
  }
  function viewKasir() {
    const cats = ['Semua'].concat(Array.from(new Set(S.data.products.filter((p) => p.category !== 'Bahan Add-on').map((p) => p.category))));
    const q = ui.search.toLowerCase();
    const list = S.data.products.filter((p) => p.category !== 'Bahan Add-on' && (ui.kasirCat === 'Semua' || p.category === ui.kasirCat) && (!q || p.name.toLowerCase().includes(q)))
      .sort((a, b) => a.sortOrder - b.sortOrder);
    return '<div class="sbox">' + IC.search + '<input id="kasir_q" placeholder="Cari INDOMIE, G.DAY, minuman..." value="' + esc(ui.search) + '"></div>' +
      '<div class="hs">' + cats.map((c) => '<button class="chip ' + (ui.kasirCat === c ? 'on' : '') + '" data-act="kcat" data-v="' + esc(c) + '">' + esc(c) + '</button>').join('') + '</div>' +
      '<div class="pgrid">' + list.map((p) => productCard(p)).join('') + '</div>' + (list.length ? '' : '<p class="muted">Tidak ada menu.</p>') +
      (S.cartCount() ? '<div class="cartbar" data-act="cart"><span>🛒 ' + S.cartCount() + ' item</span><span>' + rp(S.cartTotal()) + ' ›</span></div>' : '');
  }
  function addProductFlow(id, withAddon) { S.addToCart(id, !!withAddon); }

  // ---------- Pembayaran (dipakai checkout rental & kasir) ----------
  function payForm(total, opts) {
    return '<label>Metode bayar</label><div class="chips" id="pm">' +
      ['TUNAI', 'QRIS', 'SPLIT', 'KASBON'].map((m, i) => '<button class="chip ' + (i === 0 ? 'on' : '') + '" data-act="pm" data-v="' + m + '">' + m + '</button>').join('') + '</div>' +
      '<div id="pm_split" hidden><label>Bagian tunai (sisanya QRIS)</label><input id="pm_cash" type="number" inputmode="numeric" min="0" max="' + total + '" placeholder="0"></div>' +
      '<div id="pm_kas" hidden><label>Nama peminjam kasbon</label><input id="pm_name" placeholder="' + esc(opts.defaultName || 'Nama') + '" value="' + esc(opts.defaultName || '') + '"></div>' +
      '<label>Catatan (opsional)</label><input id="pm_note" placeholder="Catatan">' +
      '<label>Tanggal transaksi</label><input id="pm_date" type="date" max="' + C.dateLabel(Date.now()) + '" value="' + C.dateLabel(Date.now()) + '">';
  }
  function readPay() {
    const on = document.querySelector('#pm .chip.on');
    return { method: on ? on.dataset.v : 'TUNAI', splitCash: num('pm_cash'), kasbonName: val('pm_name'), note: val('pm_note'), whenMillis: dateInputToMillis(val('pm_date')) };
  }

  function checkoutModal(id) {
    const m = S.monitor(id); if (!m || !m.isActive) return;
    const now = Date.now(); const st = monitorState(m, now);
    const orders = C.parseOrders(m.ordersJson);
    const ot = orders.reduce((a, i) => a + C.orderSubtotal(i), 0);
    const total = st.fee + ot;
    openModal('<h2>Checkout ' + esc(m.name) + '</h2><div class="small muted">' + esc(st.sub) + (m.customerName ? ' · ' + esc(m.customerName) : '') + '</div>' +
      '<div class="li row between"><span>Sewa rental</span><b>' + rp(st.fee) + '</b></div>' +
      orders.map((o) => '<div class="li row between"><span>' + o.quantity + 'x ' + esc(C.orderTitle(o)) + '</span><b>' + rp(C.orderSubtotal(o)) + '</b></div>').join('') +
      '<div class="row between" style="margin-top:8px"><b>Total</b><span class="big">' + rp(total) + '</span></div>' + payForm(total, { defaultName: m.customerName }) +
      '<button class="p full" style="margin-top:14px" data-act="docheckout" data-id="' + id + '" data-fee="' + st.fee + '">Bayar & selesai</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>');
  }
  function cartModal() {
    if (!S.cart.length) { closeModal(); return; }
    const mons = S.data.monitors.filter((m) => m.isActive);
    openModal('<h2>Keranjang</h2>' + S.cart.map((i) => '<div class="li row between"><div class="grow"><b>' + esc(C.orderTitle(i)) + '</b><div class="small muted">' + rp(C.orderLineUnitPrice(i)) + '</div></div>' +
      '<div class="qty"><button data-act="cq" data-id="' + esc(i.productId) + '" data-w="' + (i.withAddon ? 1 : 0) + '" data-v="-1">−</button><b>' + i.quantity + '</b>' +
      '<button data-act="cq" data-id="' + esc(i.productId) + '" data-w="' + (i.withAddon ? 1 : 0) + '" data-v="1">+</button></div></div>').join('') +
      '<div class="row between" style="margin-top:8px"><b>Total</b><span class="big">' + rp(S.cartTotal()) + '</span></div>' + payForm(S.cartTotal(), { defaultName: 'Pelanggan Kasir' }) +
      '<button class="p full" style="margin-top:14px" data-act="docart">Bayar sekarang</button>' +
      (mons.length ? '<label>Atau masukkan ke tagihan TV</label><div class="chips">' + mons.map((m) => '<button class="chip" data-act="tomon" data-id="' + m.monitorId + '">' + esc(m.name) + '</button>').join('') + '</div>' : '') +
      '<div class="grid2" style="margin-top:12px"><button class="o" data-act="clearcart">Kosongkan</button><button class="o" data-act="close">Tutup</button></div>');
  }

  // ---------- Stok ----------
  function viewStokProduk() {
    const q = ui.stokSearch.toLowerCase();
    const all = S.data.products.slice().sort((a, b) => a.sortOrder - b.sortOrder);
    const cats = ['Semua', 'Stok 0', 'Tersedia'].concat(Array.from(new Set(all.map((p) => p.category))));
    const list = all.filter((p) => (!q || p.name.toLowerCase().includes(q) || p.category.toLowerCase().includes(q)) &&
      (ui.stokFilter === 'Semua' || (ui.stokFilter === 'Stok 0' ? p.stock <= 0 : ui.stokFilter === 'Tersedia' ? p.stock > 0 : p.category === ui.stokFilter)));
    const modal = all.reduce((a, p) => a + p.stock * p.buyPrice, 0);
    const units = all.reduce((a, p) => a + p.stock, 0);
    const zero = all.filter((p) => p.stock <= 0).length;
    const nameOf = (id) => { const x = S.product(id); return x ? x.name : ''; };
    return '<div class="card"><div class="sum4"><div><small>Item</small><b>' + all.length + '</b></div><div><small>Stok 0</small><b style="color:var(--warn)">' + zero + '</b></div><div><small>Unit Fisik</small><b style="color:var(--primary-d)">' + units + '</b></div><div style="text-align:right"><small>Nilai Modal</small><b class="ok">' + rp(modal) + '</b></div></div></div>' +
      '<div class="sbox">' + IC.search + '<input id="stok_q" placeholder="Cari nama produk, bahan add-on..." value="' + esc(ui.stokSearch) + '"></div>' +
      '<div class="hs">' + cats.map((c) => '<button class="chip ' + (ui.stokFilter === c ? 'on' : '') + '" data-act="sfilter" data-v="' + esc(c) + '">' + esc(c) + '</button>').join('') + '</div>' +
      list.map((p) => '<div class="card"><div class="row between" style="align-items:flex-start"><div class="grow"><b style="font-size:16px">' + esc(p.name) + '</b><div class="small muted">' + esc(p.category) + ' · Beli ' + rp(p.buyPrice) + ' · Jual ' + rp(p.sellPrice) + '</div></div>' +
        '<button class="pbtn" data-act="editprod" data-id="' + esc(p.id) + '" aria-label="Edit">' + IC.edit + '</button></div>' +
        '<div class="tags"><span class="pill g">Margin +' + rp(p.sellPrice - p.buyPrice) + '</span>' + (p.totalSoldQty ? '<span class="pill b">Terjual ' + p.totalSoldQty + 'x</span>' : '') +
        (p.addonName ? '<span class="pill">+' + esc(p.addonName) + ' ' + rp(p.addonPrice) + (p.addonIngredientProductId && nameOf(p.addonIngredientProductId) ? ' → ' + esc(nameOf(p.addonIngredientProductId)) : '') + '</span>' : '') + '</div>' +
        '<div class="row between" style="margin-top:10px"><span class="small muted">Stok tercatat</span><div class="qty"><button data-act="stk" data-id="' + esc(p.id) + '" data-v="-1">−</button><span class="n" style="' + (p.stock <= 0 ? 'color:var(--warn)' : '') + '">' + p.stock + '</span><button class="pl" data-act="stk" data-id="' + esc(p.id) + '" data-v="1">+</button></div></div></div>').join('') +
      '<button class="fab" data-act="editprod" data-id="" aria-label="Tambah produk">+</button>';
  }
  function viewStok() {
    const seg = '<div class="seg"><button class="' + (ui.stokTab === 'stok' ? 'on' : '') + '" data-act="stoktab" data-v="stok">' + (ui.stokTab === 'stok' ? '✓ ' : '') + 'Stok</button><button class="' + (ui.stokTab === 'masuk' ? 'on' : '') + '" data-act="stoktab" data-v="masuk">' + (ui.stokTab === 'masuk' ? '✓ ' : '') + 'Barang Masuk</button></div>';
    return seg + (ui.stokTab === 'masuk' ? viewBarangMasuk() : viewStokProduk());
  }
  function viewBarangMasuk() {
    const F = { Semua: () => true, 'Barang Masuk': (e) => e.kind === 'IN', 'Koreksi SO': (e) => e.kind === 'SO' };
    const all = S.data.stockEntries.slice().sort((a, b) => b.timestampMillis - a.timestampMillis);
    const list = all.filter(F[ui.sinFilter] || F.Semua).slice(0, 200);
    const mStart = new Date(); mStart.setDate(1); mStart.setHours(0, 0, 0, 0);
    const month = all.filter((e) => e.kind === 'IN' && e.timestampMillis >= mStart.getTime());
    const monthTotal = month.reduce((a, e) => a + e.total, 0);
    let lastDay = '';
    const cards = list.map((e) => {
      const day = C.dateLabel(e.timestampMillis);
      const head = day !== lastDay ? '<div class="small muted" style="margin:14px 4px 6px">' + esc(day) + '</div>' : '';
      lastDay = day;
      const isIn = e.kind === 'IN';
      const sum = e.lines.slice(0, 3).map((l) => isIn ? l.quantity + 'x ' + l.productName : l.productName + ' ' + l.before + ' → ' + l.after).join(', ') + (e.lines.length > 3 ? ' +' + (e.lines.length - 3) + ' lagi' : '');
      return head + '<div class="tx" data-act="stockdetail" data-id="' + esc(e.id) + '"><div class="row between" style="align-items:flex-start"><div class="grow"><div class="t">' + (isIn ? 'Barang masuk' + (e.store ? ' · ' + esc(e.store) : '') : 'Koreksi stok (SO)') + '</div>' +
        '<div class="small muted">' + esc(C.timeOnly(e.timestampMillis)) + ' · ' + e.lines.length + ' item</div></div>' + (isIn && e.total ? '<div class="amt bad">-' + rp(e.total) + '</div>' : '') + '</div>' +
        '<div class="small muted" style="margin-top:4px">' + esc(sum) + '</div><div class="tags"><span class="pill ' + (isIn ? 'g' : 'o') + '">' + (isIn ? 'Masuk' : 'SO') + '</span>' +
        (e.payMethod ? '<span class="pill b">Kas ' + esc(e.payMethod) + '</span>' : isIn ? '<span class="pill">Tidak potong kas</span>' : '') + '</div></div>';
    }).join('');
    return '<div class="card"><div class="sum4"><div><small>Belanja bulan ini</small><b>' + rp(monthTotal) + '</b></div><div style="text-align:right"><small>Jumlah belanja</small><b>' + month.length + 'x</b></div></div></div>' +
      '<div class="hs">' + Object.keys(F).map((k) => '<button class="chip ' + (ui.sinFilter === k ? 'on' : '') + '" data-act="sinfilter" data-v="' + k + '">' + k + '</button>').join('') + '</div>' +
      (cards || '<p class="muted">Belum ada riwayat. Tekan + untuk mencatat barang masuk.</p>') +
      '<button class="fab" data-act="sinopen" aria-label="Catat barang masuk">+</button>';
  }
  function dateInputToMillis(v) {
    const t = C.dateLabel(Date.now());
    if (!v || v === t) return Date.now();
    const [y, m, d] = v.split('-').map(Number);
    return new Date(y, m - 1, d, 12, 0, 0).getTime();
  }
  function stockInModal(reset) {
    if (reset || !ui.sin) ui.sin = { store: '', note: '', date: C.dateLabel(Date.now()), lines: [], pay: 'TUNAI', upd: true, pid: '', qty: '', cost: '' };
    const x = ui.sin;
    const prods = S.data.products.slice().sort((a, b) => a.name.localeCompare(b.name));
    const total = x.lines.reduce((a, l) => a + l.quantity * l.unitCost, 0);
    openModal('<h2>Catat barang masuk</h2>' +
      '<div class="grid2"><div><label>Tanggal</label><input id="sin_date" type="date" value="' + esc(x.date) + '"></div><div><label>Toko / sumber</label><input id="sin_store" value="' + esc(x.store) + '" placeholder="Mis. Grosir"></div></div>' +
      '<div class="card" style="margin:12px 0 0;box-shadow:none"><b>Tambah barang</b><label>Produk</label><select id="sin_pid"><option value="">Pilih produk...</option>' + prods.map((p) => '<option value="' + esc(p.id) + '"' + (p.id === x.pid ? ' selected' : '') + '>' + esc(p.name) + ' (stok ' + p.stock + ')</option>').join('') + '</select>' +
      '<div class="grid2"><div><label>Jumlah</label><input id="sin_qty" type="number" inputmode="numeric" value="' + esc(x.qty) + '"></div><div><label>Harga beli /unit</label><input id="sin_cost" type="number" inputmode="numeric" value="' + esc(x.cost) + '" placeholder="auto"></div></div>' +
      '<button class="soft full" style="margin-top:10px" data-act="sinadd">+ Masukkan ke daftar</button></div>' +
      (x.lines.length ? '<div style="margin-top:10px">' + x.lines.map((l, i) => '<div class="li row between"><div class="grow"><b>' + esc(l.productName) + '</b><div class="small muted">' + l.quantity + ' × ' + rp(l.unitCost) + '</div></div><b>' + rp(l.quantity * l.unitCost) + '</b> <button class="sm o bad" data-act="sinrm" data-v="' + i + '">✕</button></div>').join('') +
        '<div class="row between" style="margin-top:8px"><b>Total belanja</b><b class="big" style="font-size:20px">' + rp(total) + '</b></div></div>' : '<p class="small muted">Belum ada barang di daftar.</p>') +
      '<label>Catat di buku kas sebagai pengeluaran?</label><div class="chips" id="sin_pay">' + [['TUNAI', 'Ya · Tunai'], ['QRIS', 'Ya · QRIS'], ['', 'Tidak']].map((m) => '<button class="chip ' + (x.pay === m[0] ? 'on' : '') + '" data-act="sinpay" data-v="' + m[0] + '">' + m[1] + '</button>').join('') + '</div>' +
      '<p class="small muted">Belanja stok memotong uang kas tapi tidak mengurangi profit (modal sudah dihitung lewat HPP saat terjual).</p>' +
      '<label class="row" style="color:var(--text);font-size:14px"><input id="sin_upd" type="checkbox" ' + (x.upd ? 'checked' : '') + '> Perbarui harga beli produk ke harga ini</label>' +
      '<label>Catatan</label><input id="sin_note" value="' + esc(x.note) + '">' +
      '<button class="p full" style="margin-top:14px" data-act="sinsave"' + (x.lines.length ? '' : ' disabled') + '>Simpan barang masuk</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>');
  }
  function readStockIn() {
    const x = ui.sin; if (!x) return;
    x.store = val('sin_store'); x.note = val('sin_note'); x.date = val('sin_date') || x.date; x.pid = val('sin_pid'); x.qty = val('sin_qty'); x.cost = val('sin_cost');
    const u = $('#sin_upd'); if (u) x.upd = u.checked;
  }
  function stockDetailModal(id) {
    const e = S.data.stockEntries.find((z) => z.id === id); if (!e) return;
    const isIn = e.kind === 'IN';
    openModal('<h2>' + (isIn ? 'Barang masuk' : 'Koreksi stok (SO)') + '</h2><div class="small muted">' + esc(C.displayDateTime(e.timestampMillis)) + (e.store ? ' · ' + esc(e.store) : '') + '</div>' +
      e.lines.map((l) => '<div class="li row between"><div class="grow"><b>' + esc(l.productName) + '</b><div class="small muted">Stok ' + l.before + ' → ' + l.after + (isIn ? ' · ' + l.quantity + ' × ' + rp(l.unitCost) : '') + '</div></div>' + (isIn ? '<b>' + rp(l.quantity * l.unitCost) + '</b>' : '') + '</div>').join('') +
      (isIn ? '<div class="row between" style="margin-top:8px"><b>Total</b><b>' + rp(e.total) + '</b></div>' : '') +
      (e.payMethod ? '<p class="small muted">Tercatat sebagai pengeluaran kas ' + esc(e.payMethod) + '.</p>' : '') + (e.note ? '<p class="small">' + esc(e.note) + '</p>' : '') +
      '<button class="full o bad" style="margin-top:12px" data-act="stockdel" data-id="' + esc(id) + '">Hapus riwayat' + (isIn ? ' & kembalikan stok' : '') + '</button><button class="full o" style="margin-top:8px" data-act="close">Tutup</button>');
  }
  function productModal(id) {
    const p = id ? S.product(id) : null;
    const ing = S.data.products.filter((x) => !p || x.id !== p.id);
    const f = p || { name: '', category: 'Makanan', buyPrice: 0, sellPrice: 0, stock: 0, addonName: '', addonPrice: 0, addonIngredientProductId: '', addonCostPrice: 0 };
    openModal('<h2>' + (p ? 'Edit produk' : 'Produk baru') + '</h2><label>Nama</label><input id="f_name" value="' + esc(f.name) + '">' +
      '<label>Kategori</label><input id="f_cat" value="' + esc(f.category) + '" list="catlist"><datalist id="catlist"><option>Makanan<option>Minuman<option>Snack &amp; Lainnya<option>Bahan Add-on</datalist>' +
      '<div class="grid2"><div><label>Harga beli</label><input id="f_buy" type="number" inputmode="numeric" value="' + f.buyPrice + '"></div><div><label>Harga jual</label><input id="f_sell" type="number" inputmode="numeric" value="' + f.sellPrice + '"></div></div>' +
      '<label>' + (p ? 'Stok fisik (ubah = tercatat sebagai SO)' : 'Stok awal') + '</label><input id="f_stock" type="number" inputmode="numeric" value="' + f.stock + '">' +
      '<label>Tambahan opsional (mis. Telur / Es), kosongkan kalau tidak ada</label><input id="f_an" value="' + esc(f.addonName) + '">' +
      '<div class="grid2"><div><label>Harga tambahan</label><input id="f_ap" type="number" inputmode="numeric" value="' + f.addonPrice + '"></div><div><label>Modal tambahan</label><input id="f_ac" type="number" inputmode="numeric" value="' + f.addonCostPrice + '"></div></div>' +
      '<label>Bahan yang dikurangi stoknya</label><select id="f_ai"><option value="">(tidak ada)</option>' + ing.map((x) => '<option value="' + esc(x.id) + '"' + (x.id === f.addonIngredientProductId ? ' selected' : '') + '>' + esc(x.name) + '</option>').join('') + '</select>' +
      '<button class="p full" style="margin-top:14px" data-act="saveprod" data-id="' + esc(id || '') + '">Simpan</button>' + (p ? '<button class="full o bad" style="margin-top:8px" data-act="delprod" data-id="' + esc(id) + '">Hapus produk</button>' : '') + '<button class="full o" style="margin-top:8px" data-act="close">Batal</button>');
  }

  // ---------- Buku Kas ----------
  function txRow(t) {
    const ex = t.type === 'EXCHANGE', exp = t.type === 'EXPENSE';
    return '<div class="tx" data-act="tx" data-id="' + esc(t.id) + '"><div class="row between" style="align-items:flex-start"><div class="grow"><div class="t">' + esc(t.title) + '</div>' +
      '<div class="small muted">' + esc(C.displayDateTime(t.timestampMillis)) + '</div></div><div class="amt ' + (exp ? 'bad' : ex ? '' : 'ok') + '" style="' + (ex ? 'color:var(--primary-d)' : '') + '">' + (exp ? '-' : ex ? '⇄' : '+') + rp(t.amount) + '</div></div>' +
      (t.note ? '<div class="small muted" style="margin-top:4px">' + esc(t.note) + '</div>' : '') +
      '<div class="tags"><span class="pill">' + esc(t.paymentMethod) + '</span><span class="pill b">' + esc(t.category) + '</span>' + (t.costAmount > 0 ? '<span class="pill g">HPP ' + rp(t.costAmount) + '</span>' : '') + (t.isCorrected ? '<span class="pill o">koreksi</span>' : '') + '</div></div>';
  }
  function dateBar(allowAll) {
    const d = ui.kasDate;
    return '<div class="row" style="margin-bottom:12px"><button class="rbtn" style="width:42px;height:42px" data-act="dshift" data-v="-1" aria-label="Sebelumnya">‹</button>' +
      '<input id="kas_date" type="date" value="' + esc(d || C.dateLabel(Date.now())) + '" style="text-align:center;' + (!d && allowAll ? 'color:var(--muted)' : '') + '">' +
      '<button class="rbtn" style="width:42px;height:42px" data-act="dshift" data-v="1" aria-label="Berikutnya">›</button></div>' +
      '<div class="chips" style="margin:-4px 0 12px"><button class="chip ' + (d === C.dateLabel(Date.now()) ? 'on' : '') + '" data-act="dtoday">Hari ini</button>' +
      (allowAll ? '<button class="chip ' + (!d ? 'on' : '') + '" data-act="dall">Semua tanggal</button>' : '') + '</div>';
  }
  function kasHeader() {
    const day = ui.kasDate ? C.dayBucket(S.data.transactions, ui.kasDate) : null;
    const s = S.summary();
    const t = day ? { cashIn: day.cashIn, qrisIn: day.qrisIn, expense: day.expense, profit: day.profit, cogs: day.cogs } : s;
    return '<div class="grid3" style="margin-bottom:12px"><div class="sc"><small><span class="dot g"></span> Tunai</small><b>' + rp(t.cashIn) + '</b></div><div class="sc"><small><span class="dot b"></span> QRIS</small><b>' + rp(t.qrisIn) + '</b></div><div class="sc"><small><span class="dot r"></span> Keluar</small><b>' + rp(t.expense) + '</b></div></div>' +
      '<div class="card"><div class="row between"><div><div class="small muted">Est. Profit Bersih (setelah HPP)</div><b class="ok" style="font-size:22px;font-weight:600">' + rp(t.profit) + '</b></div><div style="text-align:right"><div class="small muted">HPP Modal Kantin</div><b>' + rp(t.cogs) + '</b></div></div>' +
      (day ? '<div class="grid2" style="margin-top:10px"><div class="stat"><small>Rental</small><b>' + rp(day.rental) + '</b></div><div class="stat"><small>Kantin</small><b>' + rp(day.canteen) + '</b></div></div>' + (day.exchangeCount ? '<div class="small muted" style="margin-top:6px">Tukar cash: ' + day.exchangeCount + 'x · ' + rp(day.exchangeTotal) + '</div>' : '') :
        '<div class="grid2" style="margin-top:10px"><div class="stat"><small>💵 Tunai di laci</small><b>' + rp(s.cashDrawer) + '</b></div><div class="stat"><small>📱 Saldo QRIS</small><b>' + rp(s.qrisBalance) + '</b></div></div>' +
        (s.exchangeCount ? '<div class="small muted" style="margin-top:6px">Tukar cash: ' + s.exchangeCount + 'x · ' + rp(s.exchangeTotal) + '</div>' : '')) + '</div>';
  }
  function viewKas() {
    const unpaid = S.data.kasbonEntries.filter((k) => !k.isSettled).length;
    const tabs = [['kas', 'Kas'], ['kasbon', 'Kasbon' + (unpaid ? ' (' + unpaid + ')' : '')], ['stat', 'Statistik'], ['arsip', 'Arsip'], ['rincian', 'Rincian']];
    let body = '';
    if (ui.kasTab === 'kas') {
      const F = { Semua: () => true, Pemasukan: (t) => t.type === 'INCOME', Pengeluaran: (t) => t.type === 'EXPENSE', Tunai: (t) => t.paymentMethod === 'TUNAI' && t.type !== 'EXCHANGE', QRIS: (t) => t.paymentMethod === 'QRIS' && t.type !== 'EXCHANGE', 'Tukar Cash': (t) => t.type === 'EXCHANGE' };
      const day = ui.kasDate ? C.dayBucket(S.data.transactions, ui.kasDate) : null;
      const pool = day ? day.transactions : S.data.transactions;
      const tx = pool.filter(F[ui.kasFilter] || F.Semua).sort((a, b) => b.timestampMillis - a.timestampMillis).slice(0, 150);
      body = '<div class="hs">' + Object.keys(F).map((k) => '<button class="chip ' + (ui.kasFilter === k ? 'on' : '') + '" data-act="kfilter" data-v="' + k + '">' + k + '</button>').join('') + '</div>' +
        (tx.map(txRow).join('') || '<p class="muted">' + (day ? 'Tidak ada transaksi di tanggal ini.' : 'Belum ada transaksi.') + '</p>');
    } else if (ui.kasTab === 'kasbon') body = viewKasbon();
    else if (ui.kasTab === 'stat') body = viewStat();
    else if (ui.kasTab === 'arsip') body = viewArsip();
    else body = viewRincian();
    return '<div class="seg">' + tabs.map((t) => '<button class="' + (ui.kasTab === t[0] ? 'on' : '') + '" data-act="kastab" data-v="' + t[0] + '">' + (ui.kasTab === t[0] ? '✓ ' : '') + t[1] + '</button>').join('') + '</div>' +
      (ui.kasTab === 'kas' ? dateBar(true) + kasHeader() : ui.kasTab === 'rincian' ? dateBar(false) : '') + body + '<button class="fab" data-act="kasmenu" aria-label="Catat">+</button>';
  }
  function viewKasbon() {
    const open = S.data.kasbonEntries.filter((k) => !k.isSettled).sort((a, b) => b.createdAtMillis - a.createdAtMillis);
    const done = S.data.kasbonEntries.filter((k) => k.isSettled).sort((a, b) => b.settledAtMillis - a.settledAtMillis).slice(0, 30);
    const flat = (k) => '<div class="li"><div class="row between"><div class="grow"><b>' + esc(k.customerName) + '</b><div class="small muted">' + esc(k.title) + ' · ' + esc(C.displayDateTime(k.createdAtMillis)) + '</div>' +
      (k.note ? '<div class="small muted">' + esc(k.note) + '</div>' : '') + '</div><b>' + rp(k.amount) + '</b></div>' +
      '<div class="small ok">Lunas ' + esc(k.settledMethod) + ' · ' + esc(C.displayDateTime(k.settledAtMillis)) + '</div></div>';
    // satukan peminjam dengan nama sama (tidak peduli huruf besar/kecil dan spasi)
    const groups = new Map();
    open.forEach((k) => {
      const key = String(k.customerName || '').trim().toLowerCase().replace(/\s+/g, ' ');
      if (!groups.has(key)) groups.set(key, { key, name: String(k.customerName || '').trim() || 'Tanpa nama', items: [] });
      groups.get(key).items.push(k);
    });
    const list = Array.from(groups.values()).map((g) => Object.assign(g, { total: g.items.reduce((a, k) => a + k.amount, 0), last: g.items[0].createdAtMillis }))
      .sort((a, b) => b.last - a.last);
    const dayKey = (ms) => C.dateLabel(ms);
    const groupCard = (g) => {
      const isOpen = !!ui.kbOpen[g.key];
      const ids = g.items.map((k) => k.id).join(',');
      let body = '';
      if (isOpen) {
        const days = new Map();
        g.items.forEach((k) => { const d = dayKey(k.createdAtMillis); if (!days.has(d)) days.set(d, []); days.get(d).push(k); });
        body = '<div class="kbbody">' + Array.from(days.entries()).map(([d, ks]) => {
          const sub = ks.reduce((a, k) => a + k.amount, 0);
          return '<div class="kbday"><div class="row between small"><b>' + esc(C.displayDateTime(ks[0].createdAtMillis).split(' · ')[0]) + '</b><b>' + rp(sub) + '</b></div>' +
            ks.map((k) => '<div class="kbline"><div class="row between"><div class="grow small">' + esc(C.timeOnly ? C.timeOnly(k.createdAtMillis) : '') + ' · ' + esc(k.note || k.title) + '</div><span class="small"><b>' + rp(k.amount) + '</b></span></div>' +
              '<div class="row" style="gap:6px;margin-top:4px"><button class="sm" data-act="settle" data-id="' + esc(k.id) + '" data-v="TUNAI">Lunas Tunai</button><button class="sm" data-act="settle" data-id="' + esc(k.id) + '" data-v="QRIS">Lunas QRIS</button><button class="sm o bad" data-act="delkasbon" data-id="' + esc(k.id) + '">Hapus</button></div></div>').join('') + '</div>';
        }).join('') +
          '<div class="row between kbtotal"><b>Total ' + esc(g.name) + '</b><b class="warn">' + rp(g.total) + '</b></div>' +
          '<div class="row" style="margin-top:8px"><button class="sm p" data-act="settlegrp" data-ids="' + esc(ids) + '" data-v="TUNAI">Lunas semua Tunai</button><button class="sm" data-act="settlegrp" data-ids="' + esc(ids) + '" data-v="QRIS">Lunas semua QRIS</button></div></div>';
      }
      return '<div class="li kbgrp"><div class="row between" data-act="kbtoggle" data-k="' + esc(g.key) + '" style="cursor:pointer"><div class="grow"><b>' + esc(g.name) + '</b><div class="small muted">' + g.items.length + ' kasbon · terakhir ' + esc(C.displayDateTime(g.last)) + '</div></div>' +
        '<div style="text-align:right"><b>' + rp(g.total) + '</b><div class="small muted">' + (isOpen ? '▲ tutup' : '▼ rincian') + '</div></div></div>' + body + '</div>';
    };
    const total = open.reduce((a, k) => a + k.amount, 0);
    return '<div class="card"><div class="row between"><b>Belum lunas (' + list.length + ' orang · ' + open.length + ' kasbon)</b><b class="warn">' + rp(total) + '</b></div>' + (list.map(groupCard).join('') || '<p class="muted">Tidak ada kasbon. 🎉</p>') + '</div>' +
      (done.length ? '<div class="card"><b>Sudah lunas</b>' + done.map(flat).join('') + '</div>' : '');
  }
  function viewStat() {
    const ins = C.computeInsights(S.data.monitors, S.data.products, S.data.transactions);
    const maxR = Math.max.apply(null, ins.peakHours.map((h) => h.revenue).concat([1]));
    return '<div class="card"><h3>TV paling cuan</h3>' + ins.topMonitors.map((m) => '<div class="li row between"><span>' + esc(m.name) + '</span><span class="small muted">' + m.totalSessions + ' sesi · <b>' + rp(m.totalRevenue) + '</b></span></div>').join('') + '</div>' +
      '<div class="card"><h3>Menu terlaris</h3>' + (ins.topProducts.map((p) => '<div class="li row between"><span>' + esc(p.name) + '</span><b>' + p.totalSoldQty + 'x</b></div>').join('') || '<p class="muted">Belum ada penjualan.</p>') + '</div>' +
      '<div class="card"><h3>Jam ramai</h3>' + ins.peakHours.map((h) => '<div style="margin-bottom:8px"><div class="row between small"><span>' + esc(h.hourLabel) + '</span><span>' + h.txCount + ' trx · ' + rp(h.revenue) + '</span></div><div class="bar"><i style="width:' + Math.round(h.revenue / maxR * 100) + '%"></i></div></div>').join('') + '</div>';
  }
  function viewArsip() {
    const a = S.data.archiveEntries.slice().sort((x, y) => String(y.dateLabel).localeCompare(String(x.dateLabel))).slice(0, 200);
    return '<div class="card"><div class="row between"><b>Arsip kas lama (' + S.data.archiveEntries.length + ')</b></div>' +
      (a.map((e) => '<div class="li"><div class="row between"><div class="grow"><b>' + esc(e.description || e.category) + '</b><div class="small muted">' + esc(e.dateLabel) + ' · ' + esc(e.category) + '</div></div>' +
        '<div class="small" style="text-align:right">' + (e.cashIn ? '<div class="ok">T ' + rp(e.cashIn) + '</div>' : '') + (e.qrisIn ? '<div class="ok">Q ' + rp(e.qrisIn) + '</div>' : '') + (e.expenseOut ? '<div class="bad">-' + rp(e.expenseOut) + '</div>' : '') + '</div></div></div>').join('') || '<p class="muted">Belum ada arsip. Impor lewat Menu › Backup.</p>') + '</div>';
  }
  function viewRincian() {
    const anchor = ui.kasDate ? dateInputToMillis(ui.kasDate) : Date.now();
    const buckets = C.buildPeriods(S.data.transactions, ui.period, anchor);
    const max = Math.max.apply(null, buckets.map((b) => b.omzet).concat([1]));
    const sel = buckets.find((b) => b.startMillis === ui.selBucket) || buckets[0];
    const brow = (b) => '<div class="li" data-act="bucket" data-v="' + b.startMillis + '"><div class="row between"><b>' + esc(b.label) + (b === buckets[0] ? ' <span class="pill in">' + (ui.kasDate && ui.kasDate !== C.dateLabel(Date.now()) ? 'dipilih' : 'sekarang') + '</span>' : '') + '</b><b>' + rp(b.omzet) + '</b></div>' +
      '<div class="bar" style="margin:4px 0"><i style="width:' + Math.round(b.omzet / max * 100) + '%"></i></div><div class="small muted">Keluar ' + rp(b.expense) + ' · Profit ' + rp(b.profit) + ' · ' + b.incomeCount + ' trx</div></div>';
    return '<div class="chips" style="margin-bottom:10px">' + Object.keys(C.PERIODS).map((k) => '<button class="chip ' + (ui.period === k ? 'on' : '') + '" data-act="period" data-v="' + k + '">' + C.PERIODS[k].label + '</button>').join('') + '</div>' +
      '<div class="card"><h3>' + esc(sel.label) + '</h3><div class="grid2"><div class="stat"><small>Omzet</small><b>' + rp(sel.omzet) + '</b></div><div class="stat"><small>Profit est.</small><b>' + rp(sel.profit) + '</b></div>' +
      '<div class="stat"><small>Tunai</small><b>' + rp(sel.cashIn) + '</b></div><div class="stat"><small>QRIS</small><b>' + rp(sel.qrisIn) + '</b></div>' +
      '<div class="stat"><small>Rental</small><b>' + rp(sel.rental) + '</b></div><div class="stat"><small>Kantin</small><b>' + rp(sel.canteen) + '</b></div>' +
      '<div class="stat"><small>Pengeluaran</small><b>' + rp(sel.expense) + '</b></div><div class="stat"><small>HPP</small><b>' + rp(sel.cogs) + '</b></div></div>' +
      (sel.exchangeCount ? '<div class="small muted" style="margin-top:6px">Tukar cash ' + sel.exchangeCount + 'x · ' + rp(sel.exchangeTotal) + ' (tidak masuk omzet)</div>' : '') +
      '<div style="margin-top:8px">' + (sel.transactions.map(txRow).join('') || '<p class="muted">Tidak ada transaksi.</p>') + '</div></div>' +
      '<div class="card"><h3>Semua periode</h3>' + buckets.map(brow).join('') + '</div>';
  }
  function manualModal(type) {
    const ex = type === 'EXCHANGE';
    const s = S.summary();
    openModal('<h2>' + (type === 'INCOME' ? 'Catat pemasukan' : type === 'EXPENSE' ? 'Catat pengeluaran' : 'Tukar cash') + '</h2>' +
      (ex ? '<p class="small muted">Pelanggan transfer QRIS, kamu kasih uang tunai. Tanpa biaya. Tunai di laci sekarang ' + rp(s.cashDrawer) + '.</p>' : '') +
      '<label>' + (ex ? 'Nominal tukar' : 'Nominal') + '</label><input id="m_amt" type="number" inputmode="numeric" placeholder="0">' +
      '<label>Keterangan</label><input id="m_title" placeholder="' + (ex ? 'Tukar Cash' : type === 'EXPENSE' ? 'Pengeluaran' : 'Pemasukan') + '">' +
      (ex ? '' : '<label>Metode</label><div class="chips" id="m_pm"><button class="chip on" data-act="mpm" data-v="TUNAI">TUNAI</button><button class="chip" data-act="mpm" data-v="QRIS">QRIS</button></div>' +
        '<label>Kategori</label><select id="m_cat">' + CATS.map((c) => '<option>' + esc(c) + '</option>').join('') + '</select>') +
      '<label>Catatan</label><input id="m_note"><label>Tanggal</label><input id="m_date" type="date" max="' + C.dateLabel(Date.now()) + '" value="' + C.dateLabel(Date.now()) + '"><button class="p full" style="margin-top:14px" data-act="savemanual" data-v="' + type + '">Simpan</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>');
  }
  function txModal(id) {
    const t = S.data.transactions.find((x) => x.id === id); if (!t) return;
    const ex = t.type === 'EXCHANGE';
    openModal('<h2>Koreksi transaksi</h2><div class="small muted">' + esc(C.displayDateTime(t.timestampMillis)) + '</div>' +
      '<label>Keterangan</label><input id="c_title" value="' + esc(t.title) + '"><label>Nominal</label><input id="c_amt" type="number" inputmode="numeric" value="' + t.amount + '">' +
      (ex ? '' : '<label>Jenis</label><select id="c_type"><option value="INCOME"' + (t.type === 'INCOME' ? ' selected' : '') + '>Pemasukan</option><option value="EXPENSE"' + (t.type === 'EXPENSE' ? ' selected' : '') + '>Pengeluaran</option></select>' +
        '<label>Metode</label><select id="c_pm"><option' + (t.paymentMethod === 'TUNAI' ? ' selected' : '') + '>TUNAI</option><option' + (t.paymentMethod === 'QRIS' ? ' selected' : '') + '>QRIS</option></select>' +
        '<label>Kategori</label><input id="c_cat" value="' + esc(t.category) + '">') +
      '<label>Catatan</label><input id="c_note" value="' + esc(t.note) + '"><label>Alasan koreksi</label><input id="c_reason" value="' + esc(t.correctionReason) + '"><label>Tanggal</label><input id="c_date" type="date" value="' + C.dateLabel(t.timestampMillis) + '">' +
      '<button class="p full" style="margin-top:14px" data-act="savetx" data-id="' + esc(id) + '">Simpan koreksi</button><button class="full o bad" style="margin-top:8px" data-act="deltx" data-id="' + esc(id) + '">Hapus transaksi</button><button class="full o" style="margin-top:8px" data-act="close">Tutup</button>');
  }

  function healthCard() {
    const payload = JSON.stringify(C.encodePayload(S.data, S.settings, S.meta.revision));
    const kb = Math.round(payload.length / 1024);
    const plan = C.planArchive(S.data.transactions, Date.now(), 60);
    const n = plan.reduce((a, g) => a + g.txs.length, 0);
    const arch = (S.data.monthSummaries || []).map((m) => m.month).join(', ');
    return '<div class="card"><h3>Kesehatan data</h3><div class="small muted">Ukuran data: ' + kb + ' KB · ' + S.data.transactions.length + ' transaksi aktif · Rev ' + S.meta.revision +
      (arch ? '<br>Sudah diarsipkan: ' + esc(arch) : '') + '</div>' +
      (n ? '<p class="small">Ada ' + n + ' transaksi dari ' + plan.length + ' bulan lama yang bisa diarsipkan ke tab Sheets (saldo & laba tidak berubah).</p><button class="full" data-act="archive">Arsipkan bulan lama</button>' : '<p class="small muted">Belum ada bulan lama yang perlu diarsipkan.</p>') + '</div>';
  }

  // ---------- Menu ----------
  function viewMenu() {
    const st = S.settings, m = S.meta;
    const last = m.lastSyncMillis ? C.displayDateTime(m.lastSyncMillis) : 'belum pernah';
    return '<div class="card"><h3>Sinkronisasi Google Sheets</h3>' +
      '<div class="small ' + (S.sync.state === 'error' ? 'bad' : 'muted') + '">' + esc(S.sync.message || m.lastSyncStatus) + ' · terakhir ' + esc(last) + ' · Rev ' + m.revision + (m.dirty ? ' · ada perubahan belum terkirim' : '') + '</div>' +
      '<label>URL Apps Script</label><input id="s_url" value="' + esc(st.syncUrl) + '" placeholder="https://script.google.com/macros/s/.../exec">' +
      '<label>Token (ALIFIA_TOKEN)</label><input id="s_tok" type="password" autocomplete="off" value="' + esc(st.syncToken) + '">' +
      '<div class="grid2" style="margin-top:10px"><button class="p" data-act="savesync">Simpan & sinkron</button><button data-act="syncnow">Sinkron sekarang</button></div>' +
      '<p class="small muted">Sinkron selalu otomatis. Kalau gagal, semua transaksi dikunci sampai beres.</p></div>' + healthCard() +
      '<div class="card"><h3>Tarif rental</h3><div class="grid2"><div><label>1 jam</label><input id="r_1" type="number" inputmode="numeric" value="' + st.ratePs3 + '"></div><div><label>2 jam</label><input id="r_2" type="number" inputmode="numeric" value="' + st.ratePs3TwoHours + '"></div></div>' +
      '<button class="full" style="margin-top:10px" data-act="saverates">Simpan tarif</button></div>' +
      '<div class="card"><h3>Backup</h3><div class="grid2"><button data-act="export">Unduh JSON</button><button data-act="copyjson">Salin JSON</button></div>' +
      '<label>Pulihkan dari file JSON</label><input id="restore_file" type="file" accept=".json,application/json"><label>Impor arsip kas (JSON)</label><input id="arch_file" type="file" accept=".json,application/json">' +
      '<button class="full" style="margin-top:10px" data-act="starter">Tambahkan data awal yang belum ada</button></div>' +
      '<div class="card"><h3>Pasang di HP</h3><p class="small muted"><b>iPhone (Safari):</b> tombol Bagikan › Tambah ke Layar Utama.<br><b>Android (Chrome):</b> menu ⋮ › Instal aplikasi / Tambahkan ke layar utama.<br>Alarm timer hanya bunyi saat aplikasi sedang terbuka.</p>' +
      '<button class="sm" data-act="notif">Aktifkan notifikasi</button></div>' +
      '<div class="card"><h3>Zona bahaya</h3><button class="d full" data-act="reset">Hapus data di HP ini</button><p class="small muted">Data di Google Sheets tidak ikut terhapus.</p></div>' +
      '<p class="small muted" style="text-align:center">Alifia Station Web 1.1 · build 13 Des 2026</p>';
  }

  // ---------- Kunci transaksi (layar peringatan besar) ----------
  function renderLock() {
    const el = $('#lock'); const L = S.lock();
    if (!L) { if (!el.hidden) { el.hidden = true; el.innerHTML = ''; el.dataset.sig = ''; } return; }
    const sig = L.kind + '|' + L.title + '|' + L.msg + '|' + S.sync.state;
    if (!el.hidden && el.dataset.sig === sig) return;
    const keep = { u: ($('#lk_url') || {}).value, t: ($('#lk_tok') || {}).value };
    el.dataset.sig = sig; el.hidden = false; el.className = L.kind === 'wait' ? 'wait' : '';
    const form = L.form ? '<label>URL Apps Script</label><input id="lk_url" value="' + esc(keep.u != null ? keep.u : S.settings.syncUrl) + '">' +
      '<label>Token</label><input id="lk_tok" type="password" autocomplete="off" value="' + esc(keep.t != null ? keep.t : S.settings.syncToken) + '">' +
      '<button data-act="lksave">Simpan & coba lagi</button>' : '';
    el.innerHTML = '<div class="box"><div class="big">' + (L.kind === 'wait' ? '⏳' : '⛔') + '</div><h1>' + esc(L.title) + '</h1><p>' + esc(L.msg) + '</p>' +
      (L.kind === 'wait' ? '' : '<p><b>Semua transaksi dikunci sampai masalah ini beres.</b></p>') +
      (L.retry ? '<button data-act="lkretry">Coba sinkron lagi</button>' : '') + form +
      (L.reload ? '<button data-act="lkreload">Muat ulang aplikasi</button>' : '') +
      (L.kind === 'wait' ? '' : '<button class="o" data-act="export">Unduh backup JSON</button>') +
      '<div class="stamp">Terakhir tersinkron: ' + esc(S.meta.lastSyncMillis ? C.displayDateTime(S.meta.lastSyncMillis) : 'belum pernah') + (S.meta.dirty ? ' · ada transaksi belum terkirim' : '') + '</div></div>';
  }

  // ---------- Handlers ----------
  const act = {
    tab: (d) => { ui.tab = d.v; render(); $('#view').scrollTop = 0; },
    syncnow: () => { if (!Y.configured()) { ui.tab = 'menu'; render(); toastShow('Isi URL Apps Script dan token dulu.'); } else Y.run({ manual: true }); },
    close: () => closeModal(),
    pm: (d, el) => {
      el.parentNode.querySelectorAll('.chip').forEach((c) => c.classList.toggle('on', c === el));
      $('#pm_split').hidden = d.v !== 'SPLIT'; $('#pm_kas').hidden = d.v !== 'KASBON';
    },
    mpm: (d, el) => el.parentNode.querySelectorAll('.chip').forEach((c) => c.classList.toggle('on', c === el)),
    start: (d) => startModal(+d.id),
    dostart: (d) => {
      const preset = document.querySelector('#presets .chip.on');
      const open = !preset || preset.dataset.v === 'open';
      S.startMonitor(+d.id, { customerName: val('st_name'), isPrepaid: !open, durationMinutes: open ? 0 : +preset.dataset.v }); closeModal();
    },
    preset: (d, el) => {
      el.parentNode.querySelectorAll('.chip').forEach((c) => c.classList.toggle('on', c === el));
      const mon = S.monitor(+document.getElementById('st_hid').value);
      const rate = mon.hourlyRate > 0 ? mon.hourlyRate : S.settings.ratePs3;
      $('#st_price').textContent = d.v === 'open' ? 'Dihitung saat checkout' : rp(C.calculateFee(+d.v, rate, S.settings.ratePs3TwoHours));
    },
    extend: (d) => S.extendMonitor(+d.id, +d.v),
    order: (d) => orderModal(+d.id),
    ordadd: (d) => { const p = S.product(d.pid); if (!p) return; S.addOrderToMonitor(+d.id, { productId: p.id, productName: p.name, unitPrice: p.sellPrice, quantity: 1, withAddon: d.w === '1', addonName: p.addonName, addonPrice: p.addonPrice, unitBuyPrice: p.buyPrice, addonIngredientProductId: p.addonIngredientProductId, addonCostPrice: p.addonCostPrice }); orderModal(+d.id); },
    ordrm: (d) => { S.removeOrderFromMonitor(+d.id, d.pid, d.w === '1'); orderModal(+d.id); },
    move: (d) => {
      const free = S.data.monitors.filter((m) => !m.isActive);
      openModal('<h2>Pindah sesi</h2>' + (free.length ? '<div class="chips">' + free.map((m) => '<button class="chip" data-act="domove" data-id="' + d.id + '" data-to="' + m.monitorId + '">' + esc(m.name) + '</button>').join('') + '</div>' : '<p class="muted">Tidak ada TV kosong.</p>') + '<button class="full o" style="margin-top:12px" data-act="close">Tutup</button>');
    },
    domove: (d) => { S.moveSession(+d.id, +d.to); closeModal(); },
    cancel: (d) => openModal('<h2>Batalkan sesi?</h2><p>Sesi berjalan akan dihapus tanpa mencatat pembayaran.</p><button class="d full" data-act="docancel" data-id="' + d.id + '">Ya, batalkan</button><button class="full o" style="margin-top:8px" data-act="close">Kembali</button>'),
    docancel: (d) => { S.cancelMonitor(+d.id); closeModal(); },
    checkout: (d) => checkoutModal(+d.id),
    docheckout: (d) => { const p = readPay(); if (p.method === 'SPLIT' && !(p.splitCash > 0)) { toastShow('Isi bagian tunai untuk split.'); return; } S.checkoutMonitor(+d.id, Object.assign({ rentalFee: +d.fee }, p)); closeModal(); },
    kcat: (d) => { ui.kasirCat = d.v; render(); },
    addcart: (d) => addProductFlow(d.id, d.w === '1'),
    stoktab: (d) => { ui.stokTab = d.v; render(); },
    sinfilter: (d) => { ui.sinFilter = d.v; render(); },
    sinopen: () => stockInModal(true),
    sinpay: (d) => { readStockIn(); ui.sin.pay = d.v; stockInModal(); },
    sinrm: (d) => { readStockIn(); ui.sin.lines.splice(+d.v, 1); stockInModal(); },
    sinadd: () => {
      readStockIn(); const x = ui.sin; const p = S.product(x.pid); const q = Math.trunc(+x.qty || 0);
      if (!p || q <= 0) { toastShow('Pilih produk dan isi jumlah.'); return; }
      x.lines.push({ productId: p.id, productName: p.name, quantity: q, unitCost: x.cost !== '' ? Math.max(0, +x.cost || 0) : p.buyPrice });
      x.pid = ''; x.qty = ''; x.cost = ''; stockInModal();
    },
    sinsave: () => {
      readStockIn(); const x = ui.sin;
      if (S.addStockIn({ store: x.store, note: x.note, whenMillis: dateInputToMillis(x.date), lines: x.lines, updateBuyPrice: x.upd, payMethod: x.pay })) { ui.sin = null; closeModal(); }
    },
    stockdetail: (d) => stockDetailModal(d.id),
    stockdel: (d) => openModal('<h2>Hapus riwayat ini?</h2><p>Stok dikembalikan dan catatan kas terkait ikut dihapus.</p><button class="d full" data-act="dostockdel" data-id="' + esc(d.id) + '">Hapus</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>'),
    dostockdel: (d) => { S.deleteStockEntry(d.id); closeModal(); },
    dshift: (d) => { const base = ui.kasDate ? dateInputToMillis(ui.kasDate) : Date.now(); const n = new Date(base); n.setDate(n.getDate() + (+d.v)); ui.kasDate = C.dateLabel(n.getTime()); render(); },
    dtoday: () => { ui.kasDate = C.dateLabel(Date.now()); ui.selBucket = null; render(); },
    dall: () => { ui.kasDate = ''; render(); },
    qstart: (d) => S.startMonitor(+d.id, { customerName: '', isPrepaid: d.v !== 'open', durationMinutes: d.v === 'open' ? 0 : +d.v }),
    sfilter: (d) => { ui.stokFilter = d.v; render(); },
    kfilter: (d) => { ui.kasFilter = d.v; render(); },
    kasmenu: () => openModal('<h2>Catat kas</h2><div class="grid2" style="margin-top:10px"><button class="p" data-act="manual" data-v="INCOME">+ Pemasukan</button><button data-act="manual" data-v="EXPENSE">− Pengeluaran</button><button data-act="manual" data-v="EXCHANGE">⇄ Tukar Cash</button><button data-act="recap">Rekap WA</button></div><button class="full o" style="margin-top:10px" data-act="close">Tutup</button>'),
    cart: () => cartModal(),
    cq: (d) => { S.changeCartQty(d.id, d.w === '1', +d.v); cartModal(); },
    clearcart: () => { S.clearCart(); closeModal(); },
    docart: () => { const p = readPay(); if (p.method === 'SPLIT' && !(p.splitCash > 0)) { toastShow('Isi bagian tunai untuk split.'); return; } S.checkoutCart(p); closeModal(); },
    tomon: (d) => { S.sendCartToMonitor(+d.id); closeModal(); },
    stk: (d) => S.adjustStock(d.id, +d.v),
    so: (d) => { const p = S.product(d.id); openModal('<h2>SO stok · ' + esc(p.name) + '</h2><p class="muted">Stok sistem ' + p.stock + '. Isi hasil hitung fisik.</p><input id="so_n" type="number" inputmode="numeric" value="' + p.stock + '"><button class="p full" style="margin-top:12px" data-act="doso" data-id="' + esc(p.id) + '">Simpan</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>'); },
    doso: (d) => { S.setStock(d.id, num('so_n')); closeModal(); },
    editprod: (d) => productModal(d.id),
    saveprod: (d) => {
      if (!val('f_name')) { toastShow('Nama produk wajib diisi.'); return; }
      S.saveProduct({ id: d.id || null, name: val('f_name'), category: val('f_cat'), buyPrice: num('f_buy'), sellPrice: num('f_sell'), stock: num('f_stock'), addonName: val('f_an'), addonPrice: num('f_ap'), addonCostPrice: num('f_ac'), addonIngredientProductId: val('f_ai') }); closeModal();
    },
    delprod: (d) => { const p = S.product(d.id); openModal('<h2>Hapus ' + esc(p.name) + '?</h2><button class="d full" data-act="dodelprod" data-id="' + esc(d.id) + '">Hapus</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>'); },
    dodelprod: (d) => { S.deleteProduct(d.id); closeModal(); },
    kastab: (d) => { ui.kasTab = d.v; render(); },
    period: (d) => { ui.period = d.v; ui.selBucket = null; render(); },
    bucket: (d) => { ui.selBucket = +d.v; render(); $('#view').scrollTop = 0; },
    manual: (d) => manualModal(d.v),
    savemanual: (d) => {
      const pm = document.querySelector('#m_pm .chip.on');
      if (!(num('m_amt') > 0)) { toastShow('Nominal harus lebih dari 0.'); return; }
      S.recordManualTx({ type: d.v, amount: num('m_amt'), title: val('m_title'), note: val('m_note'), method: pm ? pm.dataset.v : 'TUNAI', category: ($('#m_cat') || {}).value || 'Belum dirinci', whenMillis: dateInputToMillis(val('m_date')) }); closeModal();
    },
    tx: (d) => txModal(d.id),
    savetx: (d) => { const t = S.data.transactions.find((x) => x.id === d.id); const ex = t.type === 'EXCHANGE';
      S.correctTx(d.id, { type: ex ? 'EXCHANGE' : val('c_type'), method: ex ? 'QRIS' : val('c_pm'), category: ex ? 'Tukar Cash' : val('c_cat') || t.category, title: val('c_title'), note: val('c_note'), amount: num('c_amt'), reason: val('c_reason'), whenMillis: val('c_date') && val('c_date') !== C.dateLabel(t.timestampMillis) ? dateInputToMillis(val('c_date')) : 0 }); closeModal(); },
    deltx: (d) => openModal('<h2>Hapus transaksi?</h2><p>Tidak bisa dibatalkan.</p><button class="d full" data-act="dodeltx" data-id="' + esc(d.id) + '">Hapus</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>'),
    dodeltx: (d) => { S.deleteTx(d.id); closeModal(); },
    settle: (d) => S.settleKasbon(d.id, d.v),
    settlegrp: (d) => openModal('<h2>Lunaskan semua?</h2><p>Semua kasbon orang ini dilunasi sekaligus (' + esc(d.v) + ') jadi satu pemasukan.</p><button class="p full" data-act="dosettlegrp" data-ids="' + esc(d.ids) + '" data-v="' + esc(d.v) + '">Ya, lunas semua</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>'),
    dosettlegrp: (d) => { S.settleKasbonGroup(d.ids.split(','), d.v); closeModal(); },
    kbtoggle: (d) => { ui.kbOpen[d.k] = !ui.kbOpen[d.k]; render(); },
    delkasbon: (d) => openModal('<h2>Hapus kasbon?</h2><button class="d full" data-act="dodelkb" data-id="' + esc(d.id) + '">Hapus</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>'),
    dodelkb: (d) => { S.deleteKasbon(d.id); closeModal(); },
    recap: () => {
      const today = C.dateLabel(Date.now());
      const txt = C.buildRecap(S.data, S.settings, Date.now());
      openModal('<h2>Rekap WhatsApp</h2><label>Tanggal rekap</label><input id="recap_date" type="date" max="' + today + '" value="' + today + '"><pre class="recap" id="recap_pre">' + esc(txt) + '</pre><div class="grid2"><button class="p" data-act="sharerecap">Kirim WhatsApp</button><button data-act="copyrecap">Salin</button></div><button class="full o" style="margin-top:8px" data-act="close">Tutup</button>');
      ui.recapText = txt;
    },
    sharerecap: () => { window.open('https://wa.me/?text=' + encodeURIComponent(ui.recapText), '_blank'); },
    copyrecap: () => copyText(ui.recapText, 'Rekap disalin.'),

    savesync: () => { S.saveSyncConfig(val('s_url'), val('s_tok')); if (Y.configured()) Y.run({ manual: true }); else toastShow('Pengaturan disimpan.'); },
    saverates: () => S.saveRates(num('r_1'), num('r_2')),
    export: () => {
      const b = new Blob([S.exportJson()], { type: 'application/json' }); const a = document.createElement('a');
      a.href = URL.createObjectURL(b); a.download = 'alifia-station-backup-' + C.dateLabel() + '.json'; document.body.appendChild(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 4000);
    },
    copyjson: () => copyText(S.exportJson(), 'JSON backup disalin.'),
    starter: () => S.addStarterData(),
    notif: () => { if (!window.Notification) { toastShow('Browser ini tidak mendukung notifikasi.'); return; } Notification.requestPermission().then((r) => toastShow(r === 'granted' ? 'Notifikasi aktif.' : 'Notifikasi tidak diizinkan.')); },
    reset: () => openModal('<h2>Hapus data di HP ini?</h2><p>Perubahan yang belum terkirim ke Sheets akan hilang. Data di Sheets tetap aman.</p><button class="d full" data-act="doreset">Ya, hapus</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>'),
    doreset: () => { S.resetLocal(); closeModal(); ui.tab = 'home'; render(); },
    lkretry: () => Y.run({ manual: true }),
    lkreload: () => location.reload(),
    lksave: () => { S.saveSyncConfig(val('lk_url'), val('lk_tok')); if (Y.configured()) Y.run({ manual: true }); S.emit(); },
    archive: () => {
      toastShow('Mengarsipkan...');
      Y.archiveOld(60).then((m) => toastShow(m), (e) => toastShow('Gagal: ' + e.message));
    },
    setupfresh: () => S.startFresh(),
    setuppull: async () => {
      S.saveSyncConfig(val('su_url'), val('su_tok'));
      if (!Y.configured()) { toastShow('Isi URL dan token dulu.'); return; }
      await Y.run({ manual: true });
      if (!S.meta.initialized) toastShow(S.sync.state === 'error' || S.sync.state === 'offline' ? S.sync.message : 'Server masih kosong. Pilih "Mulai dengan data awal".');
    }
  };

  function startModal(id) {
    const m = S.monitor(id); const rate = m.hourlyRate > 0 ? m.hourlyRate : S.settings.ratePs3;
    const presets = [[30, '30 Mnt'], [60, '1 Jam'], [90, '1,5 Jam'], [120, '2 Jam'], [150, '2,5 Jam'], [180, '3 Jam'], [240, '4 Jam'], [300, '5 Jam']];
    openModal('<h2>Mulai ' + esc(m.name) + '</h2><input type="hidden" id="st_hid" value="' + id + '"><label>Nama pelanggan (opsional)</label><input id="st_name" placeholder="Nama">' +
      '<label>Durasi</label><div class="chips" id="presets">' + presets.map((p, i) => '<button class="chip ' + (i === 1 ? 'on' : '') + '" data-act="preset" data-v="' + p[0] + '">' + p[1] + '</button>').join('') +
      '<button class="chip" data-act="preset" data-v="open">Open Billing</button></div><p>Biaya: <b id="st_price">' + rp(C.calculateFee(60, rate, S.settings.ratePs3TwoHours)) + '</b></p>' +
      '<button class="p full" data-act="dostart" data-id="' + id + '">Mulai</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>');
  }
  function orderModal(id) {
    const m = S.monitor(id); if (!m) { closeModal(); return; }
    const orders = C.parseOrders(m.ordersJson);
    const prods = S.data.products.filter((p) => p.category !== 'Bahan Add-on').sort((a, b) => a.sortOrder - b.sortOrder);
    openModal('<h2>Pesanan ' + esc(m.name) + '</h2>' + (orders.length ? orders.map((o) => '<div class="li row between"><span>' + o.quantity + 'x ' + esc(C.orderTitle(o)) + '</span><span><b>' + rp(C.orderSubtotal(o)) + '</b> <button class="sm o bad" data-act="ordrm" data-id="' + id + '" data-pid="' + esc(o.productId) + '" data-w="' + (o.withAddon ? 1 : 0) + '">✕</button></span></div>').join('') : '<p class="muted">Belum ada pesanan.</p>') +
      '<label>Tambah menu</label><div class="chips">' + prods.map((p) => '<button class="chip" data-act="ordadd" data-id="' + id + '" data-pid="' + esc(p.id) + '" data-w="0">' + esc(p.name) + '</button>' + (p.addonName ? '<button class="chip" data-act="ordadd" data-id="' + id + '" data-pid="' + esc(p.id) + '" data-w="1">' + esc(p.name) + ' + ' + esc(p.addonName) + '</button>' : '')).join('') + '</div>' +
      '<button class="p full" style="margin-top:14px" data-act="close">Selesai</button>');
  }
  function copyText(t, msg) {
    const done = () => toastShow(msg);
    if (navigator.clipboard && navigator.clipboard.writeText) navigator.clipboard.writeText(t).then(done, () => fallback());
    else fallback();
    function fallback() { const a = document.createElement('textarea'); a.value = t; document.body.appendChild(a); a.select(); try { document.execCommand('copy'); done(); } catch (e) { toastShow('Gagal menyalin.'); } a.remove(); }
  }
  function readFile(file, cb) { const r = new FileReader(); r.onload = () => { try { cb(String(r.result)); } catch (e) { toastShow('Gagal: ' + e.message); } }; r.readAsText(file); }

  // ---------- Render ----------
  function render() {
    if (!S.ready) return;
    renderTop();
    const v = $('#view');
    if (!S.meta.initialized) {
      $('#nav').innerHTML = '';
      if (!v.querySelector('#su_url')) v.innerHTML = viewSetup();
    } else {
      renderNav();
      const html = ui.tab === 'home' ? viewHome() : ui.tab === 'kasir' ? viewKasir() : ui.tab === 'stok' ? viewStok() : ui.tab === 'kas' ? viewKas() : viewMenu();
      const top = v.scrollTop;
      preserveFocus(() => { v.innerHTML = html; });
      v.scrollTop = top;
    }
    renderLock();
    if (S.toastMsg && S.toastMsg.at > (render.lastToast || 0)) { render.lastToast = S.toastMsg.at; toastShow(S.toastMsg.msg); }
  }

  document.addEventListener('click', (e) => {
    const el = e.target.closest('[data-act]');
    if (el) {
      const a = el.dataset.act;
      if (a !== 'tx' || !e.target.closest('button')) { if (act[a]) { e.preventDefault(); try { const r = act[a](el.dataset, el); if (r && r.catch) r.catch((x) => { if (!x || !x.locked) throw x; }); } catch (x) { if (!x || !x.locked) throw x; } } }
      return;
    }
    if (e.target.id === 'modal') closeModal();
  });
  document.addEventListener('input', (e) => {
    if (e.target.id === 'kasir_q') { ui.search = e.target.value; render(); }
    if (e.target.id === 'stok_q') { ui.stokSearch = e.target.value; render(); }
  });
  document.addEventListener('change', (e) => {
    if (e.target.id === 'sin_pid') { const pr = S.product(e.target.value); const c = $('#sin_cost'); if (pr && c && !c.value) c.value = pr.buyPrice; return; }
    if (e.target.id === 'recap_date') { const v = e.target.value || C.dateLabel(Date.now()); ui.recapText = C.buildRecap(S.data, S.settings, dateInputToMillis(v)); $('#recap_pre').textContent = ui.recapText; return; }
    if (e.target.id === 'kas_date') { ui.kasDate = e.target.value || ''; ui.selBucket = null; render(); return; }
    const f = e.target.files && e.target.files[0]; if (!f) return;
    if (e.target.id === 'restore_file') readFile(f, (t) => openModal('<h2>Pulihkan dari backup?</h2><p>Semua data di HP ini diganti isi file, lalu dikirim ke Sheets.</p><button class="d full" id="dorestore">Ya, pulihkan</button><button class="full o" style="margin-top:8px" data-act="close">Batal</button>', (m) => { $('#dorestore', m).onclick = () => { try { toastShow(S.restoreFromJson(t)); } catch (x) { toastShow('Gagal: ' + x.message); } closeModal(); }; }));
    else if (e.target.id === 'arch_file') readFile(f, (t) => toastShow(S.importArchive(t)));
    else if (e.target.id === 'su_file') readFile(f, (t) => { toastShow(S.restoreFromJson(t)); });
  });

  S.subscribe(render);
  setInterval(() => { if (S.meta.initialized && !document.hidden) tickTimers(); }, 1000);

  S.load().then(() => {
    render();
    if (S.meta.initialized || (Y.configured() && S.settings.autoSync)) Y.start();
    else Y.start();
    if ('serviceWorker' in navigator && location.protocol.startsWith('http')) {
      const had = !!navigator.serviceWorker.controller; let reloaded = false;
      navigator.serviceWorker.addEventListener('controllerchange', () => { if (had && !reloaded && !S.modalOpen) { reloaded = true; location.reload(); } });
      navigator.serviceWorker.register('sw.js').catch(() => {});
    }
  });
  window.__alifia = { S, Y, C, ui };
})();
