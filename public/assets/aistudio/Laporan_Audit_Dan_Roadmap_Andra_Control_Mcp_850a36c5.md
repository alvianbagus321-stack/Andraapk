# Laporan Audit, Bug, & Roadmap Perbaikan — Andra Control Android Automation & MCP

**Tanggal Audit:** 21 Desember 2026  
**Perangkat Uji:** Android (resolusi `720x1600 px`, `250 dpi`, `PORTRAIT`, RAM `7.5 GB`, penyimpanan `223.60 GB`)  
**Build Terdeteksi:** `com.aistudio.jarviscompanion.kzaq.debug`  
**Cakupan:** Pengujian langsung >40 tool MCP (read-only, UI, gestur, OCR, Termux, terminal, workspace, VM, integrasi MCP eksternal) + analisis 8 screenshot diagnostik dari perangkat.

---

## 1. Root Cause Masalah Utama dari Screenshot

### 1.1 Shizuku ADB Connector Stuck di "Menunggu izin" & `adb_via_shizuku` Error
- **Bukti di perangkat:**
  - Di **Shizuku → Application management**, toggle `Andra Control (com.aistudio.jarviscompanion.kzaq.debug)` dan `Termux` sudah **ON**.
  - Di **Izin aplikasi Android**, izin **`Shizuku`** dan **`Run commands in Termux environment`** sudah berstatus **Diizinkan**.
  - Namun di Dashboard Andra Control, `Shizuku ADB Connector` tetap oranye: *"Menunggu izin - pilih Izinkan di dialog Shizuku, lalu tap Cek ulang"*.
  - Saat `adb_via_shizuku` dipanggil, tool justru mengembalikan error: *"Shizuku tidak aktif / tidak terpasang."*
- **Akar masalah kemungkinan besar:**
  - Listener binder Shizuku tidak dipasang secara *sticky* / tidak disinkronkan ulang saat aplikasi *resume* atau setelah proses Shizuku restart.
  - Pesan error di `adb_via_shizuku` tidak membedakan tiga kondisi berbeda: (1) Shizuku benar-benar tidak terpasang, (2) Shizuku binder belum *attached* (`!Shizuku.pingBinder()`), dan (3) izin ditolak / belum dicek ulang (`Shizuku.checkSelfPermission()`).
- **Perbaikan yang disarankan:**
  1. Daftarkan `Shizuku.addBinderReceivedListenerSticky(...)`, `Shizuku.addBinderDeadListener(...)`, dan `Shizuku.addRequestPermissionResultListener(...)` di `Application` / `MainActivity` / `ShizukuBridge`.
  2. Pada tombol **Sambungkan / Cek ulang** dan sebelum `adb_via_shizuku` berjalan, lakukan urutan cek eksplisit:
     - Cek package `moe.shizuku.privileged.api` terinstal.
     - Cek `Shizuku.pingBinder()` (beri timeout tunggu singkat jika service baru hidup).
     - Cek `Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED` (jika belum, panggil `Shizuku.requestPermission(reqCode)`).
     - Hanya jika semua lulus, jalankan `newProcess` / eksekusi perintah.
  3. Tambahkan tombol diagnostik kecil di card Shizuku yang menampilkan status mentah (`package`, `pingBinder`, `isPreV11`, `permission`, `uid`).
  4. Kembalikan pesan error yang akurat per kondisi di `adb_via_shizuku` (bukan selalu *"tidak aktif / tidak terpasang"*).

### 1.2 Termux Plugin Execution Error (`Invalid intent action`) Saat Menjalankan Tunnel `cloudflared`
- **Bukti di perangkat:**
  - Saat menekan tombol **Metode 2 — Tunnel HTTPS (`cloudflared`)**, Termux memunculkan error:
    - `User Action: plugin execution command`
    - `Sender: RunCommandService`
    - `Previous State: Pre-Execution` → `Current State: Failed`
    - `Error Code: 2`
    - `Error Message: Invalid intent action to RunCommandService: com.termux.service_...`
- **Akar masalah:**
  - Intent action yang dikirim ke `com.termux.app.RunCommandService` salah (tidak sesuai spesifikasi resmi Termux `RUN_COMMAND` Intent).
- **Perbaikan yang disarankan:**
  1. Ganti Intent action menjadi konstanta resmi: **`com.termux.RUN_COMMAND`**.
  2. Pastikan `ComponentName("com.termux", "com.termux.app.RunCommandService")` dan extra yang dipakai sesuai wiki Termux:
     - `com.termux.RUN_COMMAND_PATH`
     - `com.termux.RUN_COMMAND_ARGUMENTS`
     - `com.termux.RUN_COMMAND_WORKDIR`
     - `com.termux.RUN_COMMAND_BACKGROUND` (`true`/`false`)
  3. Cek juga apakah `termux_pkg` & `termux_python` menggunakan jalur eksekusi / PATH yang sama sehingga bisa diarahkan ke prefix Termux (`/data/data/com.termux/files/usr/bin`).

### 1.3 Deadlock Setup & Start Komputer Virtual (`andra_vm.sh`)
- **Bukti di perangkat:**
  - `andra_vm.sh start debian gui` gagal: **`ERROR: Distro debian belum terpasang. Jalankan setup terlebih dahulu.`**
  - `andra_vm.sh setup debian gui browser=1` juga gagal: **`Error: container 'debian' already exists. Specify a different name with '--name NAME'.`** (terjadi juga untuk **`ubuntu`**).
  - Akibatnya `vm_status` menampilkan `State: ERROR`, `INSTALLED=no`, `VNC_UP=no`, `NOVNC_UP=no`, `CDP_UP=no`.
- **Akar masalah:**
  - Pengecekan status "sudah terpasang" antara `start` dan `setup` tidak sinkron dengan kondisi aktual `proot-distro`. Log juga memperlihatkan `Setting up openbox` & `Updating certificates` pernah berjalan sebelumnya, artinya rootfs container sudah dibuat di `proot-distro` tetapi file penanda/metadata milik `andra_vm.sh` belum dianggap valid.
- **Perbaikan yang disarankan:**
  1. Jadikan `proot-distro` sendiri sebagai *single source of truth*: cek keberadaan direktori `$PREFIX/var/lib/proot-distro/installed-rootfs/<distro>` (atau output `proot-distro list --installed`).
  2. Di sub-perintah `setup`:
     - Jika container `<distro>` **sudah ada**, jangan langsung gagal di `proot-distro install` — lanjutkan ke tahap *idempotent package check/install* (atau tawarkan flag `--reinstall` yang menjalankan `proot-distro reset` / `remove`).
  3. Di sub-perintah `start`:
     - Jika container `<distro>` ada tapi marker belum tertulis, perbaiki marker dan tetap jalankan startup service (X11/Openbox/VNC/noVNC/CDP).
  4. Tambahkan tombol **Perbaiki / Reset Container** di UI Komputer Virtual untuk membersihkan container yang korup atau setengah terpasang.

---

## 2. Rekap Hasil Pengujian Tool MCP

### 2.1 Tool yang Berjalan Normal
- **Sistem & Hardware:** `cek_ram`, `get_storage`, `get_device_resolution`, `screen_orientation`, `send_notification`, `flashlight_toggle` (`on`/`off`), `record_screen` (`status`), `termux_api` (`battery`), `list_apps` (fungsional tapi butuh filter).
- **Layar & Visi:** `screenshot`, `screenshot_annotated`, `screenshot_list`, `diff_screen`, `decode_image`, `read_screen`, `open_app`, `tap`, `tap_by_text`, `swipe`, `wait_stable`.
- **Terminal, File & Jaringan:** `terminal_exec`, `terminal_reset`, `terminal_bg_start`, `terminal_bg_read`, `terminal_bg_list`, `termux_command`, `termux_file`, `shell`, `workspace_file` (`tree`, `write`, `read`, `grep`, `edit`), `download_file`, `http_request`, `web_fetch`.
- **Memori, Rencana & Ekosistem:** `agent_plan` (`get`, `set`, `update`, `clear`), `recall_memory`, `mcp_list_servers`, `github_tool_list`, `github_tool_read_docs`.

### 2.2 Tool dengan Bug, Output Tidak Lengkap, atau Perlu Perbaikan

| Tool | Kategori Masalah | Temuan Aktual | Solusi yang Disarankan |
|---|---|---|---|
| `adb_via_shizuku` | Kritis (Permission/Binder) | Error *"tidak aktif / tidak terpasang"* padahal toggle & izin Android sudah ON | Perbaiki sticky binder listener & bedakan pesan error per status |
| Tunnel `cloudflared` (UI) | Kritis (Intent) | `Error Code: 2 — Invalid intent action to RunCommandService` | Ganti action ke `com.termux.RUN_COMMAND` |
| `vm_status` / `andra_vm.sh` | Kritis (Deadlock) | `start` bilang belum terpasang, `setup` bilang container *already exists* | Cek rootfs aktual `proot-distro` & buat `setup` bersifat idempotent |
| `dumpsys_window` | Bug | `exit code: 0` tetapi stdout kosong | Tambah fallback sumber window/rotasi atau tampilkan alasan stderr |
| `get_current_app` | Bug minor | Saat keyboard tampil, mengembalikan `com.google.android.inputmethod.latin` | Filter package IME/keyboard & ambil app utama di belakangnya |
| `press_key` | Kurang fitur | Menolak `ENTER` (`Unknown or unsupported keycode action: ENTER`) | Tambahkan `ENTER`, `BACKSPACE`/`DEL`, `TAB`, `SPACE`, `SEARCH` |
| `type_text` (WebView) | Parsial | Melaporkan sukses, tetapi teks tidak ter-commit di kanvas WebView Canva | Tambahkan fallback `ACTION_PASTE` via clipboard atau `adb input text` |
| `wait_for_element` | Bug koordinat | Mengembalikan elemen off-screen negatif: `center=(360, -1704) size=646x-3407` | Clamp/filter node di luar viewport layar (`bottom > 0 && top < H && h > 0`) |
| `clipboard_read` | UX / Android 10+ | Menampilkan `(Clipboard kosong)` padahal baru ditulis `clipboard_write` | Deteksi pembatasan baca clipboard background di Android 10+ dan beri pesan akurat |
| `battery` | Tidak sesuai skema | Hanya `%` & status charger; voltase dan suhu tidak tampil | Ambil `EXTRA_VOLTAGE` & `EXTRA_TEMPERATURE` dari `BatteryManager` |
| `termux_pkg` & `termux_python` | Environment/PATH | `pkg: inaccessible or not found` & `python3 tidak ditemukan` | Arahkan ke `/data/data/com.termux/files/usr/bin` atau jalankan via `RUN_COMMAND` Termux |
| `mcp_list_tools` | Output terpotong | Terpotong di tool #24 dari 44 tool Canva karena mencetak schema penuh | Tambahkan parameter `compact: true` dan pagination (`offset`/`limit`) |
| `mcp_canva_*` (ekspos skema) | Integrasi MCP | Parameter asli Canva tertutup wrapper `$schema`/`properties`/`required` | Teruskan `inputSchema` asli dari server MCP eksternal ke deklarasi tool AI |
| `screenshot` vs resolusi | Inkonsistensi skala | Screenshot `705x1568` sedangkan display `720x1600` (beda ~2%) | Normalisasi atau dokumentasikan faktor skala agar `tap(x, y)` dari visi presisi |
| `ocr_screenshot` & `ocr_region` | Kurang metadata | Hanya teks mentah tanpa koordinat; `ocr_region` 50% atas hanya baca 2 kata | Kembalikan array `{text, x, y, w, h}` per kata/baris |

### 2.3 Tool yang Sengaja Tidak Dijalankan (Keamanan Data)
- `kill_app`, `github_tool_remove`, `save_memory`, `summarize_memory`, `vm_request_create`, `vm_control`, serta mutasi pada server Canva eksternal.

---

## 3. Fitur Baru yang Perlu Ditambahkan

1. **`hold_and_drag(x1, y1, hold_ms, x2, y2, move_ms)`**
   - Penting untuk membedakan *scroll/pan* vs *drag-and-drop* di editor WebView seperti Canva, home screen launcher, atau timeline editor.
   - Implementasi di Android `AccessibilityService`: gunakan `GestureDescription.StrokeDescription` dengan fase diam di `(x1, y1)` selama `hold_ms`, lalu lanjutkan (`willContinue`) ke path gerak menuju `(x2, y2)` selama `move_ms`.
2. **Mode *bounding box* pada `ocr_screenshot` & `ocr_region`**
   - Mengembalikan koordinat `{text, x, y, w, h}` untuk setiap blok/baris/kata agar AI dapat mengklik atau menyeret elemen di WebView/kanvas/game yang tidak memiliki node Accessibility.
3. **Parameter `query` & `include_system` pada `list_apps`**
   - Saat ini `list_apps` memotong di 50 aplikasi pertama dan didominasi paket sistem, menyulitkan pencarian package name tertentu.
4. **Opsi `verify_text` pada `type_text`**
   - Setelah mengetik, periksa ulang teks node fokus (atau fallback OCR area input) dan laporkan jujur jika aplikasi menolak/tidak meng-commit teks.
5. **Mode ringkas & pagination pada `mcp_list_tools` dan `github_tool_read_docs`**
   - Menghindari pemotongan output saat daftar tool atau README sangat panjang.

---

## 4. Urutan Prioritas Pengerjaan

1. **Prioritas P0 (Perbaiki yang rusak):** Intent `com.termux.RUN_COMMAND` untuk tunnel `cloudflared`, sticky listener + diagnostik Shizuku (`adb_via_shizuku`), serta deadlock `andra_vm.sh` (`proot-distro`).
2. **Prioritas P1 (Akurasi otomasi UI):** `hold_and_drag`, `press_key` (`ENTER`/`BACKSPACE`/`TAB`), filter off-screen di `wait_for_element` & `find_by_text`, filter IME di `get_current_app`, serta *bounding box* OCR.
3. **Prioritas P2 (Kualitas MCP & UX):** Ekspos `inputSchema` asli `mcp_canva_*`, pagination `mcp_list_tools`, perbaikan `dumpsys_window`, fallback `type_text` WebView, info `battery` lengkap, dan pesan akurat `clipboard_read` background.
