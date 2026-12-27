"""Deneme için sahte Xtream sunucusu. Gerçek içerik yoktur; videolar ffmpeg ile üretilir."""
import base64, json, os, re, subprocess, sys, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs
from PIL import Image, ImageDraw
D = '/tmp/ornek'; os.makedirs(D, exist_ok=True); K = 'http://10.0.2.2:8080'
AD = ['Kuzey Rüzgârı', 'Şehrin Işıkları', 'Uzun Yol', 'IRMAK', 'Çınar Altı', 'Gece Vardiyası', 'Deniz Feneri']

def uret():
    open(D + '/a.srt', 'w').write('1\n00:00:01,000 --> 00:01:50,000\nGömülü altyazı satırı\n')
    t = ['ffmpeg', '-v', 'error', '-y', '-f', 'lavfi', '-i', 'testsrc2=s=640x360:r=25:d=120', '-f', 'lavfi', '-i', 'sine=440:d=120', '-f', 'lavfi', '-i', 'sine=880:d=120', '-i', D + '/a.srt',
         '-map', '0', '-map', '1', '-map', '2', '-map', '3', '-c:v', 'libx264', '-preset', 'veryfast', '-pix_fmt', 'yuv420p', '-g', '50', '-c:a', 'aac', '-metadata:s:a:0', 'language=eng', '-metadata:s:a:1', 'language=tur', '-metadata:s:s:0', 'language=tur']
    subprocess.check_call(t + ['-c:s', 'srt', D + '/v.mkv'])
    subprocess.check_call(['ffmpeg', '-v', 'error', '-y', '-i', D + '/v.mkv', '-map', '0:v', '-map', '0:a', '-c', 'copy', '-movflags', '+faststart', D + '/v.mp4'])

def resim(n, w, h):
    c = lambda k: tuple(int(60 + 120 * abs(((n * 37 + k) % 100) / 50 - 1)) for k in (k, k + 33, k + 66))
    i = Image.new('RGB', (w, h), c(0)); d = ImageDraw.Draw(i); r = w // 4
    d.ellipse((w * .6 - r, h * .35 - r, w * .6 + r, h * .35 + r), fill=c(50)); p = f'{D}/{n}_{w}.jpg'; i.save(p); return open(p, 'rb').read()

def api(q):
    a, now = q.get('action', ''), int(time.time())
    kat = [{'category_id': str(i), 'category_name': n} for i, n in enumerate(['Aksiyon', 'Dram', 'Komedi', 'Belgesel', 'Çocuk'])]
    if a.endswith('categories'): return kat
    if a == 'get_vod_streams':
        l = [{'stream_id': i, 'name': f'{AD[i % 7]} {i}', 'stream_icon': f'{K}/p/{i}.jpg', 'rating': str(5 + i % 5), 'added': str(now - i * 1000 - 10), 'category_id': str(i % 6), 'container_extension': 'mkv' if i % 2 == 0 else 'mp4'} for i in range(20000)]
        return [{'stream_id': 90001, 'name': 'TR | Cast Away (2000) [4K]', 'stream_icon': f'{K}/p/77.jpg', 'rating': None, 'added': str(now), 'category_id': '1', 'container_extension': 'mkv'}] + l
    if a == 'get_series': return [{'series_id': i, 'name': f'Dizi {AD[i % 7]} {i}', 'cover': f'{K}/p/{i + 50}.jpg', 'plot': 'Bir kasabaya dönen kardeşlerin hikâyesi.', 'rating': 7, 'last_modified': str(now - i), 'backdrop_path': [f'{K}/b/{i}.jpg'], 'category_id': str(i % 5)} for i in range(3000)]
    if a == 'get_live_streams': return [{'stream_id': i, 'name': f'TR: Kanal {i}', 'stream_icon': '' if i % 3 else f'{K}/p/{i}.jpg', 'category_id': str(i % 5)} for i in range(4000)]
    if a == 'get_vod_info': return {'info': {'plot': 'Yıllar sonra memleketine dönen bir mühendis, eski bir sırrın peşine düşer.', 'genre': 'Dram', 'releasedate': '2000-12-22', 'duration_secs': 120, 'cast': 'Örnek Oyuncu', 'backdrop_path': [f'{K}/b/7.jpg']}}
    if a == 'get_series_info': return {'info': {'plot': 'Bir kasabaya dönen kardeşlerin hikâyesi.', 'genre': 'Dram', 'backdrop_path': [f'{K}/b/9.jpg']}, 'episodes': {str(s): [{'id': str(s * 100 + e), 'episode_num': e, 'title': f'Dizi - S0{s}E0{e} - Bölüm adı {e}', 'container_extension': 'mp4', 'season': s, 'info': {'duration_secs': 120, 'movie_image': f'{K}/b/{e}.jpg'}} for e in range(1, 9)] for s in (1, 2)}}
    if a == 'get_short_epg': return {'epg_listings': [{'title': base64.b64encode(t.encode()).decode(), 'start_timestamp': str(now - 1200 + i * 3600), 'stop_timestamp': str(now + 2400 + i * 3600)} for i, t in enumerate(['Ana Haber Bülteni', 'Işıklı Şehir'])]}
    return {'user_info': {'auth': 1 if q.get('password') == 'gizli123' else 0, 'status': 'Active', 'exp_date': str(now + 9000000), 'max_connections': '1'}}

class H(BaseHTTPRequestHandler):
    protocol_version = 'HTTP/1.1'
    def log_message(self, f, *a): print(self.command, self.path.split('?')[0], self.headers.get('Range', ''), *a[1:2], flush=True)
    def ver(self, b, tur, kod=200, ek=()):
        self.send_response(kod); self.send_header('Content-Type', tur); self.send_header('Content-Length', str(len(b)))
        for k, v in ek: self.send_header(k, v)
        self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        u = urlparse(self.path); q = {k: v[0] for k, v in parse_qs(u.query).items()}
        try:
            if u.path == '/player_api.php': return self.ver(json.dumps(api(q)).encode(), 'application/json')
            m = re.match(r'/(p|b)/(\d+)\.jpg', u.path)
            if m: return self.ver(resim(int(m[2]), *((300, 450) if m[1] == 'p' else (960, 540))), 'image/jpeg')
            m = re.match(r'/(movie|series)/ali/gizli123/(\d+)\.(mkv|mp4)$', u.path)
            if m:
                b = open(f'{D}/v.{m[3]}', 'rb').read(); r = re.match(r'bytes=(\d+)-(\d*)', self.headers.get('Range', ''))
                if not r: return self.ver(b, 'video/' + m[3], ek=[('Accept-Ranges', 'bytes')])
                i, s = int(r[1]), int(r[2] or len(b) - 1); return self.ver(b[i:s + 1], 'video/' + m[3], 206, [('Content-Range', f'bytes {i}-{s}/{len(b)}')])
            if re.match(r'/live/ali/gizli123/\d+\.ts$', u.path):
                self.send_response(200); self.send_header('Content-Type', 'video/mp2t'); self.send_header('Connection', 'close'); self.end_headers(); self.close_connection = True
                p = subprocess.Popen(['ffmpeg', '-v', 'error', '-re', '-stream_loop', '-1', '-i', D + '/v.mp4', '-map', '0:v', '-map', '0:a', '-c', 'copy', '-f', 'mpegts', '-'], stdout=subprocess.PIPE)
                try:
                    while True:
                        x = p.stdout.read(18800)
                        if not x: break
                        self.wfile.write(x)
                finally: p.kill()
                return
            self.ver(b'', 'text/plain', 404)
        except (BrokenPipeError, ConnectionResetError): pass

uret(); print('hazır', flush=True)
ThreadingHTTPServer(('0.0.0.0', 8080), H).serve_forever()
