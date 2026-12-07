#!/usr/bin/env node
'use strict';

/**
 * Terapkan migrasi dan koreksi identitas ke production.
 *
 * - Hanya memakai koneksi production dari .env.production atau ../.env.local.
 * - Setiap migrasi berjalan dalam satu transaksi dan dicatat di
 *   supabase_migrations.schema_migrations.
 * - Koreksi identitas dijalankan dari file SQL yang sudah direview.
 * - Tidak mencetak connection string atau password.
 *
 * Contoh:
 *   node scripts/apply_production_migrations.js --confirm \
 *     --fixes reports/production-fixes-20261206-225212.sql \
 *     --fixes-json reports/production-fixes-20261206-225212.json
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const ROOT = path.resolve(__dirname, '..');
const MIGRATIONS_DIR = path.resolve(ROOT, '..', 'supabase', 'migrations');
const REPORTS = path.join(ROOT, 'reports');

const EXPECTED = {
  children: 109,
  measurements: 6,
  users: 106,
};

function parseArgs(argv) {
  const args = {
    confirm: false,
    dryRun: false,
    fixes: null,
    fixesJson: null,
    reportDir: REPORTS,
    help: false,
  };

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--help' || arg === '-h') {
      args.help = true;
    } else if (arg === '--confirm') {
      args.confirm = true;
    } else if (arg === '--dry-run') {
      args.dryRun = true;
    } else if (arg === '--fixes') {
      args.fixes = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--fixes-json') {
      args.fixesJson = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--report-dir') {
      args.reportDir = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else {
      throw new Error(`Argumen tidak dikenal: ${arg}`);
    }
  }

  return args;
}

function readEnvValue(file, key) {
  if (!fs.existsSync(file)) {
    return null;
  }
  const parsed = dotenv.parse(fs.readFileSync(file));
  return parsed[key] ?? null;
}

function loadDatabaseUrl() {
  for (const file of [
    path.join(ROOT, '.env.production'),
    path.resolve(ROOT, '..', '.env.local'),
  ]) {
    const value = readEnvValue(file, 'SUPABASE_DB_URL');
    if (value) {
      return { file, url: value };
    }
  }
  throw new Error('SUPABASE_DB_URL production tidak ditemukan');
}

function migrationFiles() {
  return fs.readdirSync(MIGRATIONS_DIR)
    .filter((name) => /^\d{12}_.+\.sql$/.test(name))
    .sort()
    .map((name) => ({
      file: name,
      fullPath: path.join(MIGRATIONS_DIR, name),
      name: name.replace(/^\d{12}_/, '').replace(/\.sql$/, ''),
      sql: fs.readFileSync(path.join(MIGRATIONS_DIR, name), 'utf8'),
      version: name.slice(0, 12),
    }));
}

async function tableExists(client, qualified) {
  const result = await client.query('select to_regclass($1) as value', [qualified]);
  return Boolean(result.rows[0].value);
}

async function columnExists(client, table, column) {
  const result = await client.query(
    `select 1 from information_schema.columns
     where table_schema = 'public' and table_name = $1 and column_name = $2`,
    [table, column],
  );
  return result.rowCount > 0;
}

async function readAppliedVersions(client) {
  if (!(await tableExists(client, 'supabase_migrations.schema_migrations'))) {
    return new Set();
  }
  const result = await client.query('select version from supabase_migrations.schema_migrations');
  return new Set(result.rows.map((row) => row.version));
}

async function createHistoryTable(client) {
  await client.query('create schema if not exists supabase_migrations');
  await client.query(`
    create table if not exists supabase_migrations.schema_migrations (
      version text not null primary key,
      statements text[],
      name text
    )
  `);
}

async function applyMigration(client, migration) {
  await client.query('begin');
  try {
    await client.query(migration.sql);
    await client.query(
      `insert into supabase_migrations.schema_migrations (version, statements, name)
       values ($1, $2, $3)
       on conflict (version) do nothing`,
      [migration.version, [migration.sql], migration.name],
    );
    await client.query('commit');
  } catch (error) {
    await client.query('rollback').catch(() => {});
    throw error;
  }
}

async function applyFixes(client, fixesPath) {
  const sql = fs.readFileSync(fixesPath, 'utf8');
  await client.query(sql);
}

async function readMetrics(client) {
  const result = await client.query(`
    select
      (select count(*) from public.users)::int as users,
      (select count(*) from public.children)::int as children,
      (select count(*) from public.measurements)::int as measurements,
      (select count(*) from public.children where validation_status = 'verified')::int as verified_children,
      (select count(*) from public.measurements where measure_date is null)::int as null_measure_date,
      (select count(*) from public.measurements where source = 'migration')::int as migration_source,
      (select count(*) from supabase_migrations.schema_migrations)::int as history_rows
  `);
  return result.rows[0];
}

async function verifyFixes(client, fixesJsonPath) {
  if (!fixesJsonPath) {
    return [];
  }
  const fixes = JSON.parse(fs.readFileSync(fixesJsonPath, 'utf8'));
  const problems = [];

  for (const user of fixes.users ?? []) {
    const result = await client.query('select nik from public.users where id_users = $1', [user.id_users]);
    if (result.rowCount !== 1 || String(result.rows[0].nik) !== String(user.to)) {
      problems.push(`NIK user ${user.id_users} tidak sesuai`);
    }
  }

  for (const child of fixes.children ?? []) {
    const columns = child.fixes.map((fix) => fix.field);
    const selectList = columns
      .map((column) => (column === 'birth'
        ? `to_char("birth", 'YYYY-MM-DD') as "birth"`
        : `"${column}"`))
      .join(', ');
    const result = await client.query(
      `select ${selectList} from public.children where id = $1`,
      [child.id],
    );
    if (result.rowCount !== 1) {
      problems.push(`Anak ${child.id} tidak ditemukan`);
      continue;
    }
    for (const fix of child.fixes) {
      if (String(result.rows[0][fix.field]) !== String(fix.to)) {
        problems.push(`Anak ${child.id} kolom ${fix.field} tidak sesuai`);
      }
    }
  }

  return problems;
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    console.log('Usage: node scripts/apply_production_migrations.js --confirm [--dry-run] [--fixes path] [--fixes-json path]');
    return;
  }
  if (!args.confirm && !args.dryRun) {
    throw new Error('Tambahkan --confirm untuk menulis ke production, atau --dry-run untuk pratinjau.');
  }
  if (Boolean(args.fixes) !== Boolean(args.fixesJson)) {
    throw new Error('--fixes dan --fixes-json harus diberikan bersamaan');
  }

  const source = loadDatabaseUrl();
  const client = new Client({
    application_name: 'smartgrowth-apply-production',
    connectionString: source.url,
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });

  const startedAt = new Date();
  const migrations = migrationFiles();
  const actions = [];

  await client.connect();
  try {
    const applied = await readAppliedVersions(client);
    const pending = migrations.filter((migration) => !applied.has(migration.version));
    const hasMeasureDate = await columnExists(client, 'measurements', 'measure_date');
    const hasValidation = await columnExists(client, 'children', 'validation_status');

    console.log(`Sumber: ${path.relative(ROOT, source.file)}`);
    console.log(`Migrasi: ${migrations.length} file, ${pending.length} belum tercatat.`);
    console.log(`Kolom migrasi: measure_date=${hasMeasureDate}, validation_status=${hasValidation}`);

    if (pending.length === 0 && !args.fixes) {
      console.log('Tidak ada migrasi atau koreksi yang perlu dijalankan.');
      return;
    }

    if (args.dryRun) {
      for (const migration of pending) {
        console.log(`DRY-RUN ${migration.version}_${migration.name}`);
      }
      if (args.fixes) {
        console.log(`DRY-RUN fixes ${args.fixes}`);
      }
      return;
    }

    if (pending.length > 0 && (hasMeasureDate || hasValidation)) {
      throw new Error('Kolom migrasi sudah ada tetapi history belum lengkap. Periksa manual sebelum melanjutkan.');
    }

    await createHistoryTable(client);

    for (const migration of pending) {
      const started = Date.now();
      console.log(`Menerapkan ${migration.version}_${migration.name}`);
      await applyMigration(client, migration);
      actions.push({
        durationMs: Date.now() - started,
        name: migration.name,
        version: migration.version,
      });
    }

    if (args.fixes) {
      const started = Date.now();
      console.log(`Menerapkan koreksi ${path.basename(args.fixes)}`);
      await applyFixes(client, args.fixes);
      actions.push({
        durationMs: Date.now() - started,
        name: path.basename(args.fixes),
        version: 'fixes',
      });
    }

    const metrics = await readMetrics(client);
    const fixProblems = await verifyFixes(client, args.fixesJson);
    const errors = [];

    if (metrics.users !== EXPECTED.users) errors.push(`users=${metrics.users}, expected ${EXPECTED.users}`);
    if (metrics.children !== EXPECTED.children) errors.push(`children=${metrics.children}, expected ${EXPECTED.children}`);
    if (metrics.measurements !== EXPECTED.measurements) errors.push(`measurements=${metrics.measurements}, expected ${EXPECTED.measurements}`);
    if (metrics.verified_children !== EXPECTED.children) errors.push(`verified_children=${metrics.verified_children}`);
    if (metrics.null_measure_date !== 0) errors.push(`null_measure_date=${metrics.null_measure_date}`);
    if (metrics.migration_source !== EXPECTED.measurements) errors.push(`migration_source=${metrics.migration_source}`);
    if (metrics.history_rows !== migrations.length) errors.push(`history_rows=${metrics.history_rows}`);
    errors.push(...fixProblems);

    const stamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
    const reportPath = path.join(args.reportDir, `production-migration-${stamp}.md`);
    fs.mkdirSync(args.reportDir, { recursive: true });
    const lines = [];
    lines.push('# Penerapan Migrasi Production');
    lines.push('');
    lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
    lines.push(`- **Sumber:** ${path.relative(ROOT, source.file)}`);
    lines.push(`- **Status:** ${errors.length === 0 ? 'PASS' : 'FAIL'}`);
    lines.push(`- **Mulai:** ${startedAt.toISOString()}`);
    lines.push('');
    lines.push('## Tindakan');
    lines.push('');
    if (actions.length === 0) {
      lines.push('_Tidak ada._');
    } else {
      for (const action of actions) {
        lines.push(`- ${action.version}_${action.name} (${action.durationMs} ms)`);
      }
    }
    lines.push('');
    lines.push('## Metrik');
    lines.push('');
    lines.push(`- Users: ${metrics.users}`);
    lines.push(`- Children: ${metrics.children} (verified ${metrics.verified_children})`);
    lines.push(`- Measurements: ${metrics.measurements} (source migration ${metrics.migration_source})`);
    lines.push(`- Measure date kosong: ${metrics.null_measure_date}`);
    lines.push(`- Migration history: ${metrics.history_rows}`);
    lines.push('');
    if (errors.length > 0) {
      lines.push('## Masalah');
      lines.push('');
      for (const error of errors) {
        lines.push(`- ${error}`);
      }
      lines.push('');
    }
    fs.writeFileSync(reportPath, `${lines.join('\n')}\n`, 'utf8');

    console.log(`Metrik: ${JSON.stringify(metrics)}`);
    console.log(`Laporan: ${reportPath}`);
    if (errors.length > 0) {
      throw new Error(errors.join('; '));
    }
  } finally {
    await client.end();
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
