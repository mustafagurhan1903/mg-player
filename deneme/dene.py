"""Sanal telefonda uygulamayı gezer, ekran görüntüsü alır."""
import re, subprocess, sys, time, os
O = 'cikti'; os.makedirs(O, exist_ok=True); sonuc = []
def adb(*a, b=False): r = subprocess.run(['adb', *a], capture_output=True, timeout=90); return r.stdout if b else r.stdout.decode('utf8', 'replace')
def cek(ad, w=1.0): time.sleep(w); open(f'{O}/{ad}.png', 'wb').write(adb('exec-out', 'screencap', '-p', b=True))
def agac():
    for _ in range(6):
        adb('shell', 'rm', '-f', '/sdcard/d.xml'); adb('shell', 'uiautomator', 'dump', '/sdcard/d.xml'); x = adb('shell', 'cat', '/sdcard/d.xml')
        if '<node' in x: return x
        time.sleep(1)
    return ''
def bul(metin, n=0, tam=True):
    l = []
    for m in re.finditer(r'<node[^>]*>', agac()):
        t = re.search(r' text="([^"]*)"', m[0])[1]; d = re.search(r'content-desc="([^"]*)"', m[0])[1]
        if (metin in (t, d)) if tam else (metin in t or metin in d):
            a = list(map(int, re.findall(r'\d+', re.search(r'bounds="([^"]*)"', m[0])[1])))
            if a[2] > a[0] and a[3] > a[1]: l.append(((a[0] + a[2]) // 2, (a[1] + a[3]) // 2))
    return l[n] if len(l) > n else None
def dok(x, y): adb('shell', 'input', 'tap', str(x), str(y))
def tik(metin, n=0, tam=True, sure=15):
    t = time.time()
    while time.time() - t < sure:
        p = bul(metin, n, tam)
        if p: dok(*p); time.sleep(1.0); return True
        time.sleep(1)
    print('BULUNAMADI', metin); cek('yok_' + re.sub(r'\W', '', metin)); return False
def bak(ad, kosul): sonuc.append((ad, bool(kosul))); print('OK  ' if kosul else 'HATA', ad, flush=True)
def yaz(m): adb('shell', 'input', 'text', m); time.sleep(.6)
def tus(k): adb('shell', 'input', 'keyevent', k); time.sleep(1)
def oynuyor():
    s = adb('shell', 'dumpsys', 'media.audio_flinger'); a = adb('shell', 'dumpsys', 'activity', 'activities'); return 'PlayerActivity' in a[:a.find('ResumedActivity') + 4000 if 'ResumedActivity' in a else 4000]
def sayfa(): m = re.findall(r'ResumedActivity[^\n]*', adb('shell', 'dumpsys', 'activity', 'activities')); return ' '.join(m)

adb('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1'); time.sleep(40); adb('shell', 'am', 'broadcast', '-a', 'android.intent.action.CLOSE_SYSTEM_DIALOGS')
adb('shell', 'settings', 'put', 'secure', 'immersive_mode_confirmations', 'confirmed'); adb('logcat', '-c'); adb('shell', 'am', 'start', '-n', 'tr.mg.ekran/.MainActivity'); time.sleep(6)
cek('01_giris')
tik('Sunucu adresi', tam=False); yaz('http://10.0.2.2:8080'); tik('Kullanıcı adı'); yaz('ali'); tik('Şifre'); yaz('yanlis')
tus('KEYCODE_BACK'); tik('Giriş yap'); time.sleep(3); bak('yanlış şifre uyarısı', bul('Kullanıcı adı veya şifre yanlış.')); cek('02_yanlis')
tik('Göster'); p = bul('yanlis'); (dok(*p) if p else None); [tus('KEYCODE_DEL') for _ in range(7)]; yaz('gizli123'); tus('KEYCODE_BACK'); tik('Giriş yap'); time.sleep(8)
cek('03_ana'); bak('ana sayfa', bul('Yeni eklenen filmler') or bul('Oynat'))
tik('Ayrıntılar'); cek('04_film', 3); bak('film ayrıntısı', bul('Cast Away', tam=False))
tik('Oynat'); cek('05_oynatici', 12); bak('oynatıcı açık', 'PlayerActivity' in sayfa()); dok(1100, 540); cek('06_dugmeler', 1)
dok(1921, 125); time.sleep(2)
if bul('Altyazı'):
    cek('07_panel'); bak('Türkçe ses listede', bul('Türkçe', tam=False)); tik('Türkçe altyazı ara', tam=False); time.sleep(12); cek('08_arama')
    l = [t for t in re.findall(r' text="([^"]*)"', agac()) if re.search(r'(?i)cast|away|srt|open', t)]; print(l[:5]); bak('gerçek altyazı araması', l)
    if l: tik(l[0]); time.sleep(8); cek('09_altyazi'); bak('altyazı indirildi', bul('İndirilen altyazı', tam=False))
    tus('KEYCODE_BACK')
time.sleep(5); dok(1100, 540); time.sleep(1); dok(2220, 125); time.sleep(1); cek('10_diger')
if bul('Ekranı kilitle'): tik('Ekranı kilitle'); cek('11_kilit'); time.sleep(3); dok(1100, 540); time.sleep(1); cek('11b_kilit'); dok(1200, 930); time.sleep(1); cek('11c_acildi')
if os.environ.get('KISA'): sys.exit(print(adb('logcat', '-d')[-3000:]))
time.sleep(12); tus('KEYCODE_HOME'); cek('12_kucuk', 3); bak('küçük pencere', 'pinned' in adb('shell', 'dumpsys', 'activity', 'activities'))
adb('shell', 'am', 'start', '-n', 'tr.mg.ekran/.MainActivity'); time.sleep(3); cek('13_donus')
tus('KEYCODE_BACK') if 'PlayerActivity' in sayfa() else None
tik('Geri', sure=5); cek('14_devam', 2); bak('kaldığın yer', bul('Kaldığın yer') and bul('Devam et'))
tik('Devam et'); time.sleep(8); cek('15_devam_oynat'); bak('kaldığın yerden açıldı', 'PlayerActivity' in sayfa()); tus('KEYCODE_BACK')
if 'PlayerActivity' in sayfa(): tus('KEYCODE_BACK')
tik('Canlı TV'); cek('16_canli', 3); tik('TR: Kanal 5'); time.sleep(10); cek('17_canli_oynat'); bak('canlı yayın', 'PlayerActivity' in sayfa()); dok(1100, 400); cek('18_canli_dugme'); tik('Sonraki', sure=5); cek('19_sonraki', 7); tus('KEYCODE_BACK')
tik('Filmler'); cek('20_filmler', 2); adb('shell', 'input', 'swipe', '500', '1700', '500', '500', '250'); tik('Tümü', tam=False); cek('21_izgara', 3); tik('Geri')
tik('Diziler'); time.sleep(2); p = bul('Aksiyon'); dok(200, p[1] + 250) if p else None; time.sleep(4); cek('22_dizi'); tik('İlk bölümü oynat'); time.sleep(22); tus('KEYCODE_BACK'); cek('23_dizi_izlendi', 2)
adb('shell', 'input', 'swipe', '500', '1700', '500', '700', '300'); cek('24_bolumler', 2); bak('bölüm yüzdesi', bul('izledin', tam=False)); tik('Geri', sure=4) or tus('KEYCODE_BACK')
tik('Ara'); yaz('irmak'); time.sleep(3); cek('25_arama'); bak('Türkçe arama', bul('Tümü', tam=False)); tus('KEYCODE_BACK')
tik('Ana sayfa'); tik('Ayarlar'); cek('26_ayarlar', 3); tik('Altyazı eklentileri'); cek('27_eklenti', 2); tik('Geri')
adb('shell', 'input', 'swipe', '500', '1700', '500', '300', '300'); time.sleep(1); tik('Hata raporunu paylaş'); cek('28_rapor', 3); r = agac(); bak('raporda hesap yok', '10.0.2.2' not in r and 'gizli123' not in r); tus('KEYCODE_BACK')
tik('TV görünümüne geç'); tik('Geç'); time.sleep(8); cek('29_tv'); bak('TV görünümü', 'MainActivity' in sayfa()); [tus('KEYCODE_DPAD_DOWN') for _ in range(2)]; cek('30_tv')
print(adb('shell', 'run-as', 'tr.mg.ekran', 'cat', 'files/rapor.txt'))
log = adb('logcat', '-d'); open(f'{O}/log.txt', 'w').write(log); c = re.findall(r'FATAL EXCEPTION[\s\S]{0,1500}', log); print('\n'.join(c[:3])); bak('çökme yok', not [x for x in c if 'tr.mg.ekran' in x])
open(f'{O}/sonuc.txt', 'w').write('\n'.join(f'{"OK" if k else "HATA"} {a}' for a, k in sonuc))
