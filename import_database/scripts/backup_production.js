#!/usr/bin/env node
'use strict';

/**
 * Backup production sebelum migrasi/import.
 *
 * - Hanya membaca database.
 * - Menulis dump custom public + auth, schema public, dan manifest checksum.
 * - Tidak pernah mencetak connection string atau password.
 *
 * Contoh:
 *   node scripts/backup_production.js --label pre-migration \
 *     --pg-bin "%LOCALAPPDATA%\Temp\opencode\pg17\extract\pgsql\bin"
 */

const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const dotenv = require('dotenv');
const { Client } = require('pg');

const ROOT = path.resolve(__dirname, '..');
const DEFAULT_OUT = path.join(ROOT, '..', 'supabase', 'backups');

function parseArgs(argv) {
  const args = {
    label: 'backup',
    outDir: DEFAULT_OUT,
    pgBin: process.env.PG_BIN ?? '',
    help: false,
  };

  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--help' || arg === '-h') {
      args.help = true;
    } else if (arg === '--label') {
      args.label = argv[i + 1];
      i += 1;
    } else if (arg === '--out-dir') {
      args.outDir = path.resolve(process.cwd(), argv[i + 1]);
      i += 1;
    } else if (arg === '--pg-bin') {
      args.pgBin = path.resolve(process.cwd(), argv[i + 1]);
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
  const candidates = [
    path.join(ROOT, '.env.production'),
    path.resolve(ROOT, '..', '.env.local'),
    path.join(ROOT, '.env'),
  ];

  for (const file of candidates) {
    const value = readEnvValue(file, 'SUPABASE_DB_URL');
    if (value) {
      return { file, url: value };
    }
  }

  throw new Error('SUPABASE_DB_URL tidak ditemukan');
}

function connectionEnv(url) {
  const parsed = new URL(url);
  const password = decodeURIComponent(parsed.password ?? '');
  if (!password) {
    throw new Error('Password database tidak ada di SUPABASE_DB_URL');
  }

  return {
    PGDATABASE: decodeURIComponent(parsed.pathname.replace(/^\//, '')) || 'postgres',
    PGHOST: parsed.hostname,
    PGPASSWORD: password,
    PGPORT: parsed.port || '5432',
    PGSSLMODE: parsed.searchParams.get('sslmode') || 'require',
    PGUSER: decodeURIComponent(parsed.username),
  };
}

function resolveTool(pgBin, name) {
  const suffix = process.platform === 'win32' ? '.exe' : '';
  const candidates = [
    pgBin ? path.join(pgBin, `${name}${suffix}`) : null,
    `${name}${suffix}`,
  ].filter(Boolean);

  for (const candidate of candidates) {
    if (candidate === `${name}${suffix}`) {
      const probe = spawnSync(candidate, ['--version'], { encoding: 'utf8' });
      if (probe.status === 0) {
        return candidate;
      }
      continue;
    }

    if (fs.existsSync(candidate)) {
      return candidate;
    }
  }

  throw new Error(`${name} tidak ditemukan. Set --pg-bin ke folder bin PostgreSQL.`);
}

function run(tool, args, env) {
  const result = spawnSync(tool, args, {
    encoding: 'utf8',
    env: { ...process.env, ...env },
    maxBuffer: 32 * 1024 * 1024,
  });

  if (result.error) {
    throw result.error;
  }
  if (result.status !== 0) {
    const detail = (result.stderr || result.stdout || '').trim().split(/\r?\n/).slice(-8).join('\n');
    throw new Error(`${path.basename(tool)} gagal (exit ${result.status}): ${detail}`);
  }

  return result;
}

function sha256(file) {
  const hash = crypto.createHash('sha256');
  hash.update(fs.readFileSync(file));
  return hash.digest('hex');
}

function dumpEntryCount(listOutput) {
  const lines = listOutput.split(/\r?\n/);
  return {
    tableData: lines.filter((line) => /\bTABLE DATA\b/.test(line)).length,
    tables: lines.filter((line) => /\bTABLE\b/.test(line)).length,
  };
}

async function readCounts(url) {
  const client = new Client({
    application_name: 'smartgrowth-backup-counts',
    connectionString: url,
    connectionTimeoutMillis: 20000,
    ssl: { rejectUnauthorized: false },
  });
  await client.connect();
  try {
    const result = await client.query(`
      select
        (select count(*) from public.users)::int as users,
        (select count(*) from public.children)::int as children,
        (select count(*) from public.measurements)::int as measurements,
        (select count(*) from auth.users)::int as auth_users
    `);
    const version = await client.query('select version() as v');
    return { counts: result.rows[0], version: version.rows[0].v };
  } finally {
    await client.end();
  }
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (args.help) {
    console.log('Usage: node scripts/backup_production.js [--label name] [--out-dir path] [--pg-bin path]');
    return;
  }

  const source = loadDatabaseUrl();
  const env = connectionEnv(source.url);
  const pgDump = resolveTool(args.pgBin, 'pg_dump');
  const pgRestore = resolveTool(args.pgBin, 'pg_restore');

  const stamp = new Date().toISOString().replace(/[-:T]/g, '').slice(0, 14);
  const safeLabel = args.label.replace(/[^a-zA-Z0-9._-]+/g, '-');
  const prefix = `production-${safeLabel}-${stamp}`;
  fs.mkdirSync(args.outDir, { recursive: true });

  const publicDump = path.join(args.outDir, `${prefix}-public.dump`);
  const authDump = path.join(args.outDir, `${prefix}-auth.dump`);
  const publicSchema = path.join(args.outDir, `${prefix}-public-schema.sql`);
  const manifestPath = path.join(args.outDir, `${prefix}-manifest.json`);

  const before = await readCounts(source.url);

  console.log(`Membuat dump public ke ${publicDump}`);
  run(pgDump, [
    '--schema=public',
    '--format=custom',
    '--no-owner',
    '--file', publicDump,
  ], env);

  let authStatus = 'ok';
  let authError = null;
  try {
    console.log(`Membuat dump auth ke ${authDump}`);
    run(pgDump, [
      '--schema=auth',
      '--format=custom',
      '--no-owner',
      '--file', authDump,
    ], env);
  } catch (error) {
    authStatus = 'failed';
    authError = error.message;
    console.warn(`Peringatan: dump auth gagal: ${error.message}`);
  }

  console.log(`Membuat schema public ke ${publicSchema}`);
  run(pgDump, [
    '--schema=public',
    '--schema-only',
    '--format=plain',
    '--no-owner',
    '--file', publicSchema,
  ], env);

  const publicList = run(pgRestore, ['--list', publicDump], env);
  const publicEntries = dumpEntryCount(publicList.stdout);
  let authEntries = null;
  if (authStatus === 'ok') {
    const authList = run(pgRestore, ['--list', authDump], env);
    authEntries = dumpEntryCount(authList.stdout);
  }

  const after = await readCounts(source.url);
  const files = [publicDump, publicSchema];
  if (authStatus === 'ok') {
    files.push(authDump);
  }

  const manifest = {
    generatedAt: new Date().toISOString(),
    label: args.label,
    sourceFile: path.relative(ROOT, source.file),
    databaseVersion: before.version,
    pgDumpVersion: run(pgDump, ['--version'], env).stdout.trim(),
    countsBefore: before.counts,
    countsAfter: after.counts,
    countsChanged: JSON.stringify(before.counts) !== JSON.stringify(after.counts),
    publicEntries,
    authEntries,
    authStatus,
    authError,
    files: files.map((file) => ({
      file: path.basename(file),
      bytes: fs.statSync(file).size,
      sha256: sha256(file),
    })),
  };

  fs.writeFileSync(manifestPath, `${JSON.stringify(manifest, null, 2)}\n`, 'utf8');

  console.log(`Backup public : ${publicDump}`);
  console.log(`Backup auth   : ${authStatus === 'ok' ? authDump : '(gagal)'}`);
  console.log(`Schema public : ${publicSchema}`);
  console.log(`Manifest      : ${manifestPath}`);
  console.log(`Entri public  : ${publicEntries.tables} tabel, ${publicEntries.tableData} data tabel`);
  console.log(`Counts        : ${JSON.stringify(before.counts)}`);
  if (manifest.countsChanged) {
    console.warn('Peringatan: jumlah baris berubah selama backup. Ulangi backup sebelum DDL.');
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
