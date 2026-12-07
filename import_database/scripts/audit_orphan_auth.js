#!/usr/bin/env node
'use strict';

/**
 * Audit read-only akun auth.users yang tidak memiliki profil public.users.
 *
 * Script ini tidak menghapus atau mengubah data. Laporan menyamarkan email
 * dan hanya menyimpan domain, tanggal, serta status login. Gunakan laporan
 * ini untuk memutuskan akun mana yang aman dihapus bersama pemilik data.
 *
 * Contoh:
 *   node scripts/audit_orphan_auth.js
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const { maskEmail } = require('../lib/validation');

const ROOT = path.resolve(__dirname, '..');
const REPORTS = path.join(ROOT, 'reports');
const ENV_FILE = path.join(ROOT, '.env.production');
const EXPECTED_REF = 'zkxrfgbospnavtodhsjv';

function loadDatabaseUrl() {
  if (!fs.existsSync(ENV_FILE)) {
    throw new Error('.env.production tidak ditemukan');
  }

  const env = dotenv.parse(fs.readFileSync(ENV_FILE));
  if (!env.SUPABASE_DB_URL) {
    throw new Error('SUPABASE_DB_URL tidak ditemukan di .env.production');
  }

  const url = new URL(env.SUPABASE_DB_URL);
  if (url.username !== `postgres.${EXPECTED_REF}`) {
    throw new Error('.env.production bukan koneksi production');
  }
  return env.SUPABASE_DB_URL;
}

function stamp() {
  return new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
}

function formatDate(value) {
  if (!value) return '-';
  return new Date(value).toISOString().slice(0, 10);
}

function summarizeByDomain(rows) {
  const summary = new Map();
  for (const row of rows) {
    const domain = row.email.split('@')[1] || '-';
    const item = summary.get(domain) || { count: 0, loggedIn: 0 };
    item.count += 1;
    if (row.last_sign_in_at) item.loggedIn += 1;
    summary.set(domain, item);
  }
  return [...summary.entries()].sort((a, b) => b[1].count - a[1].count);
}

async function main() {
  const client = new Client({
    application_name: 'smartgrowth-audit-orphan-auth',
    connectionString: loadDatabaseUrl(),
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });

  await client.connect();
  try {
    const result = await client.query(`
      select
        u.id,
        u.email,
        u.created_at,
        u.last_sign_in_at,
        u.email_confirmed_at,
        u.banned_until
      from auth.users u
      where not exists (
        select 1 from public.users p where p.id_users = u.id
      )
      order by u.created_at, u.email
    `);

    const rows = result.rows;
    const domains = summarizeByDomain(rows);
    const reportStamp = stamp();
    const reportPath = path.join(REPORTS, `orphan-auth-${reportStamp}.md`);

    const lines = [];
    lines.push('# Audit Auth Tanpa Profil');
    lines.push('');
    lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
    lines.push('- **Mode:** read-only, tanpa perubahan data');
    lines.push(`- **Total auth tanpa profil:** ${rows.length}`);
    lines.push('');
    lines.push('## Ringkasan Domain');
    lines.push('');
    lines.push('| Domain | Jumlah | Pernah login |');
    lines.push('|---|---:|---:|');
    for (const [domain, item] of domains) {
      lines.push(`| ${domain} | ${item.count} | ${item.loggedIn} |`);
    }
    lines.push('');
    lines.push('## Rincian');
    lines.push('');
    lines.push('| Email (masked) | Dibuat | Login terakhir | Confirmed | Banned |');
    lines.push('|---|---|---|---|---|');
    for (const row of rows) {
      lines.push([
        `| ${maskEmail(row.email)}`,
        formatDate(row.created_at),
        formatDate(row.last_sign_in_at),
        row.email_confirmed_at ? 'ya' : 'tidak',
        `${row.banned_until && new Date(row.banned_until) > new Date() ? 'ya' : 'tidak'} |`,
      ].join(' | '));
    }
    lines.push('');
    lines.push('## Catatan');
    lines.push('');
    lines.push('- Laporan ini menyamarkan email. Untuk identifikasi penuh, buka');
    lines.push('  Supabase Dashboard > Authentication > Users.');
    lines.push('- Jangan menghapus akun sebelum pemilik data memutuskan. Akun');
    lines.push('  `@example.com` yang tidak pernah login kemungkinan akun uji, tetapi');
    lines.push('  akun `@gmail.com` yang pernah login bisa milik pengguna nyata.');
    lines.push('- Script ini tidak melakukan penghapusan.');
    lines.push('');

    fs.mkdirSync(REPORTS, { recursive: true });
    fs.writeFileSync(reportPath, `${lines.join('\n')}\n`, 'utf8');

    console.log(`Snapshot: ${rows.length} auth tanpa profil`);
    for (const [domain, item] of domains) {
      console.log(`- ${domain}: ${item.count} akun, ${item.loggedIn} pernah login`);
    }
    console.log(`Laporan: ${reportPath}`);
  } finally {
    await client.end();
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
