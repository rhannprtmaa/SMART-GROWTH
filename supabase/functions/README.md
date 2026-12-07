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
npx supabase functions deploy create-parent --project-ref pghgmwprzlqmtfysoomf
```

Deploy production setelah staging lulus:

```text
npx supabase functions deploy create-parent --project-ref zkxrfgbospnavtodhsjv
```

Supabase menyediakan `SUPABASE_URL`, `SUPABASE_ANON_KEY`, dan
`SUPABASE_SERVICE_ROLE_KEY` sebagai environment function. Jangan menaruh
service role key di source, APK, atau log.
