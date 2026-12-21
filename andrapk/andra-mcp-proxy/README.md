# andra-mcp-proxy

Proxy Vercel ringan untuk memberikan **URL MCP permanen** dengan dukungan penuh **OAuth 2.0 passthrough** bagi aplikasi **Andra Control**.

---

## Cara Membuat Tunnel Permanen di Vercel (Langkah demi Langkah)

### 1. Upload Folder ke GitHub
Buat repository GitHub baru (mis. `andra-mcp-proxy`), lalu upload **isi** folder `andra-mcp-proxy/` sehingga root repo berisi:
- `package.json`
- `vercel.json`
- `api/register.js`
- `api/proxy.js`

*(Jika ingin lewat terminal dari komputer)*:
```bash
cd andra-mcp-proxy
git init
git add .
git commit -m "init andra-mcp-proxy"
git branch -M main
git remote add origin https://github.com/<USERNAME>/andra-mcp-proxy.git
git push -u origin main
```

### 2. Import Project di Vercel
1. Buka [vercel.com](https://vercel.com) dan login (pakai akun GitHub).
2. Klik **Add New... -> Project**.
3. Pilih repo `andra-mcp-proxy` -> klik **Import**.
4. Biarkan **Framework Preset** = `Other` dan **Root Directory** = `./` -> klik **Deploy**.

### 3. Hubungkan Upstash Redis (Wajib)
1. Buka project `andra-mcp-proxy` yang baru dibuat di Vercel.
2. Buka tab **Storage** (atau **Marketplace**).
3. Pilih **Upstash for Redis** -> **Create / Add** (pilih paket **Free**).
4. Sambungkan database tersebut ke project `andra-mcp-proxy` (environment `production` dan `preview`).
   - Vercel akan otomatis mengisi `KV_REST_API_URL` dan `KV_REST_API_TOKEN`.

### 4. Tambah Environment Variable `SYNC_SECRET`
1. Buka aplikasi **Andra Control** -> **Dashboard** -> **Integrasi MCP Eksternal** -> **Metode 2**.
2. Pilih mode **Permanent URL (OAuth)** lalu tekan **Buat Secret Acak** (otomatis disalin ke clipboard).
3. Di Vercel, buka **Settings -> Environment Variables**.
4. Tambahkan variabel baru:
   - **Key**: `SYNC_SECRET`
   - **Value**: *(tempel secret acak tadi)*
   - Centang **Production**, **Preview**, dan **Development** -> **Save**.

### 5. Redeploy Vercel
1. Buka tab **Deployments** di Vercel.
2. Pada deployment terbaru, klik ikon **`...`** -> **Redeploy**.
3. Setelah status **Ready**, salin URL domain permanennya (mis. `https://andra-mcp-proxy.vercel.app`).

### 6. Hubungkan ke Andra Control (1-Klik)
1. Pastikan Termux sudah disiapkan (pakai tombol salin **Setup Termux 1-Command** di tab Termux: `curl -fsSL http://127.0.0.1:8765/setup-all.sh | bash`).
2. Di **Andra Control** -> **Dashboard** -> **Metode 2** -> **Permanent URL (OAuth)**:
   - Isi **Permanent Tunnel URL** dengan URL Vercel tadi (tanpa `/mcp`, contoh: `https://andra-mcp-proxy.vercel.app`).
   - Pastikan **Sync Secret** sama dengan `SYNC_SECRET` di Vercel.
   - Pastikan **Auto-sync URL Cloudflare ke Proxy** dalam posisi **ON**.
   - Tekan **Start Tunnel**.
3. Tunggu hingga badge berubah menjadi **`Aktif (OAuth Ready)`**.

### 7. Daftarkan ke AI Client (Cukup Sekali)
Gunakan URL endpoint MCP permanen:
```text
https://<domain-vercel-kamu>/mcp
```
Daftarkan di ChatGPT / Claude / Gemini -> setujui halaman **OAuth** sekali. Saat HP restart dan URL `trycloudflare.com` berubah, cukup tekan **Start Tunnel** lagi — AI client tetap tersambung tanpa login ulang.

---

## Verifikasi & Troubleshooting

- **Cek status upstream**:
  Buka `https://<domain-vercel>/health` -> harus mengembalikan `{ "ok": true, "hasUpstream": true, "updatedAt": "..." }`.
- **Cek metadata OAuth**:
  Buka `https://<domain-vercel>/.well-known/oauth-authorization-server` -> `issuer`, `authorization_endpoint`, dan `token_endpoint` harus memakai domain Vercel, bukan `trycloudflare.com`.
- **Error `401 Unauthorized`**: nilai `Sync Secret` di app berbeda dengan `SYNC_SECRET` di Vercel (atau lupa **Redeploy** setelah menambah env var).
- **Error `503 tunnel_offline`**: HP belum pernah menyinkronkan URL — tekan **Start Tunnel** atau **Coba Sync** di Andra Control.
- **Error `502 upstream_unreachable`**: `cloudflared` di Termux mati atau server Andra Control sedang off. Pastikan keduanya aktif.
- **Ingin pindah hosting / domain proxy baru?** Cukup deploy ulang ke project Vercel lain, ubah isi kolom **Permanent Tunnel URL** di app, lalu tekan **Simpan & Sinkronkan**.
