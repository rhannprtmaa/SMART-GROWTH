#!/usr/bin/env node
'use strict';

/**
 * Verifikasi kredensial production sebelum import live.
 *
 * - Hanya membaca .env.production; tidak memakai .env staging.
 * - Tidak mencetak service role key, password, email, atau NIK.
 * - Memastikan URL mengarah ke project production yang benar.
 * - Memanggil Auth Admin API dan REST dengan service role (read-only).
 * - Membaca count database production untuk memastikan target benar.
 */

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');
const { Client } = require('pg');

const ROOT = path.resolve(__dirname, '..');
const ENV_FILE = path.join(ROOT, '.env.production');
const EXPECTED_PROJECT_REF = 'zkxrfgbospnavtodhsjv';
const EXPECTED_COUNTS = {
  users: 129,
  children: 135,
  measurements: 832,
  history: 9,
};

function fail(message) {
  console.error(`FAIL ${message}`);
  process.exitCode = 1;
}

function pass(message) {
  console.log(`PASS ${message}`);
}

function loadEnv() {
  if (!fs.existsSync(ENV_FILE)) {
    throw new Error('.env.production tidak ditemukan');
  }
  const env = dotenv.parse(fs.readFileSync(ENV_FILE));
  if (!env.SUPABASE_URL) throw new Error('SUPABASE_URL kosong');
  if (!env.SUPABASE_SERVICE_ROLE_KEY) throw new Error('SUPABASE_SERVICE_ROLE_KEY kosong');
  if (!env.SUPABASE_DB_URL) throw new Error('SUPABASE_DB_URL kosong');
  return env;
}

function projectRefFromUrl(raw) {
  try {
    return new URL(raw).hostname.split('.')[0];
  } catch {
    throw new Error('SUPABASE_URL bukan URL yang valid');
  }
}

async function checkAuthAdmin(env) {
  const response = await fetch(`${env.SUPABASE_URL}/auth/v1/admin/users?page=1&per_page=1`, {
    headers: {
      apikey: env.SUPABASE_SERVICE_ROLE_KEY,
      authorization: `Bearer ${env.SUPABASE_SERVICE_ROLE_KEY}`,
    },
  });
  if (!response.ok) {
    fail(`Auth Admin API menolak service role (HTTP ${response.status})`);
    return;
  }
  const body = await response.json();
  if (!Array.isArray(body.users)) {
    fail('Auth Admin API tidak mengembalikan daftar user');
    return;
  }
  pass('Auth Admin API menerima service role');
}

async function checkRest(env) {
  const response = await fetch(`${env.SUPABASE_URL}/rest/v1/users?select=id_users&limit=1`, {
    headers: {
      apikey: env.SUPABASE_SERVICE_ROLE_KEY,
      authorization: `Bearer ${env.SUPABASE_SERVICE_ROLE_KEY}`,
      prefer: 'count=exact',
    },
  });
  if (!response.ok) {
    fail(`REST API menolak service role (HTTP ${response.status})`);
    return;
  }
  const rows = await response.json();
  if (!Array.isArray(rows)) {
    fail('REST API tidak mengembalikan array');
    return;
  }
  pass('REST API menerima service role');
}

async function checkDatabase(env) {
  const client = new Client({
    application_name: 'smartgrowth-check-production-credentials',
    connectionString: env.SUPABASE_DB_URL,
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
        (select count(*) from supabase_migrations.schema_migrations)::int as history
    `);
    const counts = result.rows[0];
    for (const [key, expected] of Object.entries(EXPECTED_COUNTS)) {
      if (counts[key] === expected) {
        pass(`database ${key} = ${expected}`);
      } else {
        fail(`database ${key} = ${counts[key]}, expected ${expected}`);
      }
    }
  } finally {
    await client.end();
  }
}

async function main() {
  let env;
  try {
    env = loadEnv();
  } catch (error) {
    fail(error.message);
    return;
  }

  const ref = projectRefFromUrl(env.SUPABASE_URL);
  if (ref === EXPECTED_PROJECT_REF) {
    pass(`SUPABASE_URL mengarah ke production ${ref}`);
  } else {
    fail(`SUPABASE_URL mengarah ke ${ref}, expected ${EXPECTED_PROJECT_REF}`);
  }

  const key = env.SUPABASE_SERVICE_ROLE_KEY;
  if (key.startsWith('sb_secret_')) {
    pass('service role key memakai format secret key');
  } else if (key.split('.').length === 3) {
    try {
      const payload = JSON.parse(Buffer.from(key.split('.')[1], 'base64url').toString('utf8'));
      if (payload.role === 'service_role' && payload.ref === EXPECTED_PROJECT_REF) {
        pass('service role key JWT memiliki role dan ref yang benar');
      } else {
        fail('service role key JWT bukan untuk production/service_role');
      }
    } catch {
      fail('service role key JWT tidak bisa dibaca');
    }
  } else {
    fail('format service role key tidak dikenali');
  }

  await checkAuthAdmin(env);
  await checkRest(env);
  await checkDatabase(env);

  if (process.exitCode) {
    console.error('Kredensial production BELUM siap.');
  } else {
    console.log('Kredensial production siap untuk import live.');
  }
}

main().catch((error) => {
  fail(error.message);
});
