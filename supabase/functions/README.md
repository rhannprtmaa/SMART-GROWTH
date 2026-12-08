# Supabase Edge Functions

## create-parent

Membuat akun Parent dari aplikasi Kader tanpa memakai backend Cloud Run lama.

Keamanan:

- Function hanya menerima `POST`.
- JWT pemanggil diverifikasi lewat `auth.getUser()`.
- Role dibaca ulang dari `public.users`; hanya `Admin` (Kader) yang boleh.
- Service role hanya dipakai di server, tidak pernah dikirim ke APK.
- Auth user baru langsung dikonfirmasi dan diberi metadata
  `must_change_password=true`.
- Jika insert profil `public.users` gagal, auth user baru dihapus kembali.

Deploy staging:

```text
npx --yes supabase@latest functions deploy create-parent --remote=pghgmwprzlqmtfysoomf --use-api
```

Deploy production setelah staging lulus:

```text
npx --yes supabase@latest functions deploy create-parent --remote=zkxrfgbospnavtodhsjv --use-api
```

Catatan:

- `--use-api` membundel function di server Supabase, jadi tidak perlu Docker di komputer.
- Flag lama `--project-ref` sudah deprecated; gunakan `--remote=<ref>`.
- Function aktif dengan `verify_jwt=true`; JWT tetap diverifikasi di dalam function.

Supabase menyediakan `SUPABASE_URL`, `SUPABASE_ANON_KEY`, dan
`SUPABASE_SERVICE_ROLE_KEY` sebagai environment function. Jangan menaruh
service role key di source, APK, atau log.
