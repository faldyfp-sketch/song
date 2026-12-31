// Memutuskan apakah usulan kriteria boleh digabungkan tanpa persetujuan manual.
// Pakai: node cek-usulan.mjs <rules.json sekarang> <rules.json usulan> <daftar berkas yang berubah>
import { readFileSync } from "node:fs";
import { isDeepStrictEqual } from "node:util";

const [currentPath, proposedPath, filesPath] = process.argv.slice(2);
const current = JSON.parse(readFileSync(currentPath, "utf8"));
const proposed = JSON.parse(readFileSync(proposedPath, "utf8"));
const files = readFileSync(filesPath, "utf8").split("\n").map((f) => f.trim()).filter(Boolean);

const MAX_NEW_ITEMS = 40;
const problems = [];

if (files.length !== 1 || files[0] !== "rules/rules.json") {
  problems.push("hanya rules/rules.json yang boleh berubah");
}
if (proposed.version !== current.version + 1) problems.push("version harus naik tepat 1");
if (!isDeepStrictEqual(proposed.points, current.points)) {
  problems.push("perubahan points perlu persetujuan pemilik");
}
for (const key of ["knownBad", "combos", "imitatedNames", "imitatedExactNames"]) {
  if (proposed[key].length - current[key].length > MAX_NEW_ITEMS) {
    problems.push(`terlalu banyak tambahan pada ${key}`);
  }
  if (proposed[key].length < current[key].length) problems.push(`isi ${key} berkurang`);
}

if (problems.length > 0) {
  console.error("Perlu diperiksa pemilik: " + problems.join("; "));
  process.exit(1);
}
console.log("Usulan boleh digabungkan otomatis.");