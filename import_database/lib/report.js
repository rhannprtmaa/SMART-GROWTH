'use strict';

const fs = require('node:fs/promises');
const path = require('node:path');
const { formatWitaTimestamp } = require('./validation');

const REVIEW_SECTIONS = [
  'invalidRows',
  'childrenWithoutParent',
  'invalidBirthDates',
  'duplicateNiks',
  'outOfRangeValues',
  'skippedDuplicates',
  'orphanMeasurements',
  'validationWarnings',
];

function createReport(options) {
  return {
    mode: options.mode,
    target: options.target,
    startedAt: options.startedAt.toISOString(),
    finishedAt: null,
    files: {
      family: options.familyFile ?? null,
      measurements: options.measurementsFile ?? null,
    },
    counts: {
      rows: {
        family: 0,
        measurements: 0,
      },
      parents: {
        created: 0,
        linked: 0,
        skipped: 0,
        failed: 0,
      },
      children: {
        created: 0,
        updated: 0,
        skipped: 0,
        review: 0,
        failed: 0,
      },
      measurements: {
        created: 0,
        skippedExisting: 0,
        skippedDuplicate: 0,
        review: 0,
        failed: 0,
      },
    },
    totals: {
      before: null,
      after: null,
    },
    review: Object.fromEntries(REVIEW_SECTIONS.map((section) => [section, []])),
    errors: [],
    notes: [],
    fatal: null,
  };
}

function addReview(report, section, entry) {
  if (!report.review[section]) {
    report.review[section] = [];
  }

  report.review[section].push(entry);
}

function addError(report, stage, row, message, ref = null) {
  report.errors.push({
    row,
    stage,
    message,
    ref,
  });
}

function addNote(report, note) {
  report.notes.push(note);
}

function statusFor(report) {
  if (report.fatal || report.errors.length > 0) {
    return 'GAGAL';
  }

  const reviewCount = REVIEW_SECTIONS
    .reduce((total, section) => total + (report.review[section]?.length ?? 0), 0);

  return reviewCount > 0 ? 'BERHASIL DENGAN CATATAN' : 'BERHASIL';
}

function finalized(report, finishedAt) {
  report.finishedAt = finishedAt.toISOString();
  report.status = statusFor(report);
  return report;
}

function tableRow(label, bucket, extra = {}) {
  return `| ${label} | ${bucket.created ?? 0} | ${extra.linked ?? bucket.linked ?? '-'} | ${bucket.skipped ?? 0} | ${bucket.review ?? '-'} | ${bucket.failed ?? 0} |`;
}

function renderEntries(entries) {
  if (!entries.length) {
    return '_Tidak ada._';
  }

  return entries
    .map((entry) => {
      const row = entry.row ? `Baris ${entry.row}` : 'Tanpa baris';
      const ref = entry.ref ? ` (${entry.ref})` : '';
      return `- ${row}${ref}: ${entry.message}`;
    })
    .join('\n');
}

function buildMarkdown(report) {
  const lines = [];
  lines.push('# Laporan Import Data Lama');
  lines.push('');
  lines.push(`- **Status:** ${report.status}`);
  lines.push(`- **Mode:** ${report.mode === 'dry-run' ? 'DRY RUN (tidak menulis data)' : 'LIVE'}`);
  lines.push(`- **Target:** ${report.target}`);
  lines.push(`- **Mulai:** ${report.startedAt}`);
  lines.push(`- **Selesai:** ${report.finishedAt ?? '-'}`);
  lines.push(`- **CSV utama:** ${report.files.family ?? '-'}`);
  lines.push(`- **CSV pengukuran:** ${report.files.measurements ?? '-'}`);
  lines.push('');
  lines.push('## Ringkasan');

  if (report.totals.before && report.totals.after) {
    lines.push('');
    lines.push('| Tabel | Sebelum | Sesudah |');
    lines.push('|---|---:|---:|');
    lines.push(`| users | ${report.totals.before.users} | ${report.totals.after.users} |`);
    lines.push(`| children | ${report.totals.before.children} | ${report.totals.after.children} |`);
    lines.push(`| measurements | ${report.totals.before.measurements} | ${report.totals.after.measurements} |`);
  }

  lines.push('');
  lines.push('| Tahap | Dibuat | Ditautkan | Dilewati | Perlu review | Gagal |');
  lines.push('|---|---:|---:|---:|---:|---:|');
  lines.push(tableRow('Orang tua', report.counts.parents));
  lines.push(tableRow('Anak', report.counts.children));
  lines.push(tableRow('Pengukuran', report.counts.measurements));

  lines.push('');
  lines.push('## Perlu Review');
  lines.push('');
  lines.push('### Baris tidak valid');
  lines.push(renderEntries(report.review.invalidRows));
  lines.push('');
  lines.push('### Anak tanpa orang tua');
  lines.push(renderEntries(report.review.childrenWithoutParent));
  lines.push('');
  lines.push('### Tanggal lahir kosong/tidak valid');
  lines.push(renderEntries(report.review.invalidBirthDates));
  lines.push('');
  lines.push('### NIK duplikat atau tidak valid');
  lines.push(renderEntries(report.review.duplicateNiks));
  lines.push('');
  lines.push('### Nilai BB/TB/LK/LILA di luar rentang');
  lines.push(renderEntries(report.review.outOfRangeValues));
  lines.push('');
  lines.push('### Baris duplikat yang dilewati');
  lines.push(renderEntries(report.review.skippedDuplicates));
  lines.push('');
  lines.push('### Pengukuran tanpa anak');
  lines.push(renderEntries(report.review.orphanMeasurements));
  lines.push('');
  lines.push('### Peringatan validasi');
  lines.push(renderEntries(report.review.validationWarnings));

  lines.push('');
  lines.push('## Error');
  lines.push('');
  if (report.fatal) {
    lines.push(`- **Fatal:** ${report.fatal.message}`);
  }
  lines.push(renderEntries(report.errors));

  lines.push('');
  lines.push('## Catatan');
  lines.push('');
  if (report.notes.length) {
    for (const note of report.notes) {
      lines.push(`- ${note}`);
    }
  } else {
    lines.push('_Tidak ada._');
  }

  lines.push('');
  return `${lines.join('\n')}\n`;
}

async function writeReport(report, reportDir) {
  await fs.mkdir(reportDir, { recursive: true });

  const stamp = formatWitaTimestamp(new Date(report.startedAt));
  const suffix = report.mode === 'dry-run' ? 'dry-run' : 'live';
  const baseName = `import-${stamp}-${suffix}`;
  const jsonPath = path.join(reportDir, `${baseName}.json`);
  const markdownPath = path.join(reportDir, `${baseName}.md`);

  await fs.writeFile(jsonPath, `${JSON.stringify(report, null, 2)}\n`, 'utf8');
  await fs.writeFile(markdownPath, buildMarkdown(report), 'utf8');

  return { jsonPath, markdownPath };
}

function printSummary(report, logger = console) {
  const { counts } = report;
  logger.log('');
  logger.log(`Status import : ${report.status}`);
  logger.log(`Mode          : ${report.mode === 'dry-run' ? 'DRY RUN' : 'LIVE'} (${report.target})`);
  logger.log(`Orang tua     : dibuat ${counts.parents.created}, ditautkan ${counts.parents.linked}, dilewati ${counts.parents.skipped}, gagal ${counts.parents.failed}`);
  logger.log(`Anak          : dibuat ${counts.children.created}, diperbarui ${counts.children.updated}, dilewati ${counts.children.skipped}, review ${counts.children.review}, gagal ${counts.children.failed}`);
  logger.log(`Pengukuran    : dibuat ${counts.measurements.created}, sudah ada ${counts.measurements.skippedExisting}, duplikat ${counts.measurements.skippedDuplicate}, review ${counts.measurements.review}, gagal ${counts.measurements.failed}`);

  const reviewCount = REVIEW_SECTIONS
    .reduce((total, section) => total + (report.review[section]?.length ?? 0), 0);
  if (reviewCount > 0) {
    logger.log(`Perlu review  : ${reviewCount} item, lihat laporan`);
  }

  if (report.errors.length > 0) {
    logger.log(`Error         : ${report.errors.length} item, lihat laporan`);
  }

  if (report.fatal) {
    logger.error(`Fatal         : ${report.fatal.message}`);
  }
}

module.exports = {
  addError,
  addNote,
  addReview,
  buildMarkdown,
  createReport,
  finalized,
  printSummary,
  writeReport,
};
