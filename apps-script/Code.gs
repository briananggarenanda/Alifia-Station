/**
 * Alifia Station - Apps Script v3
 * - Data disimpan per potongan 40.000 karakter (batas sel Sheets 50.000).
 * - Revisi dicek di server (CAS): kalau HP mengirim berdasarkan revisi lama, server menolak (conflict:true) dan HP menggabungkan ulang.
 * - Backup harian otomatis (tab Backup_YYYYMMDD, disimpan 14 hari terakhir).
 * - Arsip bulanan (tab Arsip_YYYY-MM) diisi lewat action archive_put.
 * Token: Project Settings > Script Properties > ALIFIA_TOKEN
 */
var CHUNK = 40000;
var TZ = 'Asia/Bangkok';
var STORE = 'AlifiaStore', LOG = 'AlifiaEventLog', LEGACY = 'AlifiaSync';
var KEEP_BACKUPS = 14, KEEP_LOG_ROWS = 3000;

function json_(o) { return ContentService.createTextOutput(JSON.stringify(o)).setMimeType(ContentService.MimeType.JSON); }
function sheet_(name) { var ss = SpreadsheetApp.getActiveSpreadsheet(); return ss.getSheetByName(name) || ss.insertSheet(name); }
function token_() { return PropertiesService.getScriptProperties().getProperty('ALIFIA_TOKEN'); }
function authorized_(t) { var k = token_(); return !!k && t === k; }

function readStore_() {
  var sh = sheet_(STORE);
  var meta = sh.getRange(2, 2, 1, 3).getValues()[0];
  var rev = Number(meta[0]) || 0, chunks = Number(meta[2]) || 0;
  var text = '';
  if (chunks > 0) {
    text = sh.getRange(2, 1, chunks, 1).getValues().map(function (r) { return String(r[0]); }).join('');
  } else {
    var lg = SpreadsheetApp.getActiveSpreadsheet().getSheetByName(LEGACY);
    if (lg) { text = String(lg.getRange('A2').getValue() || ''); rev = Number(lg.getRange('B2').getValue()) || rev; }
  }
  return { revision: rev, text: text, chunks: chunks };
}

function writeStore_(text, rev) {
  var sh = sheet_(STORE);
  var parts = [];
  for (var i = 0; i < text.length; i += CHUNK) parts.push([text.substring(i, i + CHUNK)]);
  if (!parts.length) parts.push(['']);
  var old = Number(sh.getRange('D2').getValue()) || 0;
  if (sh.getMaxRows() < parts.length + 1) sh.insertRowsAfter(sh.getMaxRows(), parts.length + 1 - sh.getMaxRows());
  sh.getRange(2, 1, parts.length, 1).setNumberFormat('@').setValues(parts);
  if (old > parts.length) sh.getRange(parts.length + 2, 1, old - parts.length, 1).clearContent();
  sh.getRange('A1:D1').setValues([['Data (potongan)', 'Revision', 'UpdatedAt', 'Chunks']]);
  sh.getRange('B2').setValue(rev);
  sh.getRange('C2').setValue(new Date()).setNumberFormat('yyyy-mm-dd hh:mm:ss');
  sh.getRange('D2').setValue(parts.length);
}

function dailyBackup_(text, rev) {
  var day = Utilities.formatDate(new Date(), TZ, 'yyyyMMdd');
  var name = 'Backup_' + day;
  var ss = SpreadsheetApp.getActiveSpreadsheet();
  if (ss.getSheetByName(name)) return;
  var sh = ss.insertSheet(name);
  var parts = [];
  for (var i = 0; i < text.length; i += CHUNK) parts.push([text.substring(i, i + CHUNK)]);
  if (parts.length) sh.getRange(2, 1, parts.length, 1).setNumberFormat('@').setValues(parts);
  sh.getRange('A1:C1').setValues([['Backup potongan', 'Revision', 'Dibuat']]);
  sh.getRange('B2').setValue(rev); sh.getRange('C2').setValue(new Date()).setNumberFormat('yyyy-mm-dd hh:mm:ss');
  var names = ss.getSheets().map(function (s) { return s.getName(); }).filter(function (n) { return /^Backup_\d{8}$/.test(n); }).sort();
  while (names.length > KEEP_BACKUPS) { ss.deleteSheet(ss.getSheetByName(names.shift())); }
}

function logEvents_(events, rev) {
  if (!events || !events.length) return;
  var sh = sheet_(LOG);
  if (sh.getLastRow() === 0) sh.appendRow(['Waktu', 'Revision', 'Entitas', 'ID', 'Aksi', 'Ringkasan']);
  var rows = events.map(function (e) { return [new Date(Number(e.createdAtMillis) || Date.now()), rev, e.entityType, e.entityId, e.action, e.summary]; });
  sh.getRange(sh.getLastRow() + 1, 1, rows.length, 6).setValues(rows);
  sh.getRange(2, 1, sh.getLastRow() - 1, 1).setNumberFormat('yyyy-mm-dd hh:mm:ss');
  var extra = sh.getLastRow() - 1 - KEEP_LOG_ROWS;
  if (extra > 0) sh.deleteRows(2, extra);
}

function doGet(e) {
  var p = (e && e.parameter) || {};
  if (!authorized_(p.token)) return json_({ ok: false, error: 'Token ditolak.' });
  var st = readStore_();
  if (p.action === 'health') return json_({ ok: true, revision: st.revision, chars: st.text.length, chunks: st.chunks });
  var data = null;
  try { data = st.text ? JSON.parse(st.text) : null; } catch (err) { return json_({ ok: false, error: 'Data di Sheet rusak: ' + err.message }); }
  return json_({ ok: true, revision: st.revision, data: data });
}

function doPost(e) {
  var body;
  try { body = JSON.parse(e.postData.contents); } catch (err) { return json_({ ok: false, error: 'Body bukan JSON.' }); }
  if (!authorized_(body.token)) return json_({ ok: false, error: 'Token ditolak.' });
  var lock = LockService.getScriptLock();
  if (!lock.tryLock(25000)) return json_({ ok: false, error: 'Server sibuk, coba lagi.' });
  try {
    if (body.action === 'archive_put') return archivePut_(body);
    if (body.action !== 'push') return json_({ ok: false, error: 'Aksi tidak dikenal.' });
    var cur = readStore_();
    if (Number(body.revision) !== cur.revision) return json_({ ok: true, conflict: true, revision: cur.revision });
    var text = JSON.stringify(body.data || {});
    var rev = cur.revision + 1;
    dailyBackup_(cur.text, cur.revision);   // cadangan kondisi sebelum perubahan hari ini
    writeStore_(text, rev);
    logEvents_(body.events, rev);
    return json_({ ok: true, revision: rev, message: 'tersimpan (' + text.length + ' karakter)' });
  } catch (err) {
    return json_({ ok: false, error: String(err && err.message || err) });
  } finally { lock.releaseLock(); }
}

function archivePut_(body) {
  var month = String(body.month || ''); var txs = body.txs || [];
  if (!/^\d{4}-\d{2}$/.test(month)) return json_({ ok: false, error: 'Bulan tidak valid.' });
  var sh = sheet_('Arsip_' + month);
  if (sh.getLastRow() === 0) sh.appendRow(['ID', 'Waktu', 'Tipe', 'Metode', 'Kategori', 'Judul', 'Catatan', 'Nominal', 'HPP', 'JSON']);
  var have = {};
  if (sh.getLastRow() > 1) sh.getRange(2, 1, sh.getLastRow() - 1, 1).getValues().forEach(function (r) { have[String(r[0])] = true; });
  var rows = [];
  txs.forEach(function (t) {
    if (have[t.id]) return;
    rows.push([t.id, new Date(Number(t.timestampMillis)), t.type, t.paymentMethod, t.category, t.title, t.note, t.amount, t.costAmount || 0, JSON.stringify(t)]);
  });
  if (rows.length) sh.getRange(sh.getLastRow() + 1, 1, rows.length, 10).setValues(rows);
  var present = {};
  if (sh.getLastRow() > 1) sh.getRange(2, 1, sh.getLastRow() - 1, 1).getValues().forEach(function (r) { present[String(r[0])] = true; });
  var count = txs.filter(function (t) { return present[t.id]; }).length;
  return json_({ ok: true, count: count });
}
