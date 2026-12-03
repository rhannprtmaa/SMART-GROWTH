'use strict';

const path = require('node:path');
require('dotenv').config({ path: path.resolve(__dirname, '.env'), quiet: true });

const { runImport } = require('./lib/importer');

async function main() {
  const args = new Set(process.argv.slice(2));
  const result = await runImport({
    dryRun: args.has('--dry-run') ? true : undefined,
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
