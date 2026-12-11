# Release Checklist — Smart Growth 1.2 (versionCode 3)

Status per 2026-12-08. Semua uji tulis hanya di staging; production read-only
kecuali aktivasi/operasi resmi yang sudah disetujui.

## 1. Status saat ini

| Item | Status |
|---|---|
| `versionName = "1.2"` | ✅ sudah |
| `versionCode = 3` | ✅ sudah |
| Konfigurasi signing dari `keystore.properties` / env | ✅ sudah disiapkan |
| File keystore release | ⏳ belum ada / menunggu keputusan pemilik |
| Build AAB bertanda tangan | ⏳ menunggu keystore |
| Uji release build di perangkat | ⏳ belum |
| Runbook kader | ⏳ belum final |
| Kontak bantuan | ⏳ belum final |
| BL-01 RLS tabel resep | ⏳ wajib selesai sebelum rilis publik |
| 23 auth user tanpa profil | ⏳ menunggu keputusan pemilik data |

## 2. Keputusan signing

Pilih salah satu:

1. **Belum pernah dipublikasikan / belum punya key** — buat keystore baru.
2. **Sudah pernah dipublikasikan** — wajib memakai upload key yang sama.
   Jangan membuat key baru; Play Console akan menolak update.
3. **Play App Signing sudah aktif** — gunakan upload key yang terdaftar.

Jika tidak yakin, cek Play Console → App integrity → App signing sebelum
membuat keystore apa pun.

## 3. Membuat keystore (hanya jika memang belum ada)

Jalankan dari root project. Perintah akan meminta password secara interaktif;
jangan menuliskan password di chat atau commit.

```powershell
New-Item -ItemType Directory -Force release
keytool -genkeypair -v `
  -keystore release/smartgrowth-release.jks `
  -alias smartgrowth `
  -keyalg RSA -keysize 4096 -validity 10000
```

Lalu:

```powershell
Copy-Item keystore.properties.example keystore.properties
```

Isi `keystore.properties` dengan password yang tadi dipakai. File ini sudah
gitignored.

Backup wajib:

- file `release/smartgrowth-release.jks`
- isi `keystore.properties`
- dua salinan offline (flashdisk/cloud pribadi), bukan repo

Kehilangan upload key bisa membuat aplikasi tidak bisa di-update.

## 4. Build release

```powershell
.\gradlew.bat clean compileDebugKotlin testDebugUnitTest
.\gradlew.bat bundleRelease
.\gradlew.bat assembleRelease
```

Output:

```text
app/build/outputs/bundle/release/app-release.aab
app/build/outputs/apk/release/app-release.apk
```

Tanpa `keystore.properties`, build tetap jalan tetapi **tidak bertanda tangan**
dan tidak bisa dipakai untuk distribusi.

## 5. Verifikasi signature

```powershell
$buildTools = Get-ChildItem "$env:LOCALAPPDATA\Android\Sdk\build-tools" |
  Sort-Object Name -Descending | Select-Object -First 1
& "$($buildTools.FullName)\apksigner.bat" verify --print-certs `
  app\build\outputs\apk\release\app-release.apk
```

Yang harus terlihat:

- `Verifies`
- jumlah signer = 1
- certificate DN sesuai key release
- bukan `Android Debug` dan bukan CN=Android Debug

## 6. Uji release build di perangkat

Pasang APK release (bukan debug) di perangkat fisik:

```powershell
adb install -r app\build\outputs\apk\release\app-release.apk
```

Jalankan checklist `docs/QA-CHECKLIST.md`. Minimal:

- login Kader dengan email lengkap,
- buka/ubah/tutup/buka ulang tanggal Posyandu,
- Parent tambah anak, Kader validasi,
- daftar hadir dua anak,
- pengukuran pada tanggal pelaksanaan,
- edit profil Parent,
- Kader buat akun Parent baru + login pertama + ganti password,
- pesan error saat offline/token invalid aman.

Cek log release:

```powershell
adb logcat -c
# jalankan alur
adb logcat -d | Select-String "password|Authorization|service_role|BODY"
```

Tidak boleh ada password, token, atau service role key di log.

## 7. Distribusi

### Opsi A — Play Console (disarankan)

1. Upload `app-release.aab` ke internal testing.
2. Pastikan versionCode 3 lebih besar dari versi yang sudah ada.
3. Isi release notes:
   - perbaikan alur tanggal Posyandu,
   - pendaftaran anak oleh Parent,
   - validasi anak oleh Kader,
   - pembuatan akun Parent oleh Kader,
   - perbaikan edit profil.
4. Uji internal testing dengan akun staging/real sesuai kebijakan.
5. Promosikan ke closed/production setelah QA lulus.

### Opsi B — distribusi APK langsung

- Gunakan `app-release.apk` yang sudah terverifikasi.
- Bagikan hanya ke perangkat uji/Kader terbatas.
- Catat versi dan tanggal distribusi.

## 8. Runbook dan dukungan

- Finalkan `docs/RUNBOOK-KADER.md`.
- Isi kontak bantuan (nama/WhatsApp/email) yang benar.
- Pastikan Kader tahu:
  - email login harus lengkap,
  - tanggal yang sudah punya daftar hadir tidak bisa diubah,
  - pengukuran hanya pada hari pelaksanaan,
  - akun Parent baru wajib ganti password saat login pertama.

## 9. Sebelum publik

- [ ] BL-01 RLS tabel resep selesai.
- [ ] 23 auth user tanpa profil diputuskan.
- [ ] Tidak ada kredensial di repo/commit/log.
- [ ] `keystore.properties` dan `*.jks` tidak masuk Git.
- [ ] Backup keystore diuji bisa dibuka.
- [ ] Release build diuji di perangkat fisik.
- [ ] QA checklist lulus.
- [ ] Runbook dan kontak final.
- [ ] Rollback plan jelas (APK/AAB sebelumnya + redeploy function sebelumnya).

## 10. Rollback

- Hentikan rollout di Play Console jika ada crash/regresi.
- Pasang APK versi sebelumnya di perangkat uji.
- Jika masalah di Edge Function, deploy ulang commit sebelumnya:

```powershell
git checkout <commit-stabil>
npx --yes supabase@latest functions deploy create-parent --remote=zkxrfgbospnavtodhsjv --use-api
```

- Database tidak diubah oleh rilis ini; tidak perlu rollback migrasi.
