'use strict';

const assert = require('node:assert/strict');
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const test = require('node:test');

const { runImport } = require('../lib/importer');
const { MemoryStore } = require('../lib/store');
const {
  normalizeGender,
  normalizeNik,
  parseNumber,
  parseTimestamp,
  toWitaDate,
} = require('../lib/validation');

const FAMILY_HEADER = [
  'parent_email',
  'mom_name',
  'parent_nik',
  'father_name',
  'phone',
  'address',
  'child_name',
  'child_birth',
  'child_nik',
  'child_no',
  'child_gender',
  'weightKg',
  'heightCm',
  'headCm',
  'armCm',
  'child_created_at',
].join(',');

const PARENT_NIK = '3201010101010001';
const CHILD_NIK = '3201010101010002';

function tempDir() {
  return fs.mkdtempSync(path.join(os.tmpdir(), 'smart-growth-import-'));
}

function writeCsv(dir, name, header, rows) {
  const filePath = path.join(dir, name);
  fs.writeFileSync(filePath, `${[header, ...rows].join('\n')}\n`, 'utf8');
  return filePath;
}

function captureLogger() {
  const lines = [];
  return {
    lines,
    log: (...args) => lines.push(args.join(' ')),
    error: (...args) => lines.push(args.join(' ')),
  };
}

function baseFamilyRow(overrides = {}) {
  const values = {
    parent_email: 'siti@example.com',
    mom_name: 'Siti Aminah',
    parent_nik: PARENT_NIK,
    father_name: 'Budi',
    phone: '081234567890',
    address: 'Bontoulu',
    child_name: 'Ani',
    child_birth: '2024-01-15',
    child_nik: CHILD_NIK,
    child_no: '1',
    child_gender: 'P',
    weightKg: '9.5',
    heightCm: '75',
    headCm: '44',
    armCm: '15',
    child_created_at: '2024-01-20T00:00:00+08:00',
    ...overrides,
  };

  return [
    values.parent_email,
    values.mom_name,
    values.parent_nik,
    values.father_name,
    values.phone,
    values.address,
    values.child_name,
    values.child_birth,
    values.child_nik,
    values.child_no,
    values.child_gender,
    values.weightKg,
    values.heightCm,
    values.headCm,
    values.armCm,
    values.child_created_at,
  ].join(',');
}

async function runFixture(options = {}) {
  const dir = options.dir ?? tempDir();
  const familyPath = writeCsv(
    dir,
    'family.csv',
    FAMILY_HEADER,
    options.familyRows ?? [baseFamilyRow()],
  );
  const measurementPath = options.measurementRows
    ? writeCsv(
      dir,
      'measurements.csv',
      options.measurementHeader ?? 'child_nik,measure_date,weightKg,heightCm,headCm,armCm,created_at',
      options.measurementRows,
    )
    : null;
  const logger = options.logger ?? captureLogger();

  const result = await runImport({
    cwd: dir,
    csvPath: familyPath,
    measurementsCsvPath: measurementPath,
    dryRun: options.dryRun ?? false,
    env: options.env ?? {},
    logger,
    reportDir: path.join(dir, 'reports'),
    store: options.store,
    target: options.target,
    writeReport: options.writeReport ?? false,
  });

  return { dir, logger, result };
}

test('import live membuat parent, anak verified, dan measurement migration', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    measurementRows: [
      `3201010101010002,2026-01-01T16:30:00Z,10.1,78,45,15.5,2026-01-01T16:30:00Z`,
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(result.report.status, 'BERHASIL');
  assert.equal(result.report.counts.parents.created, 1);
  assert.equal(result.report.counts.children.created, 1);
  assert.equal(result.report.counts.measurements.created, 1);

  assert.equal(store.users.length, 1);
  assert.equal(store.users[0].email, 'siti@example.com');
  assert.equal(store.users[0].role, 'Parent');
  assert.equal(store.users[0].is_example_email, false);

  assert.equal(store.children.length, 1);
  assert.equal(store.children[0].validation_status, 'verified');
  assert.equal(store.children[0].verification_note, 'import');
  assert.ok(store.children[0].verified_at);
  assert.equal(store.children[0].nik, CHILD_NIK);
  assert.equal(store.children[0].created_at, '2024-01-19T16:00:00.000Z');

  assert.equal(store.measurements.length, 1);
  assert.equal(store.measurements[0].source, 'migration');
  assert.equal(store.measurements[0].measure_date, '2026-01-02');
  assert.equal(store.measurements[0].measured_at, '2026-01-02');
  assert.equal(store.measurements[0].measured_by, null);
  assert.equal(store.measurements[0].created_at, '2026-01-01T16:30:00.000Z');

  assert.deepEqual(result.report.totals.before, {
    users: 0,
    children: 0,
    measurements: 0,
  });
  assert.deepEqual(result.report.totals.after, {
    users: 1,
    children: 1,
    measurements: 1,
  });
});

test('import ulang idempotent dan melaporkan baris yang dilewati', async () => {
  const store = new MemoryStore();
  const measurementRows = [
    '3201010101010002,2026-01-02,10.1,78,45,15.5,2026-01-02T03:00:00Z',
  ];

  const first = await runFixture({ store, measurementRows });
  assert.equal(first.result.exitCode, 0);

  const second = await runFixture({ store, measurementRows });
  assert.equal(second.result.exitCode, 0);
  assert.equal(store.users.length, 1);
  assert.equal(store.children.length, 1);
  assert.equal(store.measurements.length, 1);
  assert.equal(second.result.report.counts.parents.created, 0);
  assert.equal(second.result.report.counts.parents.skipped, 1);
  assert.equal(second.result.report.counts.children.created, 0);
  assert.equal(second.result.report.counts.children.skipped, 1);
  assert.equal(second.result.report.counts.measurements.created, 0);
  assert.equal(second.result.report.counts.measurements.skippedExisting, 1);
});

test('dry run tidak menulis ke store dan tidak menyentuh database', async () => {
  const externalStore = new MemoryStore();
  const { result } = await runFixture({
    dryRun: true,
    measurementRows: [
      '3201010101010002,2026-01-02,10.1,78,45,15.5',
    ],
    store: externalStore,
  });

  assert.equal(result.exitCode, 0);
  assert.equal(result.report.mode, 'dry-run');
  assert.equal(result.report.counts.parents.created, 1);
  assert.equal(result.report.counts.children.created, 1);
  assert.equal(result.report.counts.measurements.created, 1);
  assert.equal(externalStore.users.length, 0);
  assert.equal(externalStore.children.length, 0);
  assert.equal(externalStore.measurements.length, 0);
  assert.equal(result.report.totals.before, null);
  assert.equal(result.report.totals.after, null);
});

test('duplikat pengukuran memakai baris paling baru dan mencatat yang dilewati', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    measurementHeader: 'child_nik,measured_at,weightKg,heightCm',
    measurementRows: [
      '3201010101010002,2026-01-02T08:00:00+08:00,9.5,75',
      '3201010101010002,2026-01-02T09:00:00+08:00,10.5,78',
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.measurements.length, 1);
  assert.equal(store.measurements[0].weightKg, 10.5);
  assert.equal(result.report.counts.measurements.skippedDuplicate, 1);
  assert.equal(result.report.review.skippedDuplicates.length, 1);
});

test('baris anak tidak valid tidak menggagalkan batch', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    familyRows: [
      baseFamilyRow({ child_name: 'Rusak', child_birth: '2024-13-40', child_nik: '' }),
      baseFamilyRow({ child_name: 'Benar', child_birth: '2024-02-10', child_nik: '3201010101010003' }),
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.children.length, 1);
  assert.equal(store.children[0].name, 'Benar');
  assert.equal(result.report.counts.children.created, 1);
  assert.equal(result.report.counts.children.review, 1);
  assert.ok(result.report.review.invalidBirthDates.length >= 1);
});

test('pengukuran tanpa anak masuk laporan orphan, bukan error fatal', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    measurementRows: [
      '9999999999999999,2026-01-02,10.1,78,45,15.5',
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.measurements.length, 0);
  assert.equal(result.report.counts.measurements.review, 1);
  assert.equal(result.report.review.orphanMeasurements.length, 1);
});

test('email turunan dipakai saat CSV tidak punya parent_email', async () => {
  const store = new MemoryStore();
  const header = FAMILY_HEADER
    .split(',')
    .filter((column) => column !== 'parent_email')
    .join(',');
  const family = baseFamilyRow()
    .split(',')
    .filter((_, index) => index !== 0)
    .join(',');
  const dir = tempDir();
  const familyPath = writeCsv(dir, 'family.csv', header, [family]);
  const measurementPath = writeCsv(
    dir,
    'measurements.csv',
    'parent_email,child_name,child_birth,measure_date,weightKg,heightCm',
    ['siti.aminah@bontoulu.com,Ani,2024-01-15,2026-01-02,9.5,75'],
  );

  const result = await runImport({
    cwd: dir,
    csvPath: familyPath,
    measurementsCsvPath: measurementPath,
    dryRun: false,
    env: {},
    logger: captureLogger(),
    reportDir: path.join(dir, 'reports'),
    store,
    writeReport: false,
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.users[0].email, 'siti.aminah@bontoulu.com');
  assert.equal(store.users[0].is_example_email, true);
  assert.equal(store.measurements.length, 1);
});

test('nilai lingkar kepala di luar rentang dilaporkan tetapi pengukuran tetap masuk', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    measurementRows: [
      '3201010101010002,2026-01-02,10.1,78,100,15.5',
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.measurements.length, 1);
  assert.equal(store.measurements[0].headCm, null);
  assert.equal(result.report.review.outOfRangeValues.length, 1);
  assert.equal(result.report.status, 'BERHASIL DENGAN CATATAN');
});

test('laporan tidak memuat NIK/email lengkap dan tidak memakai password default lama', async () => {
  const dir = tempDir();
  const logger = captureLogger();
  const { result } = await runFixture({
    dir,
    logger,
    measurementRows: [
      '3201010101010002,2026-01-02,10.1,78,45,15.5',
    ],
    store: new MemoryStore(),
    writeReport: true,
  });

  assert.equal(result.exitCode, 0);
  const reportText = [
    fs.readFileSync(result.reportPaths.jsonPath, 'utf8'),
    fs.readFileSync(result.reportPaths.markdownPath, 'utf8'),
    logger.lines.join('\n'),
  ].join('\n');

  assert.ok(!reportText.includes(CHILD_NIK));
  assert.ok(!reportText.includes('siti@example.com'));
  assert.ok(!reportText.includes('dusunbontoulu'));
  assert.match(
    fs.readFileSync(result.reportPaths.markdownPath, 'utf8'),
    /Laporan Import Data Lama/,
  );

  for (const file of ['import.js', 'lib/importer.js', 'lib/store.js']) {
    const source = fs.readFileSync(path.resolve(__dirname, '..', file), 'utf8');
    assert.ok(!source.includes('dusunbontoulu'), `${file} masih memakai password default`);
  }
});

test('kegagalan tulis kritis menghasilkan exit code 1', async () => {
  const store = new MemoryStore();
  store.insertUser = async () => {
    throw new Error('database menolak insert');
  };

  const { result } = await runFixture({ store });

  assert.equal(result.exitCode, 1);
  assert.equal(result.report.status, 'GAGAL');
  assert.equal(result.report.counts.parents.failed, 1);
  assert.equal(result.report.counts.children.failed, 1);
  assert.equal(result.report.errors.length, 1);
});

test('measure_date memakai created_at bila kolom tanggal pengukuran tidak ada', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    measurementHeader: 'child_nik,created_at,weightKg,heightCm',
    measurementRows: [
      '3201010101010002,2026-01-01T16:30:00Z,9.5,75',
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.measurements.length, 1);
  assert.equal(store.measurements[0].measure_date, '2026-01-02');
  assert.equal(store.measurements[0].measured_at, '2026-01-02');
});

test('tanggal tanpa jam di CSV ditafsirkan sebagai tengah malam WITA', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    familyRows: [
      baseFamilyRow({ child_created_at: '2024-01-20' }),
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.children[0].created_at, '2024-01-19T16:00:00.000Z');
});

test('profile orang tua dicocokkan lewat NIK lebih dulu daripada email', async () => {
  const store = new MemoryStore();
  store.authUsers.push({ id: 'auth-lama', email: 'lama@example.com' });
  store.users.push({
    id_users: 'auth-lama',
    email: 'lama@example.com',
    name: 'Siti Aminah',
    nik: PARENT_NIK,
  });

  const { result } = await runFixture({
    store,
    familyRows: [
      baseFamilyRow({ parent_email: 'baru@example.com' }),
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.users.length, 1);
  assert.equal(store.users[0].email, 'lama@example.com');
  assert.equal(store.children.length, 1);
  assert.equal(store.children[0].users_id, 'auth-lama');
  assert.equal(result.report.counts.parents.skipped, 1);
});

test('baris pengukuran tidak valid tidak menggagalkan baris lain', async () => {
  const store = new MemoryStore();
  const { result } = await runFixture({
    store,
    measurementRows: [
      '3201010101010002,2026-01-02,,',
      '3201010101010002,2026-01-03,10.2,79',
    ],
  });

  assert.equal(result.exitCode, 0);
  assert.equal(store.measurements.length, 1);
  assert.equal(store.measurements[0].measure_date, '2026-01-03');
  assert.equal(result.report.counts.measurements.review, 1);
  assert.equal(result.report.counts.measurements.created, 1);
});

test('import production dry-run tetap diizinkan tanpa konfirmasi tulis', async () => {
  const { result } = await runFixture({
    target: 'production',
    dryRun: true,
  });

  assert.equal(result.exitCode, 0);
  assert.equal(result.report.target, 'production');
  assert.equal(result.report.mode, 'dry-run');
});

test('import production diblokir tanpa konfirmasi eksplisit', async () => {
  const logger = captureLogger();
  const result = await runImport({
    cwd: tempDir(),
    env: { IMPORT_TARGET: 'production' },
    logger,
    writeReport: false,
  });

  assert.equal(result.exitCode, 2);
  assert.equal(result.report, null);
  assert.ok(logger.lines.join('\n').includes('CONFIRM_PRODUCTION_IMPORT'));
});

test('util tanggal WITA dan validasi dasar', () => {
  assert.equal(toWitaDate('2026-01-01T16:30:00Z'), '2026-01-02');
  assert.equal(toWitaDate('02/01/2026'), '2026-01-02');
  assert.equal(toWitaDate('2026-01-02T08:00:00'), '2026-01-02');
  assert.equal(normalizeNik('3201 0101 0101 0001').value, PARENT_NIK);
  assert.equal(normalizeNik('123').valid, false);
  assert.equal(normalizeGender('Perempuan').value, 'P');
  assert.equal(normalizeGender('Laki-laki').value, 'L');
  assert.equal(parseNumber('9,5'), 9.5);
  assert.equal(parseNumber('75 cm'), 75);
  assert.equal(parseTimestamp('2024-01-20'), '2024-01-19T16:00:00.000Z');
});
