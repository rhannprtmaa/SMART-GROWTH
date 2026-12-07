# Baseline Screenshot UI

Folder ini menyimpan bukti visual sebelum dan sesudah perbaikan UI/UX.

## Struktur

```
docs/ui-baseline/
  before/
    login.png
    register.png
    home_parent.png
    home_kader.png
    attendance_parent.png
    attendance_kader.png
    profile_anak.png
    history.png
  after/
    login.png
    ...
```

## Aturan

- Satu nama file untuk satu layar; gunakan `snake_case`.
- Ambil screenshot pada ukuran perangkat/emulator yang sama untuk before/after.
- Jangan menyimpan screenshot yang memuat password, token, NIK lengkap, atau
  data pribadi sensitif. Samarkan bila perlu.
- Sebutkan nama perangkat/emulator dan versi Android di laporan task.
- Simpan hanya PNG/JPEG; jangan commit file mentah berukuran besar.

## Perintah

```powershell
adb devices
adb exec-out screencap -p > docs\ui-baseline\before\login.png
```

Jika memakai emulator:

```powershell
emulator -list-avds
emulator -avd <nama-avd>
```

## Status

- Baseline screenshot belum dibuat karena emulator/perangkat belum tersedia
  saat handoff (7 Desember 2026).
