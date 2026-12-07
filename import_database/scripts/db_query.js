#!/usr/bin/env node
/**
 * Small SQL runner for the staging database.
 *
 * Usage:
 *   node scripts/db_query.js "select ..."
 *   node scripts/db_query.js --file scripts/sql/example.sql
 *   node scripts/db_query.js --write --file scripts/sql/reset_staging.sql
 *
 * Reads SUPABASE_DB_URL from import_database/.env. Refuses statements that can
 * modify data unless --write is passed, so inspection stays read-only by
 * accident.
 */
require('dotenv').config({ path: require('node:path').join(__dirname, '..', '.env') });

const fs = require('node:fs');
const path = require('node:path');
const { Client } = require('pg');

function parseArgs(argv) {
  const args = { write: false, file: null, sql: null };
  const rest = [];
  for (let i = 0; i < argv.length; i += 1) {
    const arg = argv[i];
    if (arg === '--write') args.write = true;
    else if (arg === '--file') {
      args.file = argv[i + 1];
      i += 1;
    } else rest.push(arg);
  }
  args.sql = rest.join(' ').trim();
  return args;
}

function isMutating(sql) {
  const stripped = sql
    .replace(/--[^\n]*/g, ' ')
    .replace(/\/\*[\s\S]*?\*\//g, ' ')
    .trim();
  return /\b(insert|update|delete|truncate|alter|drop|create|grant|revoke|comment|do|call)\b/i.test(
    stripped,
  );
}

async function main() {
  const args = parseArgs(process.argv.slice(2));
  if (!args.sql && !args.file) {
    console.error('SQL kosong. Berikan query sebagai argumen atau --file <path>.');
    process.exit(2);
  }
  const sql = args.file
    ? fs.readFileSync(path.resolve(process.cwd(), args.file), 'utf8')
    : args.sql;

  if (isMutating(sql) && !args.write) {
    console.error('Query terdeteksi mengubah data. Tambahkan --write untuk menjalankan.');
    process.exit(3);
  }

  const url = process.env.SUPABASE_DB_URL;
  if (!url) {
    console.error('SUPABASE_DB_URL tidak ditemukan di import_database/.env');
    process.exit(2);
  }

  let target = 'unknown';
  try {
    const parsed = new URL(url.replace(/^postgres(ql)?:/, 'http:'));
    target = `${parsed.hostname}${parsed.pathname}`;
  } catch {
    // keep unknown
  }
  console.log(`DB target: ${target}`);

  const client = new Client({
    connectionString: url,
    ssl: { rejectUnauthorized: false },
    application_name: 'smartgrowth-import-script',
  });
  await client.connect();
  try {
    const result = await client.query(sql);
    const results = Array.isArray(result) ? result : [result];
    for (const item of results) {
      if (item.rows && item.rows.length) {
        console.log(JSON.stringify(item.rows, null, 2));
      } else {
        console.log(`command=${item.command ?? '-'} rowCount=${item.rowCount ?? 0}`);
      }
    }
  } finally {
    await client.end();
  }
}

main().catch((error) => {
  console.error(error.message);
  process.exit(1);
});
