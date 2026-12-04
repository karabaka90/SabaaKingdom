/**
 * Normalisation du texte arabe pour la reconnaissance des adhkar.
 * Pur (aucune dépendance navigateur) : testable avec `node --test`.
 */

// Signes diacritiques (tashkeel), alef suscrit, marques coraniques.
const DIACRITICS = /[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED]/g;
const TATWEEL = /\u0640/g;
// Tout ce qui n'est pas lettre arabe, latine ou chiffre devient un espace (ponctuation, symboles).
const NON_LETTERS = /[^\u0621-\u063A\u0641-\u064Aa-z0-9 ]/g;

/**
 * Normalise : NFKC (ﷲ → الله), suppression des diacritiques et du tatweel, unification des variantes
 * d'alef / ya / ta marbuta / hamza, variantes persanes (ک ی), ponctuation retirée, espaces compactés.
 */
export function normalizeArabic(text) {
  return String(text ?? '')
    .normalize('NFKC')
    .toLowerCase()
    .replace(DIACRITICS, '')
    .replace(TATWEEL, '')
    .replace(/[أإآٱ]/g, 'ا')
    .replace(/[ىی]/g, 'ي')
    .replace(/ک/g, 'ك')
    .replace(/ة/g, 'ه')
    .replace(/ؤ/g, 'و')
    .replace(/ئ/g, 'ي')
    .replace(NON_LETTERS, ' ')
    .replace(/\s+/g, ' ')
    .trim();
}

/**
 * Forme canonique d'un mot pour la comparaison : le « و » conjonctif initial est ignoré
 * (« وبحمده » ≡ « بحمده », « ولا » ≡ « لا »). Appliquée aux expressions ET aux transcriptions.
 */
export function canonToken(token) {
  return token.length > 2 && token.startsWith('و') ? token.slice(1) : token;
}

/**
 * Découpe en mots normalisés. Un « و » isolé est collé au mot suivant (« و بحمده » → « وبحمده »),
 * ce que les moteurs de dictée produisent fréquemment.
 */
export function tokenize(text) {
  const raw = normalizeArabic(text).split(' ').filter(Boolean);
  const merged = [];
  for (let i = 0; i < raw.length; i += 1) {
    if (raw[i] === 'و' && i + 1 < raw.length) {
      merged.push(canonToken(`و${raw[i + 1]}`));
      i += 1;
    } else {
      merged.push(canonToken(raw[i]));
    }
  }
  return merged;
}
