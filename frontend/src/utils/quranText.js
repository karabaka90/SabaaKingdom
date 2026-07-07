const WORD_SPLIT = /\s+/;

/** Aperçu d’un verset pour les listes déroulantes (max 10 mots). */
export function versePreview(text, maxWords = 10) {
  if (!text || typeof text !== 'string') return '';
  const cleaned = text.replace(/\uFEFF/g, '').trim();
  const words = cleaned.split(WORD_SPLIT).filter(Boolean);
  if (words.length <= maxWords) {
    return cleaned;
  }
  return `${words.slice(0, maxWords).join(' ')}…`;
}

/** Libellé liste déroulante : numéro + aperçu du verset (RTL). */
export function verseSelectLabel(ayahNumber, text, maxWords = 10) {
  const preview = versePreview(text, maxWords);
  if (!preview) return String(ayahNumber);
  return `${ayahNumber}\u00a0${preview}`;
}
