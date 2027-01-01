<div align="center">

<img src="app_icon_512.png" alt="MeydanArbedesi logosu" width="144">

# MeydanArbedesi

**Açık kaynaklı OpenArena (GPLv2) tabanlı bağımsız Android arena FPS portu**  
*Independent Android port based on open-source OpenArena (GPLv2)*

[![Tek Tıkla İndir (Son Sürüm APK)](https://img.shields.io/badge/Tek_T%C4%B1kla_%C4%B0ndir-Son_S%C3%BCr%C3%BCm_APK-E88A2E?style=for-the-badge&logo=android&logoColor=white)](https://github.com/muko-code/Arbede/releases/latest/download/Arbede.apk)
[![Son sürüm](https://img.shields.io/badge/Son_S%C3%BCr%C3%BCm-1B1F27?style=for-the-badge&logo=github&logoColor=white)](https://github.com/muko-code/Arbede/releases/latest)
[![Tüm sürümler](https://img.shields.io/badge/T%C3%BCm_S%C3%BCr%C3%BCmler-2D3340?style=for-the-badge)](https://github.com/muko-code/Arbede/releases)

Android 7.0+ · Yatay ekran · Çift Dil (TR / EN) · Ücretsiz & Reklamsız

</div>

> **Bağımsız Port Bildirimi / Independent Port Notice:**  
> **MeydanArbedesi**, resmi OpenArena uygulaması değildir; açık kaynaklı **OpenArena (GPLv2)** tabanlı bağımsız bir Android portudur.  
> *MeydanArbedesi is not the official OpenArena application; it is an independent Android port based on open-source OpenArena (GPLv2).*

## MeydanArbedesi nedir?

**MeydanArbedesi**, [OpenArena 0.8.8](https://www.openarena.ws/) oyununu [commandergenius](https://github.com/pelya/commandergenius/tree/sdl_android) Android SDL altyapısıyla modern dokunmatik telefon ve tabletlere taşıyan ücretsiz, reklamsız ve açık kaynaklı bir arena FPS portudur. Kaynak kodu [https://github.com/muko-code/Arbede](https://github.com/muko-code/Arbede) adresinde açık olarak geliştirilir.

## Öne çıkan özellikler

- **Çift dil (TR / EN) ve modern sekmeli menüler:** Ana menüden veya Ayarlar Merkezi'nden anında ve kalıcı olarak Türkçe / İngilizce arasında geçiş yapabilirsin.
- **Tek Oyunculu — Normal Mod ve Özel Oda (Yaratıcı):**
  - **Normal Mod:** Orijinal OpenArena **Turnuva (Aşamalar)** kilit/ilerleme sistemi ve hilesiz **Klasik Modlar** (`Herkes Tek`, `Takım Ölüm Maçı`, `Bayrak Kapmaca`, `Turnuva 1v1`).
  - **Özel Oda (Yaratıcı / Serbest Mod):** Tüm haritalar kilitsiz, `0–12` bot (tek başına serbest gezinti dahil), sınırsız skor/süre, `Ölümsüzlük`, `Uçma / Duvarlardan Geçme`, `Tüm Silahlar & Cephane`, yerçekimi ve koşu hızı seçenekleri + duraklatma menüsünde canlı Yaratıcı Araçlar.
- **Çok Oyunculu (LAN / Doğrudan Bağlan / Oda Kur):** Aynı Wi-Fi ağındaki odaları tara, IP:port ile doğrudan bağlan veya 3 satırlı yatay harita seçiciyle kendi odanı kur.
- **Kariyer Kartı:** Oynadığın gerçek maçlardan (oynanan maç, galibiyet, skor, ölüm, en iyi maç skoru, K/D ve kazanma oranı) kalıcı istatistik tutar.
- **Dokunmatik Kontroller, Jiroskop ve HUD Düzenleyici:** Yüzer joystick, kamera ivmesi, jiroskop nişan alma ve sürükleyip boyutlandırılabilir düğme düzeni.
- **Modern Android uyumluluğu:** 64-bit (`arm64-v8a`), 16 KB sayfa hizalamalı `.so` paketleme, Android 15+/API 37 `ACCESS_LOCAL_NETWORK` ve ses odağı uyumluluğu, arka plandan dönüşte EGL/ses/dokunmatik kurtarma.

## Kurulum adımları

1. Telefonundan [**Arbede.apk dosyasını indir**](https://github.com/muko-code/Arbede/releases/latest/download/Arbede.apk) ve aç.
2. Android izin isterse tarayıcın veya dosya yöneticin için **Bu kaynaktan uygulama yükle** seçeneğini etkinleştir.
3. **Yükle** düğmesine dokun ve **MeydanArbedesi** uygulamasını aç. İlk kurulumda oyun verileri indirileceği için Wi-Fi bağlantısı önerilir.

> **Güncellerken uygulamayı kaldırma.** Kalıcı imza anahtarı sayesinde aynı paket kimliği (`com.mukocode.arbede`) üzerinden doğrudan güncelleyerek haritalarını, ayarlarını ve kariyer istatistiklerini koruyabilirsin.

## Test ve hata bildirimi

Bir sorunla karşılaşırsan [**yeni bir hata bildirimi aç**](https://github.com/muko-code/Arbede/issues/new):

```text
Telefon veya tablet modeli:
Android sürümü:
MeydanArbedesi sürümü veya indirme tarihi:
Hatayı tekrarlamak için izlediğim adımlar:
Beklediğim sonuç:
Gerçekte ne oldu:
```

## Lisans ve Atıflar (Licenses & Credits)

Detaylı bileşen ve lisans listesi için [CREDITS.md](CREDITS.md) dosyasına bakın.

- **OpenArena Motoru ve Oyun Varlıkları (GNU GPLv2):** Oyun motoru (`id Tech 3` / `ioquake3`), OpenArena 0.8.8 oyun mantığı, haritalar ve oyun varlıkları [GNU Genel Kamu Lisansı sürüm 2 (GPLv2)](https://www.gnu.org/licenses/old-licenses/gpl-2.0.html) kapsamındadır. Android SDL köprü altyapısı [pelya/commandergenius](https://github.com/pelya/commandergenius) projesine dayanır (depodaki [COPYING](COPYING) dosyası LGPLv2.1 metnini içerir).
- **Alt Katman Açık Kaynak Kütüphaneler:** **SDL** (LGPLv2.1 / zlib), **OpenAL Soft** (LGPLv2.1), **libogg** ve **libvorbis** (BSD), **libpng** (libpng/zlib), **libjpeg** (IJG / BSD benzeri) ve **zlib** (zlib / MIT benzeri) kendi açık kaynak lisansları altında kullanılır.
- **Uygulama İkonu Atfı (CC-BY-SA):** Uygulama ikonunda (`app_icon_512.png`) kullanılan **Grism** karakter görseli [OpenArena Wiki](https://openarena.fandom.com/) kaynağından alınmıştır ve **Creative Commons Attribution-ShareAlike (CC-BY-SA)** koşulları altında paylaşılmaktadır.
- **Kaynak Kodu:** [https://github.com/muko-code/Arbede](https://github.com/muko-code/Arbede)
