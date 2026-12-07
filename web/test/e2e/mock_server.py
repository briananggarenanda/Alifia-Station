"""Tiruan Apps Script v3 untuk tes: CAS revisi, archive_put, dan tombol kontrol kegagalan (/__ctl?fail=1|0)."""
import json, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

S = {'rev': 0, 'data': None, 'fail': False, 'archives': {}, 'pushes': 0, 'events': 0}

class H(BaseHTTPRequestHandler):
    def _s(self, o, code=200):
        b = json.dumps(o).encode()
        self.send_response(code); self.send_header('Content-Type', 'application/json')
        self.send_header('Access-Control-Allow-Origin', '*'); self.send_header('Content-Length', str(len(b)))
        self.end_headers(); self.wfile.write(b)
    def do_OPTIONS(self):
        self.send_response(204); self.send_header('Access-Control-Allow-Origin', '*')
        self.send_header('Access-Control-Allow-Headers', '*'); self.end_headers()
    def do_GET(self):
        u = urlparse(self.path); q = parse_qs(u.query)
        if u.path == '/__ctl':
            if 'fail' in q: S['fail'] = q['fail'][0] == '1'
            if 'reset' in q: S.update({'rev': 0, 'data': None, 'archives': {}, 'pushes': 0, 'events': 0, 'fail': False})
            return self._s({'ok': True, 'rev': S['rev'], 'fail': S['fail'], 'pushes': S['pushes'], 'tx': len((S['data'] or {}).get('transactions', [])), 'archives': {k: len(v) for k, v in S['archives'].items()}})
        if S['fail']: return self._s({'error': 'boom'}, 500)
        if q.get('token', [''])[0] != 'ok': return self._s({'ok': False, 'error': 'Token ditolak.'})
        self._s({'ok': True, 'revision': S['rev'], 'data': S['data']})
    def do_POST(self):
        b = json.loads(self.rfile.read(int(self.headers['Content-Length'])))
        if S['fail']: return self._s({'error': 'boom'}, 500)
        if b.get('token') != 'ok': return self._s({'ok': False, 'error': 'Token ditolak.'})
        if b['action'] == 'archive_put':
            S['archives'].setdefault(b['month'], {}).update({t['id']: t for t in b['txs']})
            return self._s({'ok': True, 'count': len(b['txs'])})
        if int(b['revision']) != S['rev']: return self._s({'ok': True, 'conflict': True, 'revision': S['rev']})
        S['rev'] += 1; S['data'] = b['data']; S['pushes'] += 1; S['events'] += len(b['events'])
        self._s({'ok': True, 'revision': S['rev'], 'message': 'tersimpan'})
    def log_message(self, *a): pass

ThreadingHTTPServer(('127.0.0.1', int(sys.argv[1]) if len(sys.argv) > 1 else 8766), H).serve_forever()
