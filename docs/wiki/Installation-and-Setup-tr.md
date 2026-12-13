> 🌐 [English](Installation-and-Setup) · **Türkçe** · [Türkçe Ana Sayfa](Home-tr)

# Kurulum, Veri Dizini ve Kaynaktan Derleme

Bu sayfa **Vessel** masaüstü (`macOS`, `Windows`, `Linux`) ve mobil (**Android**) kurulum adımlarını, yerel veri dizinini (`<VesselRoot>`) ve kaynak koddan derleme komutlarını içerir.

---

## 1. Hazır Sürümleri İndirme (`GitHub Releases`)

Etiketlenen her sürüm (`v*`) GitHub Actions üzerinden derlenerek **[GitHub Releases](https://github.com/falsisdev/vessel/releases)** sayfasında paylaşılır (Android `.apk` paketleri de sürüm varlıklarına eklenir):

| Platform | Mimari | Paket Formatı | Açıklama |
| :--- | :--- | :--- | :--- |
| **macOS** | Apple Silicon (`aarch64-apple-darwin`) | `.dmg` | `Vessel.app` dosyasını Applications klasörüne sürükleyin |
| **macOS** | Intel (`x86_64-apple-darwin`) | `.dmg` | `Vessel.app` dosyasını Applications klasörüne sürükleyin |
| **Windows** | x64 (`x86_64-pc-windows-msvc`) | `-setup.exe` (NSIS) | Kurulum sihirbazı |
| **Linux** | x64 (`x86_64-unknown-linux-gnu`) | `.AppImage`, `.deb`, `.rpm`, `.flatpak` | Flatpak sandbox (`dev.falsis.vessel`) + yerel paketler |
| **Android** | ARM64 / ARMv7 / x86_64 (`Universal`) | `.apk` | Doğrudan APK kurulumu (`Vessel_*_android.apk`) + uygulama içi güncelleme denetimi |

---

### Linux Kurulum Notları (`.AppImage`, `.deb`, `.rpm`, `.flatpak`)

- **AppImage:** `chmod +x Vessel_*.AppImage && ./Vessel_*.AppImage`
- **Debian / Ubuntu (`.deb`):** `sudo apt install ./Vessel_*.deb`
- **Fedora / RHEL (`.rpm`):** `sudo dnf install ./Vessel-*.rpm`
- **Flatpak (`.flatpak`):**
  ```bash
  flatpak install --user Vessel_*_amd64.flatpak
  flatpak run dev.falsis.vessel
  ```
  > Flatpak içinde `<VesselRoot>` otomatik olarak XDG uygulama veri dizinine (`~/.var/app/dev.falsis.vessel/data/dev.falsis.vessel`) yerleşir.

---

### macOS Notu (`"Vessel bozuk ve açılamıyor"` Uyarısı)

Vessel açık kaynaklı ve ücretli Apple Developer ID sertifikası olmadan imzalandığı için macOS Gatekeeper internetten indirilen `.dmg` paketlerine karantina etiketi (`com.apple.quarantine`) ekler.

1. `.dmg` dosyasını açıp **Vessel.app** uygulamasını **Uygulamalar (`Applications`)** klasörüne sürükleyin.
2. **Terminal**'i açıp şu komutu bir kez çalıştırın:
   ```bash
   xattr -cr /Applications/Vessel.app
   ```
3. Ardından **Vessel**'i normal şekilde açabilirsiniz. *(Yeni bir güncelleme yüklediğinizde gerekirse aynı komutu tekrar çalıştırın.)*

---

### Windows Notu (SmartScreen)

İmzasız alpha/beta kurulum dosyalarında Windows SmartScreen *"Windows kişisel bilgisayarınızı korudu"* uyarısı gösterirse **Ek bilgi → Yine de çalıştır** seçeneğine tıklayın.

---

### Opsiyonel: Harici `mpv` Oynatıcı

Uygulama içi WebView oynatıcı HLS, MP4, WebM ve MPEG-TS akışlarını doğrudan oynatır. **MKV**, **HEVC/H.265** veya özel ses kodeklerini harici **`mpv`** ile açmak için sisteminize `mpv` kurabilirsiniz:
- **macOS:** `brew install mpv`
- **Windows:** `winget install mpv.net` veya `scoop install mpv`
- **Linux:** `sudo apt install mpv` veya `sudo pacman -S mpv`

---

## 2. Yerel Veri Klasörü (`<VesselRoot>`)

Tüm veritabanınız, eklentileriniz ve indirmeleriniz yalnızca kendi diskinizde saklanır:

```text
<VesselRoot>/
├── storage.db           # SQLite (WAL + FTS5): kütüphane, izleme geçmişi, eklentiler, alan izinleri, IPTV, önbellek
├── downloads/           # Varsayılan çevrimdışı indirme klasörü (Ayarlar -> İndirme Konumu üzerinden değiştirilebilir)
├── plugins/             # Kurulu .plugin.vessel eklenti paketleri
├── themes/              # İçe aktarılan *.theme.vessel JSON renk temaları
├── locales/             # Ekstra <dil>.json arayüz çevirileri
└── backups/             # Dışa aktarılan *.backup.vessel yedek dosyaları
```

---

## 3. Kaynaktan Derleme ve Test

### Gereksinimler
- **Rust** (`1.89+`, `rustup default stable`)
- **Node.js** (`v20+`, CI'da `v22`) ve **pnpm** (`v10+`)
- **Tauri v2 Sistem Bağımlılıkları** (macOS'ta Xcode Command Line Tools; Windows'ta C++ Build Tools + WebView2)

### Komutlar
```bash
git clone https://github.com/falsisdev/vessel.git
cd vessel

pnpm install

# Geliştirme modunda masaüstü uygulamasını başlat
pnpm --filter @vessel/desktop tauri dev

# Tüm Rust testlerini ve Clippy kontrollerini çalıştır
cargo fmt --all -- --check
cargo clippy --workspace --all-targets -- -D warnings
cargo test --workspace

# Vue/TypeScript kontrolü ve üretim derlemesi
pnpm --filter @vessel/desktop build
pnpm --filter @vessel/desktop tauri build
```


---

## iOS & iPadOS Kurulumu (%100 Ücretsiz — App Store / Ücretli Hesap Gerektirmez)

Vessel, cihaz içinde yerel QuickJS eklentileri çalıştırdığı için Apple App Store politikaları (Guideline 2.5.2) gereği App Store'da yayınlanamaz. Bunun yerine **iOS 17+** ve **iPadOS 17+** için **%100 ücretsiz (\$0)** olarak **SideStore**, **AltStore Classic** ve doğrudan GitHub Releases `.ipa` dosyası üzerinden sunulur.

### Resmi AltStore / SideStore Kaynak Adresi
```text
https://raw.githubusercontent.com/falsisdev/vessel/main/altstore-source.json
```

### Yöntem 1: SideStore (Önerilen — İlk Kurulumdan Sonra Bilgisayarsız Otomatik Yenileme)
1. iPhone veya iPad cihazına **[SideStore](https://sidestore.io/)** kur (bilgisayar yalnızca ilk kurulumda 1 kez gerekir).
2. SideStore kurulum adımlarındaki yerel VPN (StosVPN / WireGuard) bağlantısını etkinleştir.
3. **SideStore → Sources (Kaynaklar) → `+`** menüsünü aç ve yukarıdaki Resmi Kaynak Adresini yapıştır.
4. Listeden **Vessel** uygulamasını seçip **Free / İndir** butonuna bas.
5. Yeni Vessel sürümleri çıktığında SideStore içinde otomatik görünür ve tek tıkla güncellenir. Ücretsiz Apple ID'nin 7 günlük imzası Wi-Fi üzerinden bilgisayara ihtiyaç duymadan otomatik yenilenir.

### Yöntem 2: AltStore Classic (Ücretsiz)
1. Mac veya Windows bilgisayarına **[AltStore Classic](https://altstore.io/)** (AltServer) kurup telefonuna aktar.
2. **AltStore → Browse → Sources → `+`** üzerinden yukarıdaki Resmi Kaynak Adresini ekle.
3. **Vessel** uygulamasını kur. 7 günde bir bilgisayarın aynı Wi-Fi ağındayken tek tıkla yenileyebilirsin.

### Yöntem 3: Doğrudan `.ipa` (TrollStore / Özel İmzalama Araçları)
1. [GitHub Releases](https://github.com/falsisdev/vessel/releases) sayfasından `Vessel-<sürüm>-iOS-unsigned.ipa` dosyasını indir.
2. Desteklenen iOS sürümlerinde **TrollStore** (7 gün sınırı olmadan kalıcı) veya **Sideloadly / Feather / ESign** gibi araçlarla cihazına kur.

> **Önemli Not:** İlk kez yandan yüklenen (sideload) bir uygulamayı açarken iOS senden **Ayarlar → Gizlilik ve Güvenlik → Geliştirici Modu (Developer Mode)** seçeneğini açmanı isteyebilir; açıp cihazı yeniden başlattığında Vessel sorunsuz çalışır.
