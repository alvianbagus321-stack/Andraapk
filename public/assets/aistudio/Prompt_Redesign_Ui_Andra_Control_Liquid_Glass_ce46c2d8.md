# Prompt Implementasi AI Agent: Redesign UI Andra Control (Slate-Blue Frosted Liquid Glass + Saturn Hero + Customizable Theme + Motion)

> **Cara pakai:** Lampirkan **5 gambar referensi mockup** (`Dashboard Saturnus`, `Tools`, `Asisten`, `Termux & Linux VM`, `Sandbox`) bersama file `.md` ini ke AI coding agent kamu (OpenCode / Cursor / Claude Code).

---

## Peran & Tujuan Utama

Kamu adalah **Senior Android UI/UX Engineer (Jetpack Compose / Kotlin)**. Rombak seluruh antarmuka aplikasi **Andra Control** agar identik secara kualitas visual dengan **5 gambar referensi mockup yang dilampirkan**, menggantikan desain kartu abu-abu Material lama yang terasa datar (*generic dark UI*).

**Wajib dipertahankan:** Jangan menghapus atau merusak fungsi existing aplikasi (122 katalog tools, Local HTTP Loopback `127.0.0.1:8765`, `X-Local-Token`, OAuth 2.0, integrasi Termux, VM Debian/Ubuntu, Sandbox Accessibility, Voice/Quiz Analyzer, dan chat Asisten).

---

## 1. Bahasa Visual & Design System ("Slate Studio Liquid Glass")

Terapkan token visual terpusat (`AndraThemeTokens.kt`):
- **Atmosfer Latar (Default Preset: `Slate Studio`)**
  - Gradasi radial/linear halus `#192731` → `#354C5C` dengan sorot cahaya volumetrik diagonal lembut di pojok kanan atas (`alpha 0.08–0.14`) dan kabut halus di bawah hero Saturnus.
  - **Dilarang**: gradasi neon ungu/cyan mencolok, bayangan hitam pekat tebal, atau kartu abu-abu pekat bergaya Material default.
- **Permukaan Kaca (*Frosted Smoked-Glass*)**
  - Fill: `primaryText.copy(alpha = glassOpacity)` (default `0.06f`–`0.09f`, dapat diatur pengguna).
  - Border *hairline*: `1.dp` `Color.White.copy(alpha = 0.14f)` dengan highlight atas tipis `alpha 0.22f`.
  - Sudut: `20.dp`–`24.dp` untuk card utama, `14.dp`–`16.dp` untuk input/segmented control, `999.dp` untuk pill & toggle.
- **Tipografi**
  - UI & heading: sans-serif geometris bersih (mis. `Inter` / `Plus Jakarta Sans` / fallback sistem bersih).
  - Endpoint, koordinat `(X, Y)`, ID tool (`open_app`), & output terminal: **monospace** tabular.
- **Tombol & Toggle**
  - Tombol aksi utama (`Start Tunnel`, `Mulai VM`, `Pindai`, `Tap`, `Terapkan Teks`, tombol kirim): **putih solid (`#F4F7FA`) dengan teks gelap (`#101820`)**.
  - Tombol sekunder (`Stop`, `Log & Layar`, `Atur API`, `Tap ID`, `HOME`/`BACK`/`RECENTS`): *outlined frosted glass* (`1.dp` border tipis).
  - Toggle switch: slim, monokrom lembut (putih saat ON, slate transparan saat OFF), **bukan** biru neon tebal.
- **Warna Semantik**
  - Online / Active: `#10B981` (hanya untuk titik status kecil & pill ringkas).
  - Pending / Warning (`Shizuku ADB`): `#F59E0B`.
  - High Risk / `Full Access` border: `#E11D48` tipis (`alpha 0.55f`).

---

## 2. Sistem Kustomisasi Warna di Dalam Aplikasi (`ThemeSettings`)

Tambahkan menu **Tema & Tampilan** (bisa diakses dari ikon gear / tab `04 Sistem` di Dashboard) dengan penyimpanan persisten (`DataStore` / `SharedPreferences`) dan transisi warna **real-time** menggunakan `animateColorAsState`:

1. **5 Preset Atmosfer Siap Pakai**
   - `Slate Studio` *(Default — persis gambar referensi)*: `#192731` → `#354C5C`, aksen `#F4F7FA`
   - `Obsidian Mono`: `#0A0B0E` → `#181B22`, aksen `#E5E7EB`
   - `Deep Emerald`: `#0F1F1D` → `#1E3E39`, aksen `#D1FAE5`
   - `Midnight Indigo`: `#11162B` → `#242F59`, aksen `#E0E7FF`
   - `Warm Titanium`: `#1E1B18` → `#3D3630`, aksen `#F5E6D3`
2. **Kontrol Kustomisasi Manual**
   - **Warna Aksen Utama** (color picker / swatch hex — mempengaruhi highlight pill aktif, tombol utama/aksen, dan indikator tab).
   - **Warna Latar Atas & Bawah** (gradient start & end color).
   - **Tint & Intensitas Kaca (`glassOpacity`)**: slider `4%` – `18%`.
   - **Kekuatan Cahaya Studio & Efek Blur**: slider `Rendah / Sedang / Tinggi` (otomatis tetap ringan di GPU mobile).
   - **Warna Aksen Status Online**: opsi hijau `#10B981`, *ice blue*, putih monokrom, atau warna aksen pilihan pengguna.
   - Tombol **`Reset ke Default (Slate Studio)`**.

---

## 3. Spesifikasi Tata Letak 5 Layar (Ikuti Gambar Referensi)

### 3.1 Dashboard (`01 Utama` — Hero Planet Saturnus)
- **Top bar**: Judul `Andra Control`, pill status `● Online`, dan toggle utama kanan atas.
- **Hero Centerpiece**:
  - Eyebrow `v2.68 · BUILD 70` di atas judul `Andra Core`.
  - **Planet Saturnus** (drawable/render 3D/layer transparan berkualitas tinggi dengan cincin miring halus) melayang di atas ***dotted tick-mark ring* melingkar (`< 360° >`)** yang bisa digeser/diputar halus.
  - **Vertical Side Tabs di tepi kiri**: `01 Utama`, `02 Suara`, `03 Model`, `04 Sistem` (dengan indikator putih aktif yang meluncur mulus).
- **Card Kaca Bagian Bawah** (berubah halus sesuai seksi yang dipilih):
  - `01 Utama`: `Jendela Mengambang` (`Indikator Suara`, `Panel Tugas & Balasan`), grid 2 kolom `Quiz Analyzer` & `Asisten Suara` (`Mati` + `Uji Suara`), dan `Model & Endpoint` (`qwen3.6-35b-a3b` + mini *sparkline* + `Atur API`).
  - `02 Suara` / `03 Model` / `04 Sistem`: Layanan Sistem (`Accessibility`, `Local Loopback`, `Screen Capture`, `Storage`, `Shizuku ADB` + `Reconnect`), `X-Local-Token`, `Integrasi MCP Eksternal` (dengan **2 pilihan tunnel: `Quick` | `Permanent` + kolom `Permanent Tunnel URL` yang dapat diedit**), metrik ringkas (`Battery`, `Network`, `Active App`), dan `Log Permintaan`.

### 3.2 Tools (`Katalog Tools`)
- Header `Katalog Tools` + subtitle `122 aktif · 122 tersedia` + 3 tombol ikon *outlined* kanan atas.
- Card `Mode Izin AI` dengan 4 segmen horizontal: `Sandboxed`, `Low Risk`, `Full Access` (border merah-rose tipis saat aktif), `Custom`.
- Search bar kaca + chip filter horizontal (`Semua (122)`, `MCP (1/12)`, `GitHub (1)`, `Aktif`).
- Daftar card tool ringkas (`Buka Aplikasi / open_app`, `Ketik Teks / type_text`, `Tap Layar / tap`, dst.) berisi ikon kiri, nama + badge ID monospace, titik risiko, ikon *Edit* & *Run*, serta *toggle* slim kanan.

### 3.3 Asisten (AI Chat)
- Context header kaca ringkas: dropdown model (`● qwen3.6-35b-a3b`), 3 ikon cepat (Terminal, Suara, Pengaturan), dan baris pill (`+ Sesi`, `Terminal`, `Log Pikir`).
- Area chat lega dengan emblem Saturnus kecil saat kosong/greeting.
- Bubble pesan user di kanan (*frosted glass*) dan kartu jawaban AI di kiri (lengkap dengan panel *collapsible* `Proses Berpikir`, durasi, ikon *Copy* & *TTS*).
- *Floating composer bar* di atas dock: ikon lampiran, input `Tulis pesan atau instruksi...`, ikon mikrofon, dan tombol kirim putih bulat.

### 3.4 Termux & Linux VM
- Eyebrow `LINUX ENVIRONMENT` + judul `Termux & Linux VM`.
- Card `Komputer Virtual AI`: pill status `● Berhenti`, segmented control distro (`Debian ~750 MB` | `Ubuntu ~900 MB`), segmented control mode (`Desktop GUI` | `Terminal CLI`), toggle `Sertakan Browser Chromium`, tombol putih `Mulai VM` + *outlined* `Log & Layar`.
- Card `Terminal AI Agent (Live)`: badge `SH · main`, konsol monospace gelap transparan, pill perintah cepat (`pwd`, `ls -la`, `df -h`, `uname -a`), serta input perintah bawah + tombol kirim putih.

### 3.5 Sandbox
- Eyebrow `SANDBOX · UI AUTOMATION` + judul `Sandbox`.
- Card `Inspeksi Hirarki UI` + tombol putih penuh `Pindai`.
- Card `Ketuk & Gestur`: input koordinat `X` / `Y` monospace + tombol putih `Tap`, input `Target Element ID / ViewID` + *outlined* `Tap ID`, baris `Swipe (500,1500 → 500,500)` + *outlined* `Swipe Up`.
- Card `Input Teks`: input `Teks yang akan diisi` + tombol putih `Terapkan Teks`.
- Card `Navigasi Sistem`: 3 tombol kaca *outlined* sejajar (`HOME`, `BACK`, `RECENTS`).

---

## 4. Sistem Animasi & Interaksi "Liquid Glass" (Target 60 FPS)

Gunakan `animate*AsState`, `AnimatedVisibility`, `AnimatedContent`, `spring(dampingRatio = 0.72f, stiffness = 380f)`, dan **selalu gunakan `Modifier.graphicsLayer { ... }`** untuk animasi posisi/skala/rotasi/alpha agar mulus di GPU mobile (termasuk chipset kelas menengah seperti MediaTek Mali-G52).

1. **Animasi Masuk Aplikasi (Cold Start / Entry)**
   - Background *slate-blue* & sorot cahaya volumetrik *fade-in* lembut (`450ms`).
   - Planet Saturnus muncul dengan *scale* `0.86f → 1.0f` + *subtle float* vertikal pelan (`±6.dp`, infinite sine ease-in-out).
   - Cincin *dotted tick-mark* berputar masuk halus lalu berjalan sangat lambat.
   - Card-card kaca muncul berurutan (*staggered enter*: delay `50ms` per card, slide `24.dp → 0.dp` + fade).
2. **Animasi Toggle `Online ↔ Offline`**
   - **Saat diaktifkan (`Online`)**: pill status melakukan *color morph* ke warna status aktif, titik indikator menampilkan *expanding radar pulse ring*, kecerahan cahaya volumetrik diagonal naik tipis, dan rotasi cincin Saturnus sedikit lebih hidup.
   - **Saat dimatikan (`Offline`)**: pill meredup ke slate netral, *pulse* berhenti, atmosfer latar sedikit lebih redup, dan planet melambat lembut.
   - Sertakan *haptic feedback* ringan (`HapticFeedbackType.TextHandleMove` / `LongPress`).
3. **Animasi Chat (`Asisten`)**
   - **Saat menekan Kirim**: tombol kirim memberi *press spring bounce* (`0.88f → 1.0f`), *bubble* user meluncur dari bawah (`slideInVertically` + *scale* `0.94f → 1.0f` + *fade*).
   - **Saat AI berpikir**: emblem Saturnus kecil di kartu jawaban berputar perlahan dengan *shimmer* halus di baris `Proses Berpikir`.
   - **Expand/collapse `Proses Berpikir`**: gunakan `animateContentSize(spring())` + rotasi ikon chevron `0° ↔ 180°`.
   - **Saat pesan jawaban muncul**: *fade-in* bertahap yang ringan tanpa membuat scroll loncat.
4. **Interaksi *Liquid Glass* pada Menu yang Bisa Digeser**
   - **Bottom Navigation Dock** (`Dashboard | Sandbox | Termux | Asisten | Tools`):
     - Buat **kapsul indikator kaca aktif** yang **meluncur & meregang lentur (*elastic rubber-band stretch*)** mengikuti posisi jari saat pengguna mengetuk atau **menggeser (*horizontal drag*)** di atas dock.
     - Saat digeser, tambahkan *specular highlight shimmer* tipis yang bergerak mengikuti `dragOffsetX` sehingga terasa seperti kaca cair yang memantulkan cahaya.
     - Begitu jari dilepas, kapsul melakukan *magnetic snap* ke tab terdekat dengan `spring(dampingRatio = 0.65f, stiffness = 420f)` + haptic tick tipis.
   - **Vertical Side Tabs di Dashboard** (`01 Utama`–`04 Sistem`):
     - Indikator garis putih kiri ikut meluncur *spring* saat digeser/diketuk dan konten kartu berpindah dengan `AnimatedContent` (fade + subtle slide).
   - **Hero Saturnus `< 360° >`**:
     - Mendukung drag horizontal halus untuk memiringkan/memutar sudut Saturnus & *dotted tick-ring* dengan inersia pelan.
   - **Segmented Control (`Quick | Permanent`, `Debian | Ubuntu`, `Mode Izin AI`)**:
     - Gunakan indikator *sliding glass pill* yang berpindah halus antar opsi, bukan sekadar ganti warna instan.
   - **Floating Overlay Panel / Bottom Sheet**:
     - Efek *parallax/scale* tipis + *blur* lembut saat ditarik/digeser, dan *spring snap* saat dilepas.
5. **Performa & Fallback**
   - Sediakan efek *frosted blur* nyata (`Modifier.blur` / `RenderEffect` pada Android 12+ dan library seperti `Haze` bila tersedia) dengan **fallback gradien transparan berlapis** untuk Android <12 atau mode hemat baterai.
   - Sediakan toggle **`Kurangi Animasi`** di pengaturan tema (dan hormati setting sistem `ANIMATOR_DURATION_SCALE`).
   - Hindari melakukan blur dinamis berulang kali di dalam `LazyColumn` yang panjang (pakai *static frosted background + hairline border* untuk item list katalog Tools agar scroll 122 item tetap 60 FPS).

---

## 5. Catatan Teknis Bug Existing (Jangan Sampai Terlewat)

Jika sekaligus merapikan kode saat redesign:
1. **Shizuku**: Screenshot dashboard menunjukkan pesan *"Library Shizuku tidak termuat di APK (perbarui app)"*. Pastikan dependensi `dev.rikka.shizuku:api` & `dev.rikka.shizuku:provider` masuk ke build Gradle dan tidak ter-strip oleh ProGuard/R8.
2. **Termux Tunnel (`cloudflared`)**: Pastikan Intent ke `RunCommandService` memakai action resmi **`com.termux.RUN_COMMAND`** dan kolom **`Permanent Tunnel URL`** pada tab Tunnel tetap dapat diedit & disimpan secara persisten.

---

## 6. Kriteria Selesai (Checklist Verifikasi)

- [ ] Ke-5 layar (`Dashboard`, `Tools`, `Asisten`, `Termux`, `Sandbox`) konsisten memakai tema *frosted smoked-glass* seperti gambar referensi.
- [ ] Planet Saturnus tampil tajam di atas *dotted tick-ring* dan merespons drag horizontal.
- [ ] Pengaturan **Tema & Tampilan** berhasil mengganti preset & warna kustom secara live dan tersimpan setelah app ditutup.
- [ ] Animasi *entry*, toggle `Online/Offline`, pengiriman chat + `Proses Berpikir`, dan **liquid-glass sliding dock** berjalan mulus tanpa patah-patah.
- [ ] Seluruh fitur existing (122 tools, tunnel, VM, Terminal, Sandbox, Asisten) tetap berfungsi normal.
