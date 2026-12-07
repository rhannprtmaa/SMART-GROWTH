'use strict';

const fs = require('node:fs');
const path = require('node:path');
const dotenv = require('dotenv');

const args = new Set(process.argv.slice(2));
const targetIndex = process.argv.indexOf('--target');
const targetArg = targetIndex >= 0 ? process.argv[targetIndex + 1] : undefined;

if (targetIndex >= 0 && !['staging', 'production'].includes(String(targetArg).toLowerCase())) {
  console.error('--target harus "staging" atau "production"');
  process.exit(2);
}

const stagingEnv = path.resolve(__dirname, '.env');
const productionEnv = path.resolve(__dirname, '.env.production');

function envFileValue(file, key) {
  if (!fs.existsSync(file)) {
    return undefined;
  }
  return dotenv.parse(fs.readFileSync(file))[key];
}

// Tentukan target hanya dari argumen CLI atau IMPORT_TARGET di .env staging.
// Jangan memuat seluruh .env staging saat target production: service role key
// dan URL staging tidak boleh bocor ke proses import production.
const target = String(
  targetArg ?? envFileValue(stagingEnv, 'IMPORT_TARGET') ?? 'staging',
).toLowerCase();

if (target === 'production') {
  if (!fs.existsSync(productionEnv)) {
    console.error(
      'Import production membutuhkan import_database/.env.production yang berisi '
      + 'SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY, SUPABASE_DB_URL, dan '
      + 'CONFIRM_PRODUCTION_IMPORT=YES. File ini tidak boleh di-commit.',
    );
    process.exit(2);
  }

  dotenv.config({ path: productionEnv, quiet: true });
  process.env.IMPORT_TARGET = 'production';
} else {
  dotenv.config({ path: stagingEnv, quiet: true });
  process.env.IMPORT_TARGET = target;
}

const { runImport } = require('./lib/importer');

async function main() {
  const result = await runImport({
    dryRun: args.has('--dry-run') ? true : undefined,
    target,
  });

  process.exitCode = result.exitCode;
}

if (require.main === module) {
  main().catch((error) => {
    console.error(`Import gagal: ${error.message}`);
    process.exitCode = 1;
  });
}

module.exports = { main };
