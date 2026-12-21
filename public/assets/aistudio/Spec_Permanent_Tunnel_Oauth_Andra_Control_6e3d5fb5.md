# Spesifikasi Implementasi AI Agent: Permanent Tunnel & OAuth 2.0 Proxy untuk Andra Control

Dokumen ini adalah panduan implementasi lengkap siap eksekusi untuk AI coding agent agar menambahkan fitur **2 pilihan tunnel (Cloudflare Quick Tunnel & Permanent Cloud Link berbasis OAuth 2.0)** dengan **kolom URL permanen yang bisa diedit/dipindah** dan aktivasi **1-klik** di dalam aplikasi Andra Control.

---

## 1. Tujuan & Perilaku Utama

1. **Dual-Mode Tunnel di UI Andra Control**
   - **Mode 1 — Cloudflare Quick Tunnel (Default / Acak)**: Menjalankan `cloudflared tunnel --url http://127.0.0.1:8765` di Termux dan menampilkan URL `https://*.trycloudflare.com/mcp`.
   - **Mode 2 — Permanent Cloud Link (URL Tetap + OAuth 2.0)**: Menggunakan **satu URL HTTPS permanen** (mis. `https://andra-mcp.vercel.app/mcp`) yang dapat diedit di dalam kolom khusus. Saat tombol **Start Tunnel** ditekan:
     1. App tetap menjalankan `cloudflared` di Termux (atau membaca tunnel aktif yang ada).
     2. Begitu URL `trycloudflare.com` muncul, app otomatis mengirim `POST <permanentBaseUrl>/api/register` dengan `syncSecret` untuk memperbarui target upstream.
     3. AI client (Gemini / Claude / ChatGPT) cukup didaftarkan **sekali** ke URL permanen tersebut dan **tetap memakai OAuth 2.0 yang sudah ada di Andra Control** tanpa login ulang ketika URL `trycloudflare.com` berganti.
2. **Kolom URL Permanen yang Fleksibel (Bisa Diganti / Dipindah Tunnel)**
   - Pengguna dapat mengubah isi kolom `Permanent Tunnel URL` kapan saja (mis. pindah dari project Vercel A ke Vercel B, ke subdomain Cloudflare Named Tunnel, atau ke Tailscale Funnel).
   - Simpan nilai kolom tersebut di penyimpanan persisten lokal (`SharedPreferences` / `DataStore`).
   - Jika pengguna mengganti URL permanen lalu menekan **Simpan & Aktifkan** / **Start Tunnel**, app langsung menyinkronkan target ke URL baru tersebut (dan memutus sinkronisasi dari URL lama).

---

## 2. Prasyarat Wajib (Perbaikan Bug Existing P0)

Saat ini tombol tunnel `cloudflared` di Dashboard gagal dengan error Termux:
`Error Code: 2 — Invalid intent action to RunCommandService: com.termux.service_...`

**Wajib diperbaiki sebelum mengaktifkan fitur Permanent Tunnel:**
- Gunakan Intent action resmi Termux: **`com.termux.RUN_COMMAND`** (bukan `com.termux.service_...`).
- Gunakan komponen eksplisit: `ComponentName("com.termux", "com.termux.app.RunCommandService")`.
- Gunakan extra resmi:
  - `com.termux.RUN_COMMAND_PATH` (contoh: `"/data/data/com.termux/files/usr/bin/bash"`)
  - `com.termux.RUN_COMMAND_ARGUMENTS` (array `String`)
  - `com.termux.RUN_COMMAND_WORKDIR` (`"/data/data/com.termux/files/home"`)
  - `com.termux.RUN_COMMAND_BACKGROUND` (`true`)

---

## 3. Arsitektur Proxy Vercel (OAuth 2.0 Passthrough)

```text
AI Client (Gemini / Claude / ChatGPT)
        │  URL permanen + OAuth Bearer token (tidak pernah berubah)
        ▼
https://<permanent-domain>/mcp   (serta /.well-known/*, /authorize, /token, /register)
        │  Vercel Serverless Function membaca upstream tunnel_url dari Upstash Redis
        │  + meneruskan header Authorization / X-Local-Token
        │  + rewrite origin pada JSON metadata OAuth ke domain permanen
        ▼
https://<random>.trycloudflare.com
        │  Cloudflare Quick Tunnel dari Termux
        ▼
http://127.0.0.1:8765  (Server MCP & OAuth lokal Andra Control)
```

### Struktur File Repo Proxy (`andra-mcp-proxy`)
```text
andra-mcp-proxy/
├── package.json
├── vercel.json
└── api/
    ├── register.js      # Endpoint untuk HP mendaftarkan/update URL tunnel terbaru
    └── proxy.js         # Catch-all proxy untuk /mcp & seluruh endpoint OAuth 2.0
```

### 3.1 `package.json`
```json
{
  "name": "andra-mcp-proxy",
  "version": "1.0.0",
  "private": true,
  "type": "module",
  "dependencies": {
    "@upstash/redis": "^1.34.0"
  }
}
```

### 3.2 `vercel.json`
```json
{
  "rewrites": [
    { "source": "/api/register", "destination": "/api/register" },
    { "source": "/(.*)", "destination": "/api/proxy?__path=/$1" }
  ]
}
```

### 3.3 `api/register.js`
Environment variables yang dibutuhkan di Vercel:
- `KV_REST_API_URL` & `KV_REST_API_TOKEN` (otomatis terisi saat menghubungkan **Upstash Redis** di Vercel Marketplace)
- `SYNC_SECRET` (string acak rahasia yang sama dengan yang diisi di UI Andra Control)

```js
import { Redis } from "@upstash/redis";

const redis = Redis.fromEnv();
const DEFAULT_KEY = "andra:upstream:default";

export default async function handler(req, res) {
  if (req.method !== "POST") {
    return res.status(405).json({ error: "Method not allowed" });
  }

  const secret = req.headers["x-sync-secret"] || "";
  if (!process.env.SYNC_SECRET || secret !== process.env.SYNC_SECRET) {
    return res.status(401).json({ error: "Unauthorized: invalid X-Sync-Secret" });
  }

  const { tunnelUrl, deviceId } = req.body || {};
  if (!tunnelUrl || typeof tunnelUrl !== "string") {
    return res.status(400).json({ error: "Missing tunnelUrl" });
  }

  let parsed;
  try {
    parsed = new URL(tunnelUrl);
  } catch {
    return res.status(400).json({ error: "Invalid tunnelUrl format" });
  }

  if (parsed.protocol !== "https:") {
    return res.status(400).json({ error: "tunnelUrl must use https://" });
  }

  const cleanOrigin = parsed.origin;
  const key = deviceId ? `andra:upstream:${String(deviceId).replace(/[^a-zA-Z0-9_-]/g, "")}` : DEFAULT_KEY;

  await redis.set(key, {
    upstream: cleanOrigin,
    updatedAt: new Date().toISOString(),
  });

  return res.status(200).json({
    ok: true,
    key,
    upstream: cleanOrigin,
  });
}
```

### 3.4 `api/proxy.js` (MCP + OAuth 2.0 Passthrough + Metadata Rewrite)
```js
import { Redis } from "@upstash/redis";

const redis = Redis.fromEnv();
const DEFAULT_KEY = "andra:upstream:default";

const HOP_BY_HOP_HEADERS = new Set([
  "connection",
  "keep-alive",
  "proxy-authenticate",
  "proxy-authorization",
  "te",
  "trailers",
  "transfer-encoding",
  "upgrade",
  "host",
  "content-length",
]);

function readRawBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    req.on("data", (chunk) => chunks.push(chunk));
    req.on("end", () => resolve(Buffer.concat(chunks)));
    req.on("error", reject);
  });
}

export default async function handler(req, res) {
  // Ekstrak path asli & buang __path internal dari query string
  const urlObj = new URL(req.url, `https://${req.headers.host}`);
  const targetPath = urlObj.searchParams.get("__path") || "/";
  urlObj.searchParams.delete("__path");
  const qs = urlObj.searchParams.toString();

  // Opsi healthcheck cepat
  if (targetPath === "/health" || targetPath === "/api/health") {
    const rec = await redis.get(DEFAULT_KEY);
    return res.status(200).json({
      ok: true,
      hasUpstream: Boolean(rec?.upstream),
      updatedAt: rec?.updatedAt || null,
    });
  }

  const record = await redis.get(DEFAULT_KEY);
  const upstreamOrigin = record?.upstream;

  if (!upstreamOrigin) {
    return res.status(503).json({
      error: "tunnel_offline",
      message: "Tunnel HP belum aktif. Tekan 'Start Tunnel' di Andra Control.",
    });
  }

  const targetUrl = `${upstreamOrigin}${targetPath}${qs ? `?${qs}` : ""}`;
  const publicOrigin = `https://${req.headers["x-forwarded-host"] || req.headers.host}`;

  const forwardHeaders = new Headers();
  for (const [k, v] of Object.entries(req.headers)) {
    if (!v || HOP_BY_HOP_HEADERS.has(k.toLowerCase())) continue;
    forwardHeaders.set(k, Array.isArray(v) ? v.join(", ") : String(v));
  }
  forwardHeaders.set("x-forwarded-host", req.headers["x-forwarded-host"] || req.headers.host);
  forwardHeaders.set("x-forwarded-proto", "https");

  const method = req.method || "GET";
  const hasBody = method !== "GET" && method !== "HEAD";
  const body = hasBody ? await readRawBody(req) : undefined;

  let upstreamRes;
  try {
    upstreamRes = await fetch(targetUrl, {
      method,
      headers: forwardHeaders,
      body,
      redirect: "manual",
    });
  } catch (err) {
    return res.status(502).json({
      error: "upstream_unreachable",
      message: "Tunnel HP tidak merespons. Pastikan Andra Control & cloudflared aktif.",
      detail: String(err?.message || err),
    });
  }

  // Salin status & header (tulis ulang Location redirect jika mengarah ke trycloudflare.com)
  res.status(upstreamRes.status);
  upstreamRes.headers.forEach((value, key) => {
    const lower = key.toLowerCase();
    if (HOP_BY_HOP_HEADERS.has(lower) || lower === "content-encoding") return;
    if (lower === "location" && value.startsWith(upstreamOrigin)) {
      res.setHeader(key, value.replace(upstreamOrigin, publicOrigin));
      return;
    }
    res.setHeader(key, value);
  });

  const contentType = (upstreamRes.headers.get("content-type") || "").toLowerCase();
  const isOAuthMetadata =
    targetPath.startsWith("/.well-known/") ||
    targetPath.includes("oauth-authorization-server") ||
    targetPath.includes("oauth-protected-resource");

  // Rewrite origin upstream -> domain permanen pada metadata OAuth
  if (isOAuthMetadata && contentType.includes("application/json")) {
    const rawText = await upstreamRes.text();
    const rewritten = rawText.replaceAll(upstreamOrigin, publicOrigin);
    res.setHeader("content-type", "application/json; charset=utf-8");
    return res.send(rewritten);
  }

  const buf = Buffer.from(await upstreamRes.arrayBuffer());
  return res.send(buf);
}
```

---

## 4. Perubahan yang Harus Dibuat di Aplikasi Android (`Andra Control`)

### 4.1 Penyimpanan Konfigurasi Persisten (`TunnelConfigStore`)
Simpan di `SharedPreferences` / `DataStore`:
- `tunnel_mode`: `"cloudflare_quick"` | `"permanent_proxy"`
- `permanent_tunnel_url`: `String` (default kosong atau contoh `"https://andra-mcp.vercel.app"`, otomatis di-normalize tanpa trailing slash)
- `permanent_sync_secret`: `String` (nilai `X-Sync-Secret` yang cocok dengan env `SYNC_SECRET` di Vercel)
- `permanent_device_id`: `String` (opsional, default `"default"`)
- `last_quick_tunnel_url`: `String` (URL `trycloudflare.com` terakhir)
- `last_sync_status`: `String` (`"synced"` | `"syncing"` | `"error"` | `"idle"`)
- `last_sync_time`: `Long`

### 4.2 Perubahan Server MCP & OAuth Lokal (`127.0.0.1:8765`)
Saat membangun URL `issuer`, `authorization_endpoint`, `token_endpoint`, `registration_endpoint`, dan `resource` di endpoint `/.well-known/*`:
- Periksa header `X-Forwarded-Host` dan `X-Forwarded-Proto`.
- Jika ada (permintaan masuk melalui proxy Vercel), gunakan `${proto}://${forwardedHost}` sebagai `baseUrl` OAuth — dengan begitu alur OAuth 2.0 tetap valid walaupun URL `trycloudflare.com` berubah di belakang layar.
- Pertahankan dukungan `Authorization: Bearer <token>`, `X-Local-Token`, dan OAuth 2.0 yang sudah ada.

### 4.3 Logika Sinkronisasi Otomatis (`PermanentTunnelSync.kt`)
```kotlin
suspend fun syncUpstreamToPermanentHost(
    permanentBaseUrl: String,
    syncSecret: String,
    quickTunnelUrl: String,
    deviceId: String? = null
): Result<String> = withContext(Dispatchers.IO) {
    try {
        val base = permanentBaseUrl.trim().trimEnd('/')
            .removeSuffix("/mcp")
        val endpoint = "$base/api/register"

        val bodyJson = JSONObject().apply {
            put("tunnelUrl", quickTunnelUrl.trim().trimEnd('/'))
            if (!deviceId.isNullOrBlank()) put("deviceId", deviceId.trim())
        }

        val req = Request.Builder()
            .url(endpoint)
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .addHeader("X-Sync-Secret", syncSecret.trim())
            .build()

        httpClient.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (resp.isSuccessful) Result.success(base)
            else Result.failure(IllegalStateException("HTTP ${resp.code}: $text"))
        }
    } catch (e: Exception) {
        Result.failure(e)
    }
}
```

### 4.4 Alur 1-Klik Saat Tombol **Start Tunnel** Ditekan
1. Validasi pilihan `tunnel_mode`:
   - Jika `permanent_proxy`, pastikan `permanent_tunnel_url` valid (`https://...`).
2. Jalankan `cloudflared` via Termux menggunakan Intent **`com.termux.RUN_COMMAND`**.
3. Pantau log/output untuk menangkap URL `https://[a-z0-9-]+\.trycloudflare\.com`.
4. Simpan ke `last_quick_tunnel_url`.
5. Jika `tunnel_mode == "permanent_proxy"` dan `permanent_sync_secret` tidak kosong:
   - Panggil `syncUpstreamToPermanentHost(...)` secara otomatis.
   - Jika sukses, tampilkan indikator hijau: **`Permanent URL Aktif & Tersinkron`**.
   - Jika gagal (mis. `401` secret salah atau offline), tampilkan error spesifik beserta tombol **Coba Sinkron Ulang**.
   - (Opsional untuk mode **Named Tunnel / Tailscale Funnel**): Jika pengguna mengisi URL yang tidak memakai `/api/register`, sediakan toggle **"Lewati auto-register (saya pakai Named Tunnel / Tailscale)"** agar kolom URL tetap bisa dipakai untuk menampung & menyalin URL permanen jenis apa pun.

### 4.5 Spesifikasi UI di Card "Integrasi MCP Eksternal"
Tambahkan pada bagian **Metode 2 — Tunnel HTTPS**:
1. **Segmented Control / Pilihan Mode** (2 opsi):
   - `Cloudflare (Quick)`
   - `Permanent URL (OAuth)`
2. **Kolom Input `Permanent Tunnel URL`** *(dapat diedit kapan saja)*:
   - Placeholder: `https://andra-mcp.vercel.app`
   - Helper text: *"Ubah URL ini kapan saja jika ingin pindah hosting/proxy tunnel."*
   - Preview otomatis endpoint MCP di bawahnya: `<url>/mcp`
   - Tombol **`Copy`** di samping kanan preview untuk menyalin URL MCP permanen.
3. **Kolom Input `Sync Secret`** *(masked password + tombol Show/Hide)*:
   - Harus sama dengan `SYNC_SECRET` di Vercel.
   - Toggle kecil: `Auto-sync URL Cloudflare ke Proxy` (default **ON**).
4. **Tombol Aksi Utama (1-Klik)**:
   - **`Start Tunnel`** (menyalakan `cloudflared` + otomatis sync ke `Permanent Tunnel URL`)
   - **`Stop`** (menghentikan `cloudflared`)
5. **Status Badge Real-Time**:
   - `Idle` | `Menjalankan cloudflared...` | `Menyinkronkan ke URL Permanen...` | `Aktif (OAuth Ready)` | `Error: <pesan singkat>`

---

## 5. Checklist Verifikasi (Acceptance Criteria)

- [ ] Intent Termux sudah menggunakan `com.termux.RUN_COMMAND` (tidak lagi muncul `Error Code: 2`).
- [ ] Mode `Cloudflare (Quick)` tetap berfungsi mandiri seperti sebelumnya.
- [ ] Kolom `Permanent Tunnel URL` bisa diedit, tersimpan setelah app ditutup, dan mudah diganti ke domain proxy lain.
- [ ] Menekan **Start Tunnel** di mode `Permanent URL (OAuth)` otomatis menjalankan `cloudflared` **dan** mengirim `POST /api/register` dengan `X-Sync-Secret`.
- [ ] Mengakses `GET <permanent_url>/health` mengembalikan `hasUpstream: true` dan `updatedAt` terbaru.
- [ ] Mengakses `GET <permanent_url>/.well-known/oauth-authorization-server` mengembalikan `issuer`, `authorization_endpoint`, dan `token_endpoint` menggunakan **domain permanen**, bukan `trycloudflare.com`.
- [ ] Setelah HP restart dan `cloudflared` menghasilkan URL acak baru, AI client yang sudah login OAuth ke `<permanent_url>/mcp` tetap bisa memanggil tool tanpa setup ulang URL atau login ulang.
