#!/usr/bin/env node
'use strict';

/**
 * Verifikasi read-only kondisi production sebelum atau sesudah import.
 * Tidak menulis data. Laporan berisi hitungan dan nama objek, tanpa PII.
 *
 * Contoh:
 *   node scripts/verify_production_state.js
 *   node scripts/verify_production_state.js --post-import
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const ROOT = path.resolve(__dirname, '..');
const REPORTS = path.join(ROOT, 'reports');
const FIXED_PARENT_IDS = [
  '271444bd-55e1-46d2-bbfa-785cf407837f',
  '45a9f50b-4a65-4836-be85-d626cec3220f',
  '699930c0-4f6d-4acf-b58d-607cdaec97e2',
  '81fd0c77-5c7d-43ad-9d5f-f7156ec2ef15',
];
const RIMA_OLD_PARENT_ID = 'a81a9e8f-55d2-45cf-8214-158da60935c8';
const RIMA_PARENT_EMAIL = 'rinaldi.irmawati@bontoulu.com';
const RIMA_CHILD_ID = 284;

const MODES = {
  pre: {
    label: 'sebelum import',
    authUsers: 129,
    authWithoutProfile: 23,
    children: 109,
    history: 9,
    importNotes: 0,
    measurements: 6,
    migrationNotes: 109,
    users: 106,
  },
  post: {
    label: 'sesudah import',
    authUsers: 152,
    authWithoutProfile: 23,
    children: 135,
    history: 9,
    importNotes: 26,
    measurements: 832,
    migrationNotes: 109,
    users: 129,
  },
};

function parseArgs(argv) {
  const args = { mode: 'pre', reportDir: REPORTS };
  for (const arg of argv) {
    if (arg === '--post-import') {
      args.mode = 'post';
    } else if (arg === '--pre-import') {
      args.mode = 'pre';
    } else if (arg === '--report-dir') {
      throw new Error('Gunakan --report-dir=<path>');
    } else if (arg.startsWith('--report-dir=')) {
      args.reportDir = path.resolve(process.cwd(), arg.slice('--report-dir='.length));
    } else {
      throw new Error(`Argumen tidak dikenal: ${arg}`);
    }
  }
  return args;
}

function loadDatabaseUrl() {
  for (const file of [
    path.join(ROOT, '.env.production'),
    path.resolve(ROOT, '..', '.env.local'),
  ]) {
    if (!fs.existsSync(file)) continue;
    const parsed = dotenv.parse(fs.readFileSync(file));
    if (parsed.SUPABASE_DB_URL) return parsed.SUPABASE_DB_URL;
  }
  throw new Error('SUPABASE_DB_URL production tidak ditemukan');
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  const expected = MODES[args.mode];
  const client = new Client({
    application_name: 'smartgrowth-verify-production',
    connectionString: loadDatabaseUrl(),
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });
  await client.connect();

  const checks = [];
  async function check(name, sql, predicate, params = []) {
    const result = await client.query(sql, params);
    const value = result.rows[0]?.value ?? null;
    const normalized = typeof value === 'bigint' ? Number(value) : value;
    const pass = predicate(normalized);
    checks.push({ name, pass, value: normalized });
    console.log(`${pass ? 'PASS' : 'FAIL'} ${name} = ${JSON.stringify(normalized)}`);
  }

  try {
    await check('users', 'select count(*)::int value from public.users', (v) => v === expected.users);
    await check('auth users', 'select count(*)::int value from auth.users', (v) => v === expected.authUsers);
    await check('auth tanpa profil', 'select count(*)::int value from auth.users a where not exists (select 1 from public.users u where u.id_users = a.id)', (v) => v === expected.authWithoutProfile);
    await check('children', 'select count(*)::int value from public.children', (v) => v === expected.children);
    await check('measurements', 'select count(*)::int value from public.measurements', (v) => v === expected.measurements);
    await check('migration history', 'select count(*)::int value from supabase_migrations.schema_migrations', (v) => v === expected.history);
    await check('children verified', "select count(*)::int value from public.children where validation_status = 'verified'", (v) => v === expected.children);
    await check('children note migrasi', "select count(*)::int value from public.children where verification_note = 'migrasi'", (v) => v === expected.migrationNotes);
    await check('children note import', "select count(*)::int value from public.children where verification_note = 'import'", (v) => v === expected.importNotes);
    await check('children verified_at', 'select count(*)::int value from public.children where verified_at is null', (v) => v === 0);
    await check('measurement source migration', "select count(*)::int value from public.measurements where source = 'migration'", (v) => v === expected.measurements);
    await check('measure_date null', 'select count(*)::int value from public.measurements where measure_date is null', (v) => v === 0);
    await check('measured_at vs measure_date', "select count(*)::int value from public.measurements where measured_at::date <> measure_date", (v) => v === 0);
    await check('measurement duplicates', 'select count(*)::int value from (select children_id, measure_date from public.measurements group by 1,2 having count(*) > 1) d', (v) => v === 0);
    await check('measurement orphan', 'select count(*)::int value from public.measurements m where not exists (select 1 from public.children c where c.id = m.children_id)', (v) => v === 0);
    await check('child parent orphan', 'select count(*)::int value from public.children c where not exists (select 1 from public.users u where u.id_users = c.users_id)', (v) => v === 0);
    await check('posyandu_dates rows', 'select count(*)::int value from public.posyandu_dates', (v) => v === 0);
    await check('attendance_items rows', 'select count(*)::int value from public.attendance_items', (v) => v === 0);
    await check('RLS tables', "select count(*)::int value from pg_class c join pg_namespace n on n.oid = c.relnamespace where n.nspname = 'public' and c.relname in ('users','children','measurements','posyandu_dates','attendance_items') and c.relrowsecurity", (v) => v === 5);
    await check('policies', "select count(*)::int value from pg_policies where schemaname = 'public'", (v) => v >= 20);
    await check('RPC count', "select count(*)::int value from pg_proc p join pg_namespace n on n.oid = p.pronamespace where n.nspname = 'public' and p.proname in ('is_admin','current_user_role','is_kader','is_parent','open_posyandu_date','update_posyandu_date','close_posyandu_date','reopen_posyandu_date','register_attendance','cancel_attendance','verify_child','reject_child','add_walk_in','save_measurement')", (v) => v === 14);
    await check('unique measurement constraint', "select count(*)::int value from pg_constraint where conrelid = 'public.measurements'::regclass and conname = 'measurements_children_measure_date_unique'", (v) => v === 1);
    await check('unique attendance constraint', "select count(*)::int value from pg_constraint where conrelid = 'public.attendance_items'::regclass and conname = 'attendance_items_date_child_unique'", (v) => v === 1);
    await check('timezone', "select setting value from pg_settings where name = 'TimeZone'", (v) => v === 'Asia/Makassar');
    await check('web insert measurements grant', "select has_table_privilege('authenticated', 'public.measurements', 'INSERT') value", (v) => v === true);
    await check('anon save_measurement denied', "select has_function_privilege('anon', 'public.save_measurement(date,integer,double precision,double precision,double precision,double precision,text,text)', 'EXECUTE') value", (v) => v === false);
    await check('child identity fixes', "select count(*)::int value from public.children where (id = 398 and birth = '2025-01-05') or (id = 219 and name = 'MUH ABIDZAR ALFARIZKY') or (id = 264 and nik is null) or (id = 303 and name = 'MUHAMMAD ATTHARAZKA RAMADHAN')", (v) => v === 4);
    await check('parent NIK fixes', `select count(*)::int value from public.users where id_users in (${FIXED_PARENT_IDS.map((id) => `'${id}'`).join(',')}) and length(nik) = 16`, (v) => v === 4);

    if (args.mode === 'post') {
      await check('parent RIMA', 'select count(*)::int value from public.users where email = $1', (v) => v === 1, [RIMA_PARENT_EMAIL]);
      await check('anak RIMA pindah', 'select count(*)::int value from public.children c join public.users u on u.id_users = c.users_id where c.id = $1 and u.email = $2', (v) => v === 1, [RIMA_CHILD_ID, RIMA_PARENT_EMAIL]);
      await check('anak RIMA tidak di parent lama', 'select count(*)::int value from public.children where id = $1 and users_id = $2', (v) => v === 0, [RIMA_CHILD_ID, RIMA_OLD_PARENT_ID]);
      await check('anak AQILA tetap di parent lama', 'select count(*)::int value from public.children where users_id = $1', (v) => v === 1, [RIMA_OLD_PARENT_ID]);
    }

    const failures = checks.filter((item) => !item.pass);
    const stamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
    const reportPath = path.join(args.reportDir, `production-state-${args.mode}-${stamp}.md`);
    const lines = [];
    lines.push('# Verifikasi Kondisi Production');
    lines.push('');
    lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
    lines.push(`- **Mode:** read-only, ${expected.label}`);
    lines.push(`- **Status:** ${failures.length === 0 ? 'PASS' : 'FAIL'}`);
    lines.push('');
    lines.push('## Hasil');
    lines.push('');
    for (const item of checks) {
      lines.push(`- ${item.pass ? 'PASS' : 'FAIL'} — ${item.name}: \`${JSON.stringify(item.value)}\``);
    }
    lines.push('');
    fs.mkdirSync(args.reportDir, { recursive: true });
    fs.writeFileSync(reportPath, `${lines.join('\n')}\n`, 'utf8');
    console.log(`Laporan: ${reportPath}`);
    if (failures.length > 0) {
      process.exitCode = 1;
    }
  } finally {
    await client.end();
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
