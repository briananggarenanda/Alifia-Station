"""Tes end-to-end: dua HP, server gagal -> terkunci, data besar, hapus tidak hidup lagi, arsip."""
import json, subprocess, sys, time, urllib.request, os
from playwright.sync_api import sync_playwright

WEB = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
procs = [subprocess.Popen([sys.executable, '-m', 'http.server', '8765', '-d', WEB], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL),
         subprocess.Popen([sys.executable, os.path.join(os.path.dirname(__file__), 'mock_server.py'), '8766'])]
time.sleep(1.2)
BASE = 'http://127.0.0.1:8765/index.html'; API = 'http://127.0.0.1:8766/exec'
def ctl(q): return json.load(urllib.request.urlopen('http://127.0.0.1:8766/__ctl?' + q))
fails = []
def check(name, cond, extra=''):
    print(('PASS ' if cond else 'FAIL ') + name + ((' :: ' + str(extra)) if extra != '' else ''))
    if not cond: fails.append(name)
def locked(pg): return pg.evaluate("!!__alifia.S.lock()")
def overlay(pg): return pg.evaluate("(()=>{const l=document.querySelector('#lock');return !l.hidden && getComputedStyle(l).display!=='none'})()")
def try_tx(pg, amt=1000):
    return pg.evaluate("(a)=>{try{__alifia.S.recordManualTx({type:'INCOME',method:'TUNAI',category:'Lainnya',title:'T'+a,amount:a});return 'ok'}catch(e){return e.locked?'locked':'err:'+e.message}}", amt)
def settle(pg, ms=1800): pg.wait_for_timeout(ms)
def setup(ctx):
    pg = ctx.new_page(); pg.errs = []
    pg.on('pageerror', lambda e: pg.errs.append(str(e)))
    pg.goto(BASE); pg.wait_for_timeout(500)
    pg.fill('#su_url', API); pg.fill('#su_tok', 'ok'); pg.click('[data-act=setupfresh]'); pg.wait_for_timeout(300)
    return pg

try:
    ctl('reset=1')
    with sync_playwright() as p:
        b = p.chromium.launch()
        A = b.new_context(viewport={'width': 390, 'height': 844}); B = b.new_context(viewport={'width': 390, 'height': 844})
        a = A.new_page(); a.errs = []; a.on('pageerror', lambda e: a.errs.append(str(e)))
        a.goto(BASE); a.wait_for_timeout(400)
        # 1. belum diatur sinkron -> mulai fresh tetap terkunci sampai URL+token diisi
        a.evaluate("__alifia.S.settings.syncUrl='" + API + "';__alifia.S.settings.syncToken='ok'")
        a.click('[data-act=setupfresh]'); a.wait_for_timeout(300)
        a.evaluate("__alifia.Y.run({manual:true})"); settle(a, 1200)
        check('A tersinkron setelah setup', a.evaluate("__alifia.S.sync.state") == 'ok', a.evaluate("__alifia.S.sync.message"))
        check('A tidak terkunci saat sehat', not locked(a) and not overlay(a))
        check('A bisa catat transaksi', try_tx(a, 5000) == 'ok'); settle(a)
        check('Server menerima transaksi A', ctl('x=1')['pushes'] >= 1 and ctl('x=1')['tx'] >= 1, ctl('x=1'))

        # 2. server gagal -> kunci besar, tidak bisa klik apapun
        ctl('fail=1'); a.evaluate("__alifia.Y.run({manual:true})"); settle(a, 800)
        check('Layar peringatan muncul saat sync gagal', overlay(a))
        check('Transaksi ditolak saat terkunci', try_tx(a, 7777) == 'locked')
        covered = a.evaluate("(()=>{const el=document.elementFromPoint(195,800);return !!el.closest('#lock')})()")
        check('Klik di nav tertutup overlay', covered)
        txn = a.evaluate("__alifia.S.data.transactions.filter(t=>t.title==='T7777').length")
        check('Tidak ada transaksi bocor saat terkunci', txn == 0)
        ctl('fail=0'); a.click('[data-act=lkretry]'); settle(a, 1200)
        check('Overlay hilang setelah pulih', not overlay(a) and not locked(a))
        check('Bisa catat lagi setelah pulih', try_tx(a, 3000) == 'ok'); settle(a)

        a.context.set_offline(True); a.evaluate("window.dispatchEvent(new Event('offline'));__alifia.Y.run({manual:true})"); settle(a, 800)
        check('Offline: layar peringatan + transaksi ditolak', overlay(a) and try_tx(a, 8888) == 'locked' and a.evaluate("__alifia.S.sync.state") == 'offline')
        check('Offline: tidak ada tombol darurat', a.locator('[data-act=lkoverride]').count() == 0)
        a.context.set_offline(False); a.evaluate("__alifia.Y.run({manual:true})"); settle(a, 1500)
        check('Online lagi: kunci terbuka', not overlay(a))

        # 3. HP B tarik data terakhir
        bp = B.new_page(); bp.errs = []; bp.on('pageerror', lambda e: bp.errs.append(str(e)))
        bp.goto(BASE); bp.wait_for_timeout(400)
        bp.fill('#su_url', API); bp.fill('#su_tok', 'ok'); bp.click('[data-act=setuppull]'); settle(bp, 1500)
        titles = bp.evaluate("__alifia.S.data.transactions.map(t=>t.title)")
        check('HP B melihat data terbaru HP A', 'T5000' in titles and 'T3000' in titles, titles[:6])
        check('HP B tidak terkunci', not locked(bp))

        # 4. hapus di B tidak hidup lagi setelah A sync (tombstone)
        tid = bp.evaluate("__alifia.S.data.transactions.find(t=>t.title==='T3000').id")
        bp.evaluate("(id)=>__alifia.S.deleteTx(id)", tid); settle(bp, 2500)
        a.evaluate("__alifia.Y.run({manual:true})"); settle(a, 1200)
        check('Hapus di B hilang di A', a.evaluate("__alifia.S.data.transactions.every(t=>t.title!=='T3000')"))
        # A menulis lagi; item terhapus tidak boleh kembali
        try_tx(a, 1111); settle(a, 2500)
        srv = json.load(urllib.request.urlopen(API + '?token=ok'))
        check('Server tidak menghidupkan lagi yang terhapus', all(t['title'] != 'T3000' for t in srv['data']['transactions']))

        # 5. dua HP menulis bersamaan (CAS): keduanya selamat
        ctl('x=1')
        a.evaluate("(()=>{__alifia.Y.schedule=()=>{}})()"); bp.evaluate("(()=>{__alifia.Y.schedule=()=>{}})()")
        try_tx(a, 2001); try_tx(bp, 2002)
        a.evaluate("__alifia.Y.run({manual:true})"); bp.evaluate("__alifia.Y.run({manual:true})"); settle(a, 2500)
        a.evaluate("__alifia.Y.run({manual:true})"); bp.evaluate("__alifia.Y.run({manual:true})"); settle(a, 2000)
        srv = json.load(urllib.request.urlopen(API + '?token=ok'))
        ts = [t['title'] for t in srv['data']['transactions']]
        check('Penulisan bersamaan: dua transaksi sama-sama masuk', 'T2001' in ts and 'T2002' in ts, ts[:8])
        check('Tidak ada duplikasi id', len(ts) == len(set(t['id'] for t in srv['data']['transactions'])))

        # 6. data besar (> 50.000 karakter, ribuan transaksi)
        a.evaluate("""()=>{const S=__alifia.S,C=__alifia.C;S.mutate((d)=>{for(let i=0;i<3000;i++){const t=C.newTx({title:'Besar '+i,amount:1000+i,timestampMillis:Date.now()-i*60000});d.transactions.push(t)}},[])}""")
        a.evaluate("__alifia.Y.run({manual:true})"); settle(a, 4000)
        info = ctl('x=1')
        check('3000+ transaksi (>1 MB) tetap tersinkron', a.evaluate("__alifia.S.sync.state") == 'ok' and info['tx'] >= 3000, info)
        size = a.evaluate("JSON.stringify(__alifia.C.encodePayload(__alifia.S.data,__alifia.S.settings,1)).length")
        print('   ukuran payload', size)

        # 7. arsip bulanan: saldo sama persis sebelum/sesudah
        a.evaluate("""()=>{const S=__alifia.S,C=__alifia.C;S.mutate((d)=>{for(let i=0;i<20;i++){d.transactions.push(C.newTx({title:'Lama '+i,amount:10000,category:'Kasir',costAmount:4000,paymentMethod:i%2?'QRIS':'TUNAI',timestampMillis:new Date(2026,8,5+(i%10),12).getTime()}))}},[])}""")
        settle(a, 2500)
        before = a.evaluate("(()=>{const s=__alifia.S.summary();return [s.cashDrawer,s.qrisBalance,s.profit,s.income]})()")
        msg = a.evaluate("__alifia.Y.archiveOld(60).then(m=>m,e=>'ERR '+e.message)"); settle(a, 2500)
        after = a.evaluate("(()=>{const s=__alifia.S.summary();return [s.cashDrawer,s.qrisBalance,s.profit,s.income]})()")
        check('Arsip berhasil', not str(msg).startswith('ERR'), msg)
        check('Saldo, laba, omzet sama setelah arsip', before == after, [before, after])
        check('Server menyimpan arsip bulan itu', ctl('x=1')['archives'].get('2026-09', 0) >= 20, ctl('x=1')['archives'])
        check('Transaksi lama hilang dari data aktif', a.evaluate("__alifia.S.data.transactions.every(t=>!t.title.startsWith('Lama'))"))

        # 8. error aplikasi memunculkan peringatan
        a.evaluate("setTimeout(()=>{throw new Error('uji error')},0)"); settle(a, 400)
        check('Error runtime mengunci transaksi', overlay(a) and try_tx(a, 9) == 'locked')

        for nm, pg in (('A', a), ('B', bp)):
            real = [e for e in pg.errs if 'uji error' not in e]
            check('Tanpa pageerror tak terduga di ' + nm, not real, real)
        b.close()
finally:
    for pr in procs: pr.terminate()
print('\nGAGAL:' if fails else '\nSEMUA LOLOS', fails or '')
sys.exit(1 if fails else 0)
