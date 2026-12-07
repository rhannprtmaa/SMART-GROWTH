import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

type CreateParentBody = {
  name?: unknown;
  father_name?: unknown;
  nik?: unknown;
  kk?: unknown;
  email?: unknown;
  password?: unknown;
  phone?: unknown;
  address?: unknown;
};

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

function requiredText(value: unknown): string {
  return typeof value === "string" ? value.trim() : "";
}

function optionalText(value: unknown): string | null {
  const text = requiredText(value);
  return text.length > 0 ? text : null;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") {
    return new Response("ok", { headers: corsHeaders });
  }
  if (req.method !== "POST") {
    return json({ error: "Metode tidak diizinkan" }, 405);
  }

  const authHeader = req.headers.get("Authorization");
  if (!authHeader?.startsWith("Bearer ")) {
    return json({ error: "Sesi login tidak valid" }, 401);
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  // Project baru menyediakan SUPABASE_PUBLISHABLE_KEY, project lama
  // menyediakan SUPABASE_ANON_KEY. Keduanya sama-sama aman untuk klien.
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY") ??
    Deno.env.get("SUPABASE_PUBLISHABLE_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!supabaseUrl || !anonKey || !serviceRoleKey) {
    return json({ error: "Konfigurasi server tidak lengkap" }, 500);
  }

  const jwt = authHeader.slice("Bearer ".length);
  const userClient = createClient(supabaseUrl, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  let callerId: string;
  try {
    const { data, error } = await userClient.auth.getUser(jwt);
    if (error || !data.user) {
      return json({ error: "Sesi login tidak valid" }, 401);
    }
    callerId = data.user.id;
  } catch {
    return json({ error: "Sesi login tidak valid" }, 401);
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  const { data: caller, error: callerError } = await admin
    .from("users")
    .select("role")
    .eq("id_users", callerId)
    .maybeSingle();

  if (callerError) {
    console.error("create-parent: gagal membaca role", callerError.code);
    return json({ error: "Gagal memeriksa akses" }, 500);
  }
  if (!caller || caller.role !== "Admin") {
    return json({ error: "Anda tidak memiliki akses untuk tindakan ini" }, 403);
  }

  let body: CreateParentBody;
  try {
    body = await req.json();
  } catch {
    return json({ error: "Format data tidak valid" }, 400);
  }

  const name = requiredText(body.name);
  const email = requiredText(body.email).toLowerCase();
  const password = requiredText(body.password);
  const nik = requiredText(body.nik);
  const phone = requiredText(body.phone);
  const address = requiredText(body.address);
  const fatherName = optionalText(body.father_name);
  const kk = optionalText(body.kk);

  if (!name || !email || !password || !nik || !phone || !address) {
    return json({ error: "Semua data user wajib diisi" }, 400);
  }
  if (password.length < 6) {
    return json({ error: "Password minimal 6 karakter" }, 400);
  }
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    return json({ error: "Format email tidak valid" }, 400);
  }

  const { data: created, error: createError } = await admin.auth.admin.createUser({
    email,
    password,
    email_confirm: true,
    user_metadata: { must_change_password: true },
  });

  if (createError || !created.user) {
    const message = (createError?.message ?? "").toLowerCase();
    if (
      message.includes("already") ||
      message.includes("registered") ||
      createError?.code === "email_exists"
    ) {
      return json({ error: "Email sudah terdaftar" }, 409);
    }
    console.error("create-parent: gagal membuat auth user", createError?.code);
    return json({ error: "Gagal membuat akun. Silakan coba lagi." }, 500);
  }

  const { error: profileError } = await admin.from("users").insert({
    id_users: created.user.id,
    name,
    father_name: fatherName,
    nik,
    kk,
    email,
    phone,
    address,
    role: "Parent",
    is_example_email: false,
    is_whitout_nik: false,
  });

  if (profileError) {
    console.error("create-parent: gagal menyimpan profil", profileError.code);
    await admin.auth.admin.deleteUser(created.user.id);
    return json({ error: "Gagal menyimpan profil. Silakan coba lagi." }, 500);
  }

  return json({ id: created.user.id, email }, 201);
});
