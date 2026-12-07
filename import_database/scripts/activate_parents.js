#!/usr/bin/env node
'use strict';

/**
 * Membuat password sementara untuk akun parent hasil import yang memakai
 * email turunan @bontoulu.com dan belum pernah login.
 *
 * Alur aman:
 * 1. Default dry-run; tidak ada perubahan data.
 * 2. `--confirm` membuat password acak per akun lewat Auth Admin API.
 * 3. Password hanya ditulis ke reports/ (gitignored), tidak pernah ke layar.
 * 4. Marker applied mencegah password direset ulang tanpa `--force`.
 *
 * Contoh:
 *   node scripts/activate_parents.js
 *   node scripts/activate_parents.js --confirm
 *   node scripts/activate_parents.js --confirm --force
 */

const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');
const { createClient } = require('@supabase/supabase-js');

const { maskEmail } = require('../lib/validation');

const ROOT = path.resolve(__dirname, '..');
const REPORTS = path.join(ROOT, 'reports');
const ENV_FILE = path.join(ROOT, '.env.production');
const EXPECTED_REF = 'zkxrfgbospnavtodhsjv';
const DEFAULT_SINCE = '2026-12-06';
const PASSWORD_LENGTH = 14;
const UPPER = 'ABCDEFGHJKLMNPQRSTUVWXYZ';
const LOWER = 'abcdefghijkmnopqrstuvwxyz';
const DIGIT = '23456789';
const ALL = UPPER + LOWER + DIGIT;

const HELP = `Penggunaan:
  node scripts/activate_parents.js [opsi]

Opsi:
  --confirm          Buat password sementara (tanpa ini hanya dry-run)
  --force            Izinkan reset untuk akun yang sudah pernah diaktivasi
  --since=YYYY-MM-DD Batas tanggal pembuatan profil (default ${DEFAULT_SINCE})
  --help             Tampilkan bantuan

Tanpa --confirm script hanya menulis pratinjau dan laporan.
Password sementara hanya ditulis ke reports/ yang gitignored.`;

function parseArgs(argv) {
  const args = {
    confirm: false,
    force: false,
    help: false,
    since: DEFAULT_SINCE,
  };

  for (const arg of argv) {
    if (arg === '--confirm') {
      args.confirm = true;
    } else if (arg === '--force') {
      args.force = true;
    } else if (arg === '--help' || arg === '-h') {
      args.help = true;
    } else if (arg.startsWith('--since=')) {
      args.since = arg.slice('--since='.length);
    } else {
      throw new Error(`Argumen tidak dikenal: ${arg}`);
    }
  }

  if (!/^\d{4}-\d{2}-\d{2}$/.test(args.since) || Number.isNaN(Date.parse(args.since))) {
    throw new Error('--since harus berupa tanggal YYYY-MM-DD');
  }

  return args;
}

function loadProductionEnv() {
  if (!fs.existsSync(ENV_FILE)) {
    throw new Error('.env.production tidak ditemukan');
  }

  const env = dotenv.parse(fs.readFileSync(ENV_FILE));
  for (const key of ['SUPABASE_URL', 'SUPABASE_SERVICE_ROLE_KEY', 'SUPABASE_DB_URL']) {
    if (!env[key]) {
      throw new Error(`${key} tidak ditemukan di .env.production`);
    }
  }

  const supabaseUrl = new URL(env.SUPABASE_URL);
  if (supabaseUrl.hostname !== `${EXPECTED_REF}.supabase.co`) {
    throw new Error('.env.production bukan project production');
  }

  const dbUrl = new URL(env.SUPABASE_DB_URL);
  if (dbUrl.username !== `postgres.${EXPECTED_REF}`) {
    throw new Error('SUPABASE_DB_URL bukan koneksi production');
  }

  return {
    supabaseUrl: env.SUPABASE_URL,
    serviceRoleKey: env.SUPABASE_SERVICE_ROLE_KEY,
    dbUrl: env.SUPABASE_DB_URL,
  };
}

function stamp() {
  return new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
}

function randomChar(chars) {
  return chars[crypto.randomInt(chars.length)];
}

function generatePassword(length = PASSWORD_LENGTH) {
  const chars = [randomChar(UPPER), randomChar(LOWER), randomChar(DIGIT)];
  while (chars.length < length) {
    chars.push(randomChar(ALL));
  }

  for (let i = chars.length - 1; i > 0; i -= 1) {
    const j = crypto.randomInt(i + 1);
    [chars[i], chars[j]] = [chars[j], chars[i]];
  }

  return chars.join('');
}

function loginName(email) {
  const at = email.indexOf('@');
  const local = email.slice(0, at);
  const domain = email.slice(at + 1).toLowerCase();
  return domain === 'bontoulu.com' ? local : email;
}

function csvCell(value) {
  const text = String(value ?? '');
  return /[",\r\n]/.test(text)
    ? `"${text.replace(/"/g, '""')}"`
    : text;
}

function writeCsv(file, header, rows) {
  const lines = [
    header.map(csvCell).join(','),
    ...rows.map((row) => row.map(csvCell).join(',')),
  ];
  fs.mkdirSync(path.dirname(file), { recursive: true });
  fs.writeFileSync(file, `${lines.join('\n')}\n`, {
    encoding: 'utf8',
    mode: 0o600,
  });
}

function readAppliedUserIds() {
  const ids = new Set();
  if (!fs.existsSync(REPORTS)) {
    return ids;
  }

  for (const file of fs.readdirSync(REPORTS)) {
    if (!file.startsWith('parent-activation-') || !file.endsWith('-applied.json')) {
      continue;
    }
    try {
      const data = JSON.parse(fs.readFileSync(path.join(REPORTS, file), 'utf8'));
      for (const id of data.userIds || []) {
        ids.add(id);
      }
    } catch {
      // Marker rusak diabaikan; file kredensial tetap menjadi catatan utama.
    }
  }

  return ids;
}

function delay(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

async function loadTargets(dbUrl, since, appliedIds) {
  const client = new Client({
    application_name: 'smartgrowth-activate-parents',
    connectionString: dbUrl,
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });

  await client.connect();
  try {
    const result = await client.query(`
      select
        u.id_users,
        u.name,
        u.email,
        u.created_at,
        a.email as auth_email,
        a.last_sign_in_at,
        (
          select count(*)::int
          from public.children c
          where c.users_id = u.id_users
        ) as children_count
      from public.users u
      join auth.users a on a.id = u.id_users
      where u.created_at >= $1
        and u.role = 'Parent'
        and u.is_example_email = true
        and lower(u.email) like '%@bontoulu.com'
        and a.last_sign_in_at is null
        and a.email_confirmed_at is not null
      order by u.name
    `, [since]);

    return result.rows.map((row) => ({
      id: row.id_users,
      name: row.name,
      email: row.email,
      login: loginName(row.email),
      childrenCount: row.children_count,
      alreadyApplied: appliedIds.has(row.id_users),
    }));
  } finally {
    await client.end();
  }
}

async function validateAdminApi(supabase) {
  const { error } = await supabase.auth.admin.listUsers({ page: 1, perPage: 1 });
  if (error) {
    throw new Error(`Auth Admin API menolak service role: ${error.message}`);
  }
}

function writeReport({
  args,
  targets,
  pending,
  results,
  failures,
  previewFile,
  credentialsFile,
  markerFile,
}) {
  const reportStamp = stamp();
  const reportPath = path.join(REPORTS, `parent-activation-${reportStamp}.md`);
  const status = args.confirm
    ? failures.length === 0 ? 'PASS' : 'PARTIAL'
    : 'DRY-RUN';

  const lines = [];
  lines.push('# Aktivasi Akun Parent');
  lines.push('');
  lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
  lines.push(`- **Mode:** ${args.confirm ? 'LIVE' : 'DRY-RUN'}`);
  lines.push(`- **Status:** ${status}`);
  lines.push(`- **Sejak:** ${args.since}`);
  lines.push(`- **Target:** ${targets.length}`);
  lines.push(`- **Siap diproses:** ${pending.length}`);
  lines.push(`- **Sudah pernah diaktivasi:** ${targets.filter((item) => item.alreadyApplied).length}`);
  lines.push('');
  if (args.confirm) {
    lines.push('## Hasil');
    lines.push('');
    lines.push(`- Password sementara dibuat: ${results.length}`);
    lines.push(`- Gagal: ${failures.length}`);
    lines.push('');
    if (failures.length > 0) {
      lines.push('## Kegagalan');
      lines.push('');
      for (const failure of failures) {
        lines.push(`- ${failure.login}: ${failure.message}`);
      }
      lines.push('');
    }
  }
  lines.push('## Berkas');
  lines.push('');
  if (previewFile) lines.push(`- Pratinjau: \`${path.relative(ROOT, previewFile)}\``);
  if (credentialsFile) lines.push(`- Kredensial: \`${path.relative(ROOT, credentialsFile)}\``);
  if (markerFile) lines.push(`- Marker: \`${path.relative(ROOT, markerFile)}\``);
  lines.push('');
  lines.push('## Catatan');
  lines.push('');
  lines.push('- File kredensial berisi password sementara dalam teks biasa dan');
  lines.push('  berada di folder gitignored. Jangan commit atau kirim ke grup umum.');
  lines.push('- Bagikan per akun melalui kader/WhatsApp, lalu hapus file setelah');
  lines.push('  distribusi selesai.');
  lines.push('- Minta parent mengganti password lewat menu Profile, lalu Ubah');
  lines.push('  Password pada aplikasi setelah login pertama.');
  lines.push('- Jalankan ulang tanpa `--force` tidak akan mereset akun yang sudah');
  lines.push('  tercatat di marker.');
  lines.push('');

  fs.mkdirSync(REPORTS, { recursive: true });
  fs.writeFileSync(reportPath, `${lines.join('\n')}\n`, 'utf8');
  return reportPath;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    console.log(HELP);
    return;
  }

  const env = loadProductionEnv();
  const appliedIds = readAppliedUserIds();
  const targets = await loadTargets(env.dbUrl, args.since, appliedIds);
  const pending = targets.filter((item) => args.force || !item.alreadyApplied);

  const supabase = createClient(env.supabaseUrl, env.serviceRoleKey, {
    auth: {
      autoRefreshToken: false,
      persistSession: false,
    },
  });
  await validateAdminApi(supabase);

  const reportStamp = stamp();
  const previewFile = path.join(
    REPORTS,
    `parent-activation-${reportStamp}-preview.csv`
  );
  writeCsv(
    previewFile,
    ['nama', 'username', 'jumlah_anak', 'status'],
    targets.map((item) => [
      item.name,
      item.login,
      item.childrenCount,
      item.alreadyApplied ? 'sudah_diaktivasi' : 'siap',
    ])
  );

  if (!args.confirm) {
    const reportPath = writeReport({
      args,
      targets,
      pending,
      results: [],
      failures: [],
      previewFile,
    });
    console.log('Mode: DRY-RUN (tidak mengubah data)');
    console.log(`Target parent: ${targets.length}`);
    console.log(`Siap aktivasi: ${pending.length}`);
    console.log(`Sudah pernah diaktivasi: ${targets.length - pending.length}`);
    console.log(`Pratinjau: ${previewFile}`);
    console.log(`Laporan: ${reportPath}`);
    console.log('Jalankan dengan --confirm untuk membuat password sementara.');
    return;
  }

  const results = [];
  const failures = [];

  for (const target of pending) {
    const password = generatePassword();
    try {
      const { error } = await supabase.auth.admin.updateUserById(
        target.id,
        { password }
      );
      if (error) {
        throw error;
      }
      results.push({ ...target, password });
    } catch (error) {
      failures.push({
        login: target.login,
        email: maskEmail(target.email),
        message: error.message,
      });
    }
    await delay(150);
  }

  let credentialsFile = null;
  let markerFile = null;

  if (results.length > 0) {
    credentialsFile = path.join(
      REPORTS,
      `parent-activation-${reportStamp}-credentials.csv`
    );
    writeCsv(
      credentialsFile,
      ['nama', 'username', 'password_sementara', 'jumlah_anak'],
      results.map((item) => [
        item.name,
        item.login,
        item.password,
        item.childrenCount,
      ])
    );

    markerFile = path.join(
      REPORTS,
      `parent-activation-${reportStamp}-applied.json`
    );
    fs.writeFileSync(markerFile, JSON.stringify({
      appliedAt: new Date().toISOString(),
      since: args.since,
      force: args.force,
      userIds: results.map((item) => item.id),
    }, null, 2), 'utf8');
  }

  const reportPath = writeReport({
    args,
    targets,
    pending,
    results,
    failures,
    previewFile,
    credentialsFile,
    markerFile,
  });

  console.log(`Password sementara dibuat: ${results.length}`);
  console.log(`Gagal: ${failures.length}`);
  if (credentialsFile) {
    console.log(`Kredensial: ${credentialsFile}`);
  }
  console.log(`Laporan: ${reportPath}`);
  if (failures.length > 0) {
    console.log('Periksa bagian Kegagalan di laporan.');
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
