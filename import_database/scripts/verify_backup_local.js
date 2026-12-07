#!/usr/bin/env node
'use strict';

/**
 * Uji restore backup production ke PostgreSQL lokal sementara, lalu terapkan
 * migrasi pada salinan tersebut.
 *
 * Tidak menulis ke production. Hanya membaca auth user id dari production
 * untuk mengisi stub auth.users yang dibutuhkan foreign key public.users.
 *
 * Contoh:
 *   node scripts/verify_backup_local.js \
 *     --dump ../supabase/backups/production-pre-migration-...-public.dump \
 *     --fixes reports/production-fixes-....sql \
 *     --pg-bin "%LOCALAPPDATA%\Temp\opencode\pg17\extract\pgsql\bin"
 */

const fs = require('node:fs');
const net = require('node:net');
const os = require('node:os');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const dotenv = require('dotenv');
const { Client } = require('pg');

const ROOT = path.resolve(__dirname, '..');
const REPORTS = path.join(ROOT, 'reports');

function parseArgs(argv) {
  const args = {
    dump: null,
    fixes: null,
    keep: false,
    pgBin: process.env.PG_BIN ?? '',
    reportDir: REPORTS,
    skipMigrations: false,
    smoke: null,
    help: false,
  };

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--help' || arg === '-h') {
      args.help = true;
    } else if (arg === '--dump') {
      args.dump = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--fixes') {
      args.fixes = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--pg-bin') {
      args.pgBin = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--report-dir') {
      args.reportDir = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--skip-migrations') {
      args.skipMigrations = true;
    } else if (arg === '--smoke') {
      args.smoke = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--keep') {
      args.keep = true;
    } else {
      throw new Error(`Argumen tidak dikenal: ${arg}`);
    }
  }

  return args;
}

function tool(pgBin, name) {
  const suffix = process.platform === 'win32' ? '.exe' : '';
  const candidate = path.join(pgBin, `${name}${suffix}`);
  if (!fs.existsSync(candidate)) {
    throw new Error(`${name} tidak ditemukan di ${pgBin}`);
  }
  return candidate;
}

function run(command, args, options = {}) {
  const result = spawnSync(command, args, {
    encoding: options.stdio === 'ignore' ? undefined : 'utf8',
    env: { ...process.env, ...options.env },
    maxBuffer: 32 * 1024 * 1024,
    stdio: options.stdio ?? 'pipe',
  });
  if (result.error) {
    throw result.error;
  }
  if (result.status !== 0) {
    const detail = (result.stderr || result.stdout || '').trim().split(/\r?\n/).slice(-12).join('\n');
    throw new Error(`${path.basename(command)} gagal (exit ${result.status}): ${detail}`);
  }
  return result;
}

function getPort() {
  return new Promise((resolve, reject) => {
    const server = net.createServer();
    server.unref();
    server.on('error', reject);
    server.listen(0, '127.0.0.1', () => {
      const address = server.address();
      const port = address.port;
      server.close(() => resolve(port));
    });
  });
}

function readDatabaseUrl() {
  for (const file of [
    path.join(ROOT, '.env.production'),
    path.resolve(ROOT, '..', '.env.local'),
  ]) {
    if (!fs.existsSync(file)) continue;
    const parsed = dotenv.parse(fs.readFileSync(file));
    if (parsed.SUPABASE_DB_URL) {
      return parsed.SUPABASE_DB_URL;
    }
  }
  throw new Error('SUPABASE_DB_URL production tidak ditemukan');
}

async function readAuthIds(url) {
  const client = new Client({
    application_name: 'smartgrowth-restore-auth-ids',
    connectionString: url,
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });
  await client.connect();
  try {
    const result = await client.query('select id::text as id from auth.users order by id');
    return result.rows.map((row) => row.id);
  } finally {
    await client.end();
  }
}

function buildAuthIdsSql(ids) {
  return [
    'insert into auth.users (id) values',
    ids.map((id) => `('${id}')`).join(',\n'),
    ';',
    '',
  ].join('\n');
}

function writeSql(dir, name, sql) {
  const file = path.join(dir, name);
  fs.writeFileSync(file, sql, 'utf8');
  return file;
}

async function queryCounts(env) {
  const client = new Client({
    application_name: 'smartgrowth-restore-counts',
    database: env.PGDATABASE,
    host: env.PGHOST,
    password: env.PGPASSWORD,
    port: Number(env.PGPORT),
    ssl: false,
    user: env.PGUSER,
  });
  await client.connect();
  try {
    const columns = await client.query(
      `select table_name, column_name
       from information_schema.columns
       where table_schema = 'public'
         and (table_name, column_name) in (
           ('children', 'validation_status'),
           ('measurements', 'measure_date'),
           ('measurements', 'source')
         )`,
    );
    const found = new Set(columns.rows.map((row) => `${row.table_name}.${row.column_name}`));
    const extra = found.has('children.validation_status')
      && found.has('measurements.measure_date')
      && found.has('measurements.source')
      ? `,
        (select count(*) from public.children where validation_status = 'verified')::int as verified_children,
        (select count(*) from public.measurements where measure_date is null)::int as null_measure_date,
        (select count(*) from public.measurements where source = 'migration')::int as migration_source`
      : '';
    const result = await client.query(`
      select
        (select count(*) from public.users)::int as users,
        (select count(*) from public.children)::int as children,
        (select count(*) from public.measurements)::int as measurements
        ${extra}
    `);
    return result.rows[0];
  } finally {
    await client.end();
  }
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    console.log('Usage: node scripts/verify_backup_local.js --dump <public.dump> [--fixes <fixes.sql>] [--pg-bin <bin>] [--skip-migrations] [--smoke <sql>] [--keep]');
    return;
  }
  if (!args.dump) {
    throw new Error('--dump wajib diisi');
  }

  const pgBin = args.pgBin;
  const initdb = tool(pgBin, 'initdb');
  const pgCtl = tool(pgBin, 'pg_ctl');
  const psql = tool(pgBin, 'psql');
  const pgRestore = tool(pgBin, 'pg_restore');
  const createdb = tool(pgBin, 'createdb');

  const stamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
  const work = fs.mkdtempSync(path.join(os.tmpdir(), 'smartgrowth-restore-'));
  const dataDir = path.join(work, 'data');
  const logFile = path.join(work, 'postgres.log');
  const reportPath = path.join(args.reportDir, `backup-restore-${stamp}.md`);
  const port = await getPort();
  const database = 'restore_check';

  const localEnv = {
    PGDATABASE: database,
    PGHOST: '127.0.0.1',
    PGPASSWORD: '',
    PGPORT: String(port),
    PGSSLMODE: 'disable',
    PGUSER: 'postgres',
  };
  const adminEnv = { ...localEnv, PGDATABASE: 'postgres' };

  let started = false;
  const checks = [];
  try {
    console.log(`Membuat cluster sementara di ${work}`);
    run(initdb, [
      '-D', dataDir,
      '--auth=trust',
      '--encoding=UTF8',
      '--locale=C',
      '--username=postgres',
    ]);

    console.log(`Menjalankan PostgreSQL lokal di port ${port}`);
    run(pgCtl, [
      '-D', dataDir,
      '-l', logFile,
      '-o', `-p ${port} -c listen_addresses=127.0.0.1`,
      '-w',
      'start',
    ], { stdio: 'ignore' });
    started = true;

    run(createdb, ['-h', '127.0.0.1', '-p', String(port), '-U', 'postgres', database]);

    const setupSql = `
      create role anon nologin;
      create role authenticated nologin;
      create role service_role nologin bypassrls;
      create role supabase_admin nologin;
      create schema auth;
      create table auth.users (id uuid primary key);
      create or replace function auth.uid()
      returns uuid language sql stable as $$
        select coalesce(
          nullif(current_setting('request.jwt.claim.sub', true), ''),
          nullif(current_setting('request.jwt.claims', true), '')::jsonb ->> 'sub'
        )::uuid
      $$;
      create or replace function auth.role()
      returns text language sql stable as $$
        select coalesce(
          nullif(current_setting('request.jwt.claim.role', true), ''),
          nullif(current_setting('request.jwt.claims', true), '')::jsonb ->> 'role',
          'anon'
        )
      $$;
      create or replace function auth.jwt()
      returns jsonb language sql stable as $$
        select coalesce(nullif(current_setting('request.jwt.claims', true), '')::jsonb, '{}'::jsonb)
      $$;
    `;
    run(psql, ['-v', 'ON_ERROR_STOP=1', '-f', writeSql(work, 'setup.sql', setupSql)], { env: localEnv });

    const authIds = await readAuthIds(readDatabaseUrl());
    run(psql, ['-v', 'ON_ERROR_STOP=1', '-f', writeSql(work, 'auth-users.sql', buildAuthIdsSql(authIds))], { env: localEnv });

    console.log('Menghapus schema public baru lalu restore dump production');
    run(psql, ['-v', 'ON_ERROR_STOP=1', '-c', 'drop schema public cascade'], { env: localEnv });
    run(pgRestore, ['--no-owner', '--exit-on-error', '--dbname', database, args.dump], { env: localEnv });

    const before = await queryCounts(localEnv);
    checks.push({ name: 'restore counts', value: before });
    console.log(`Restore selesai: ${JSON.stringify(before)}`);

    const migrationFiles = args.skipMigrations
      ? []
      : fs.readdirSync(path.join(ROOT, '..', 'supabase', 'migrations'))
        .filter((name) => name.endsWith('.sql'))
        .sort();
    for (const file of migrationFiles) {
      const full = path.join(ROOT, '..', 'supabase', 'migrations', file);
      console.log(`Migrasi ${file}`);
      run(psql, ['-v', 'ON_ERROR_STOP=1', '-f', full], { env: localEnv });
    }

    if (args.fixes) {
      console.log(`Koreksi production ${path.basename(args.fixes)}`);
      run(psql, ['-v', 'ON_ERROR_STOP=1', '-f', args.fixes], { env: localEnv });
    }

    if (args.smoke) {
      console.log(`Smoke test ${path.basename(args.smoke)}`);
      run(psql, ['-v', 'ON_ERROR_STOP=1', '-f', args.smoke], { env: localEnv });
    }

    const after = await queryCounts(localEnv);
    checks.push({ name: args.skipMigrations ? 'after restore' : 'after migrations', value: after });
    console.log(`${args.skipMigrations ? 'Setelah restore' : 'Setelah migrasi'}: ${JSON.stringify(after)}`);

    const lines = [];
    lines.push('# Verifikasi Restore Backup Production');
    lines.push('');
    lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
    lines.push(`- **Dump:** \`${args.dump}\``);
    lines.push(`- **Fixes:** ${args.fixes ? `\`${args.fixes}\`` : '_tidak ada_'}`);
    lines.push(`- **PostgreSQL lokal:** ${run(psql, ['--version'], { env: localEnv }).stdout.trim()}`);
    lines.push('- **Status:** PASS');
    lines.push('');
    lines.push('## Hasil');
    lines.push('');
    for (const check of checks) {
      lines.push(`- ${check.name}: \`${JSON.stringify(check.value)}\``);
    }
    lines.push('');
    lines.push(`Migrasi diterapkan: ${migrationFiles.length}.${args.skipMigrations ? ' (dilewati)' : ''}`);
    lines.push('');
    fs.mkdirSync(args.reportDir, { recursive: true });
    fs.writeFileSync(reportPath, `${lines.join('\n')}\n`, 'utf8');
    console.log(`Laporan: ${reportPath}`);
  } catch (error) {
    fs.mkdirSync(args.reportDir, { recursive: true });
    const lines = [];
    lines.push('# Verifikasi Restore Backup Production');
    lines.push('');
    lines.push(`- **Dibuat:** ${new Date().toISOString()}`);
    lines.push(`- **Dump:** \`${args.dump}\``);
    lines.push(`- **Status:** FAIL`);
    lines.push(`- **Error:** ${error.message}`);
    lines.push(`- **Log server:** \`${logFile}\``);
    lines.push('');
    fs.writeFileSync(reportPath, `${lines.join('\n')}\n`, 'utf8');
    throw error;
  } finally {
    if (started) {
      try {
        run(pgCtl, ['-D', dataDir, '-m', 'fast', '-w', 'stop']);
      } catch (stopError) {
        console.warn(`Peringatan: gagal menghentikan server lokal: ${stopError.message}`);
      }
    }
    if (!args.keep) {
      fs.rmSync(work, { recursive: true, force: true });
    } else {
      console.log(`Folder sementara disimpan: ${work}`);
    }
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
