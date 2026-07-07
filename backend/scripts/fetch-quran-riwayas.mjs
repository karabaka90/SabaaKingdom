import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const outDir = path.join(__dirname, '../src/main/resources/quran');

const EDITIONS = [
  { riwaya: 'HAFS', apiId: 'quran-hafs', file: 'hafs-full.json' },
  { riwaya: 'WARSH', apiId: 'quran-warsh', file: 'warsh-full.json' },
];

const FR_NAMES = JSON.parse(
  fs.readFileSync(path.join(outDir, 'qaloon-full.json'), 'utf8')
).surahs.reduce((acc, s) => {
  acc[s.number] = s.nameFr ?? null;
  return acc;
}, {});

async function fetchEdition(apiId) {
  const res = await fetch(`https://api.qurani.ai/gw/qh/v1/quran/${apiId}`);
  if (!res.ok) throw new Error(`Fetch failed ${apiId}: ${res.status}`);
  const json = await res.json();
  return json.data;
}

for (const edition of EDITIONS) {
  const data = await fetchEdition(edition.apiId);
  const payload = {
    riwaya: edition.riwaya,
    edition: `qurani.ai ${edition.apiId}`,
    surahs: data.surahs.map((s) => ({
      number: s.number,
      nameAr: s.name,
      nameEn: s.englishName,
      nameFr: FR_NAMES[s.number] ?? null,
      revelationType: s.revelationType,
      verses: s.ayahs.map((a) => ({
        ayah: a.numberInSurah,
        text: a.text.replace(/\uFEFF/g, ''),
      })),
    })),
  };
  fs.writeFileSync(path.join(outDir, edition.file), JSON.stringify(payload));
  console.log(`Wrote ${edition.file} (${payload.surahs.length} surahs)`);
}
