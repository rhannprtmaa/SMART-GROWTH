#!/usr/bin/env node
'use strict';

/**
 * Verifikasi read-only status aktivasi 23 parent baru:
 * jumlah target, flag must_change_password, dan status pernah login.
 *
 * Contoh:
 *   node scripts/verify_parent_activation.js
 *   node scripts/verify_parent_activation.js --expect-flagged=23 --expect-logged-in=0
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const ROOT = path.resolve(__dirname, '..');
const REPORTS = path.join(ROOT, 'reports');
const ENV_FILE = path.join(ROOT, '.env.production');
const EXPECTED_REF = 'zkxrfgbospnavtodhsjv';
const DEFAULT_SINCE = '2026-12-06';

const HELP = `Penggunaan:
  node scripts/verify_parent_activation.js [opsi]

Opsi:
  --since=YYYY-MM-DD        Batas tanggal pembuatan profil (default ${DEFAULT_SINCE})
  --expect-total=N          Gagal bila jumlah target bukan N
  --expect-flagged=N        Gagal bila akun berflag bukan N
  --expect-logged-in=N      Gagal bila akun yang pernah login bukan N
  --expect-flagged-outside=N Gagal bila akun di luar target berflag bukan N
  --help                    Tampilkan bantuan

Script ini hanya membaca database production.`;

function parseArgs(argv) {
  const args = {
    since: DEFAULT_SINCE,
    expectTotal: null,
    expectFlagged: null,
    expectLoggedIn: null,
    expectFlaggedOutside: null,
  };

  for (const arg of argv) {
    if (arg === '--help' || arg === '-h') {
      args.help = true;
    } else if (arg.startsWith('--since=')) {
      args.since = arg.slice('--since='.length);
    } else if (arg.startsWith('--expect-total=')) {
      args.expectTotal = Number(arg.slice('--expect-total='.length));
    } else if (arg.startsWith('--expect-flagged=')) {
      args.expectFlagged = Number(arg.slice('--expect-flagged='.length));
    } else if (arg.startsWith('--expect-logged-in=')) {
      args.expectLoggedIn = Number(arg.slice('--expect-logged-in='.length));
    } else if (arg.startsWith('--expect-flagged-outside=')) {
      args.expectFlaggedOutside =
        Number(arg.slice('--expect-flagged-outside='.length));
    } else {
      throw new Error(`Argumen tidak dikenal: ${arg}`);
    }
  }

  if (!/^\d{4}-\d{2}-\d{2}$/.test(args.since) || Number.isNaN(Date.parse(args.since))) {
    throw new Error('--since harus berupa tanggal YYYY-MM-DD');
  }

  for (const key of [
    'expectTotal',
    'expectFlagged',
    'expectLoggedIn',
    'expectFlaggedOutside',
  ]) {
    if (args[key] != null && (!Number.isInteger(args[key]) || args[key] < 0)) {
      throw new Error(`--${key} harus berupa bilangan bulat >= 0`);
    }
  }

  return args;
}

function loadProductionEnv() {
  if (!fs.existsSync(ENV_FILE)) {
    throw new Error('.env.production tidak ditemukan');
  }

  const env = dotenv.parse(fs.readFileSync(ENV_FILE));
  if (!env.SUPABASE_DB_URL) {
    throw new Error('SUPABASE_DB_URL tidak ditemukan di .env.production');
  }

  const dbUrl = new URL(env.SUPABASE_DB_URL);
  if (dbUrl.username !== `postgres.${EXPECTED_REF}`) {
    throw new Error('SUPABASE_DB_URL bukan koneksi production');
  }

  return env.SUPABASE_DB_URL;
}

function stamp() {
  return new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
}

async function loadStatus(dbUrl, since) {
  const client = new Client({
    application_name: 'smartgrowth-verify-parent-activation',
    connectionString: dbUrl,
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });

  await client.connect();
  try {
    const result = await client.query(`
      with targets as (
        select u.id_users
        from public.users u
        where u.created_at >= $1
          and u.role = 'Parent'
          and u.is_example_email = true
          and lower(u.email) like '%@bontoulu.com'
      )
      select
        (select count(*) from targets)::int as total,
        (
          select count(*)
          from auth.users a
          join targets t on t.id_users = a.id
          where a.raw_user_meta_data->>'must_change_password' = 'true'
        )::int as flagged,
        (
          select count(*)
          from auth.users a
          join targets t on t.id_users = a.id
          where a.last_sign_in_at is not null
        )::int as logged_in,
        (
          select count(*)
          from auth.users a
          join targets t on t.id_users = a.id
          where a.last_sign_in_at is null
        )::int as never_logged_in,
        (
          select count(*)
          from auth.users a
          where a.raw_user_meta_data->>'must_change_password' = 'true'
            and not exists (
              select 1 from targets t where t.id_users = a.id
            )
        )::int as flagged_outside
    `, [since]);

    return result.rows[0];
  } finally {
    await client.end();
  }
}

function writeReport({ args, status, failures }) {
  const reportPath = path.join(
    REPORTS,
    `parent-activation-verify-${stamp()}.md`
  );

  const lines = [];
  lines.push('# Verifikasi Aktivasi Parent');
  lines.push('');
  lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
  lines.push(`- **Status:** ${failures.length === 0 ? 'PASS' : 'FAIL'}`);
  lines.push(`- **Sejak:** ${args.since}`);
  lines.push('');
  lines.push('| Metrik | Nilai |');
  lines.push('|---|---:|');
  lines.push(`| Target parent | ${status.total} |`);
  lines.push(`| Flag \`must_change_password\` | ${status.flagged} |`);
  lines.push(`| Pernah login | ${status.logged_in} |`);
  lines.push(`| Belum pernah login | ${status.never_logged_in} |`);
  lines.push(`| Flag di luar target | ${status.flagged_outside} |`);
  lines.push('');
  if (failures.length > 0) {
    lines.push('## Kegagalan');
    lines.push('');
    for (const failure of failures) {
      lines.push(`- ${failure}`);
    }
    lines.push('');
  }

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

  const dbUrl = loadProductionEnv();
  const status = await loadStatus(dbUrl, args.since);

  const checks = [
    ['total target', status.total, args.expectTotal],
    ['flag must_change_password', status.flagged, args.expectFlagged],
    ['pernah login', status.logged_in, args.expectLoggedIn],
    ['flag di luar target', status.flagged_outside, args.expectFlaggedOutside],
  ];

  const failures = [];
  for (const [label, actual, expected] of checks) {
    if (expected == null) {
      console.log(`${label} = ${actual}`);
    } else if (actual === expected) {
      console.log(`PASS ${label} = ${actual}`);
    } else {
      console.log(`FAIL ${label} = ${actual}, expected ${expected}`);
      failures.push(`${label}: ${actual}, expected ${expected}`);
    }
  }

  const reportPath = writeReport({ args, status, failures });
  console.log(`Laporan: ${reportPath}`);

  if (failures.length > 0) {
    process.exitCode = 1;
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
