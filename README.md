<div align="center">

<img src="project/jni/application/openarena/1798671332407.png" alt="Arbede logosu" width="144">

# ARBEDE

**Android için ücretsiz, reklamsız ve açık kaynaklı arena FPS**

[![Tek Tıkla İndir (Son Sürüm APK)](https://img.shields.io/badge/Tek_T%C4%B1kla_%C4%B0ndir-Son_S%C3%BCr%C3%BCm_APK-FF5722?style=for-the-badge&logo=android&logoColor=white)](https://github.com/muko-code/Arbede/releases/latest/download/Arbede.apk)
[![Son sürüm](https://img.shields.io/badge/Son_S%C3%BCr%C3%BCm-1B1F27?style=for-the-badge&logo=github&logoColor=white)](https://github.com/muko-code/Arbede/releases/latest)
[![Tüm sürümler](https://img.shields.io/badge/T%C3%BCm_S%C3%BCr%C3%BCmler-2D3340?style=for-the-badge)](https://github.com/muko-code/Arbede/releases)

Android 7.0 ve üzeri · Yatay ekran · İlk kurulumda yaklaşık 400 MB oyun verisi

</div>

## Arbede nedir?

Arbede, [OpenArena 0.8.8](https://www.openarena.ws/) oyununu [commandergenius](https://github.com/pelya/commandergenius/tree/sdl_android) altyapısıyla Android telefonlara ve tabletlere taşıyan bir birinci şahıs nişancı oyunudur. Tamamen ücretsizdir, reklam içermez ve oyun kodu GPLv2 lisansıyla açıktır.

İster botlarla kısa bir düello yap, ister arkadaşlarınla aynı Wi-Fi ağına bağlanıp bayrak kapmaca oyna. İlk maçın ardından **Hızlı Maç** ekranındaki **ARBEDEYE GİR** düğmesiyle son ayarlarını kullanarak tekrar oynayabilirsin.

## Öne çıkan özellikler

- **Türkçe yatay menü** ile maç kurabilir, kariyerine devam edebilir veya klasik OpenArena menüsüne geçebilirsin.
- **Akıllı harita filtresi** cihazındaki haritaları tarar ve seçtiğin moda uygun olanları gösterir. Haritayı adıyla arayabilir veya **Tüm Haritaları Göster** seçeneğini açabilirsin.
- **Özel maç kuralları** ile bot sayısını, zorluğu, skor ve süre sınırlarını seçebilirsin. Tek Mermi, Sadece Roket, Vampir, can yenileme ve düşük yerçekimiyle farklı kombinasyonlar dene.
- **LAN ve çevrim içi oyun** için aynı Wi-Fi ağında oda kurabilir, IP adresiyle bir arkadaşına katılabilir veya internet sunucularını gezebilirsin.
- **Profil ve ekran ayarları** oyuncu adını, karakterini, nişangâhını, görüş açını ve hedef kare hızını hatırlar.
- **Kalıcı imza** sayesinde aynı anahtarla imzalanan yeni APK’yı mevcut kurulumun üzerine yükleyebilir, haritalarını ve ayarlarını koruyabilirsin.

### 12 oyun modu

| Oyun tarzı | Modlar |
| --- | --- |
| Bireysel mücadele | Herkes Tek, Düello 1v1, Son Kalan |
| Takım mücadelesi | Takım Çatışması, Eleme — Takım |
| Bayrak mücadelesi | Bayrak Kapmaca, Tek Bayrak, Bayraklı Eleme |
| Üs ve bölge mücadelesi | Üs Yıkımı, Hasatçı, Çifte Hâkimiyet, Bölge Kontrolü |

**Kariyer** bölümünde ayrıca zorluk seviyeni seçip tek oyunculu turnuvanın kademelerinde ilerleyebilirsin.

## Kurulum adımları

1. Telefonundan [**Arbede.apk dosyasını indir**](https://github.com/muko-code/Arbede/releases/latest/download/Arbede.apk). APK’yı doğrudan açabilirsin.
2. Android izin isterse tarayıcın veya dosya yöneticin için **Bu kaynaktan uygulama yükle** seçeneğini aç. Kurulumdan sonra izni kapatabilirsin.
3. **Yükle** düğmesine dokun ve Arbede’yi aç. İlk maç için Wi-Fi bağlantısı kullanmanı öneririz.
4. **Hızlı Maç → ARBEDEYE GİR** seçeneğine dokun. Eksik haritalar ve oyun verileri otomatik olarak `baseoa` klasörüne indirilir. İndirme tamamlanınca oyun açılır.

> **Güncellerken uygulamayı kaldırma.** Yeni APK’yı açıp **Güncelle** seçeneğini kullan. Eski bir test sürümü farklı bir anahtarla imzalanmışsa Android güncellemeyi reddedebilir. Uygulamayı kaldırmak veya verilerini temizlemek kayıtlı ayarları ve indirilen haritaları silebilir.

### Arkadaşlarla aynı Wi-Fi ağında oynamak

Bir oyuncu **Özel Maç** bölümünden modu ve haritayı seçip **Online & LAN → Oda Kur** düğmesine dokunsun. Diğer oyuncular aynı ağda **IP ile odaya katıl** alanına oda sahibinin ekranında görünen adresi ve bağlantı noktasını girsin. Örnek adres `192.168.1.5:27960`. Android yerel ağ izni isterse bağlantı için bu izni ver.

## Projenin gelişim süreci

| Aşama | Neler yapıldı? |
| --- | --- |
| Android derlemesi | OpenArena motoru Android’de çalışır hâle getirildi. GitHub Actions üzerinden kurulabilir APK üreten ilk derleme hattı kuruldu. |
| Kamera ve ekran | Birinci şahıs kamera varsayılan oldu. Hor+ ile geniş ekranlarda dikey görüş korunurken yatay görüş genişletildi. Nişangâh ve göstergelerin oranları düzeltildi. |
| Odak ve arka plan | Ekran görüntüsü alırken veya ses paneli açılırken yaşanan donma giderildi. Oyun ve ses, uygulama gerçekten arka plana geçtiğinde duraklıyor. |
| Marka kimliği | Arbede’ye özel logo tasarlandı. Türkçe menüde koyu karbon yüzeyler ve turuncu vurgular kullanıldı. |
| Kalıcı JKS imzası | Aynı imzayla güncelleme desteği eklendi. Böylece her sürümde uygulamayı kaldırıp yaklaşık 400 MB harita verisini yeniden indirme ihtiyacı ortadan kalktı. |
| Paketleme ve menü | 64 bit paketlerdeki yanlış mimarili yardımcı dosyalar ayıklandı. 16 KB sayfa hizalaması ve kütüphane kontrolleri eklendi. Modern Türkçe başlangıç menüsü oyun motoruna bağlandı. |

[Build Arbede APK iş akışı](https://github.com/muko-code/Arbede/actions/workflows/build-arbede-apk.yml), `sdl_android` dalında elle başlatılır. Kalıcı anahtarla imzalanan APK doğrulamalardan geçince [son sürüm](https://github.com/muko-code/Arbede/releases/latest) otomatik güncellenir. Geçici imzalı test paketleri yalnızca ilgili Actions çalışmasında kalır.

## Yol haritası

- [ ] Sol başparmağın dokunduğu yerde beliren yüzer joystick ve ekranın sağında kaydırarak kamera kontrolü.
- [ ] Ekran göstergelerini (HUD) ve dokunmatik düğmeleri taşıyıp boyutlandırabileceğin bir düzenleyici.
- [ ] Daha fazla telefon ve tablette performans ölçümleri ve 16 KB bellek sayfası kullanan cihazlarda uyumluluk testleri.

## Test ve hata bildirimi

Bir sorunla karşılaşırsan [**yeni bir hata bildirimi aç**](https://github.com/muko-code/Arbede/issues/new). Aşağıdaki şablonu kopyalaman, aynı sorunu kendi cihazlarımızda yeniden denememize yardımcı olur.

```text
Telefon veya tablet modeli:
Android sürümü:
Arbede sürümü veya indirme tarihi:
Hatayı tekrarlamak için izlediğim adımlar:
Beklediğim sonuç:
Gerçekte ne oldu:
```

Sorun belirli bir maçta oluşuyorsa modu ve haritayı da ekle. Varsa kişisel bilgilerini gizlediğin bir ekran görüntüsü paylaşabilirsin.

## Lisans ve emeği geçenler

Arbede’nin OpenArena tabanlı oyun kodu [GNU Genel Kamu Lisansı sürüm 2 (GPLv2)](https://www.gnu.org/licenses/old-licenses/gpl-2.0.html) kapsamında açık kaynaklıdır. SDL ve diğer bileşenlerin kendi lisansları ve telif bildirimleri geçerlidir. Depodaki [COPYING](COPYING) dosyası LGPL 2.1 metnini içerir.

- **id Software** — Quake III Arena motorunun temelleri.
- **[ioquake3](https://github.com/ioquake/ioq3)** — Açık kaynak motorun geliştirilmesi ve farklı platformlara taşınması.
- **[OpenArena](https://www.openarena.ws/)** — Oyun, karakterler, haritalar ve arena deneyimi.
- **[Sergii Pylypenko / pelya](https://github.com/pelya)** — [commandergenius](https://github.com/pelya/commandergenius), Android SDL altyapısı ve OpenArena’nın Android’e taşınması.

Arbede’yi deneyen, hata bildiren ve geliştirilmesine katkıda bulunan herkese teşekkürler.
