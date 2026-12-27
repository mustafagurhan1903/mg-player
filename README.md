# MG Player

Android telefon ve Android TV için Xtream oynatıcısı. İçinde kanal veya film yoktur; kendi yasal aboneliğinle çalışır.
Android 6 ve üstü. Telefonda dokunmatik, TV'de kumandalı görünüm kendiliğinden açılır (Ayarlar'dan değiştirilebilir).

## Kurulum

1. Bu deponun **Releases** sayfasını telefonun tarayıcısında aç, en üstteki `.apk` dosyasını indir.
2. Dosyaya dokun, tarayıcıya "bilinmeyen uygulama yükleme" izni ver, kur.

Güncellemede yeni APK'yı eskisinin üstüne kur; kaldığın yerler ve favoriler silinmez.

## Oynatıcı

| Cihaz | Hareket | İş |
|---|---|---|
| Telefon | Sola / sağa çift dokun | 10 sn sar |
| Telefon | Ortaya çift dokun | Duraklat / oynat |
| Telefon | Sağda yukarı-aşağı kaydır | Ses |
| Telefon | Solda yukarı-aşağı kaydır | Parlaklık |
| Telefon | Ses ve altyazı düğmesi | Dil seçimi, altyazıyı kapatma |
| Telefon | İki parmakla aç / kapat ya da Ekranı doldur düğmesi | Tam ekran / özgün boyut |
| Telefon | Diğer düğmesi | Uyku zamanlayıcısı, ekran kilidi, altyazı boyutu ve rengi |
| Telefon | Ana ekrana dön | Küçük pencere |
| TV | Sol / Sağ | 10 sn sar, basılı tutunca hızlanır |
| TV | Film ve dizide Yukarı, canlı yayında Sağ, ya da Menü | Ses ve altyazı seçimi |
| TV | OK | Duraklat; canlı yayında kanal listesi |
| TV | Yukarı / Aşağı | Canlı yayında kanal değiştir |
| TV | Menülerde OK basılı tut | Favoriye ekle / çıkar |

## Ek servisler (telefonda, Ayarlar'dan)

- **TMDB:** ücretsiz anahtarla Türkçe özet, afiş, oyuncular, fragman ve benzer yapımlar.
- **Altyazı eklentileri:** Stremio eklentilerinin yalnızca altyazıları kullanılır. OpenSubtitles v3 hazır gelir, anahtar istemez.

## Bilinmesi gerekenler

- Hesap bilgisi cihazda şifreli saklanır. Sunucu adresi `http://` ise bilgiler ağda şifresiz gider; varsa `https://` kullan.
- Kayıtlar yalnızca o cihazdadır, telefon ile TV arasında eşitlenmez.
- `imza/kisisel.jks` yalnızca kişisel kullanım içindir, uygulamayı mağazaya koymaya uygun değildir.

## Geliştirme

- Telefon ekranları Jetpack Compose ile, TV ekranı `assets/` içindeki web arayüzüyle yazıldı.
- `main` dalına gönderilen her değişiklik APK olarak Releases sayfasına çıkar.
- Actions sekmesindeki **Deneme** işi, uygulamayı sanal telefonda sahte sunucuyla gezer ve ekran görüntülerini `deneme-sonuc` dalına yazar.
