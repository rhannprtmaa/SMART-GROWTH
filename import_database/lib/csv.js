'use strict';

const fs = require('node:fs');
const csv = require('csv-parser');

function readCsv(filePath) {
  return new Promise((resolve, reject) => {
    const rows = [];
    let settled = false;

    const fail = (error) => {
      if (settled) {
        return;
      }

      settled = true;
      reject(error);
    };

    fs.createReadStream(filePath)
      .on('error', fail)
      .pipe(csv({
        mapHeaders: ({ header }) => header.replace(/^\uFEFF/, '').trim(),
      }))
      .on('data', (row) => rows.push(row))
      .on('error', fail)
      .on('end', () => {
        if (settled) {
          return;
        }

        settled = true;
        resolve(rows);
      });
  });
}

module.exports = { readCsv };
