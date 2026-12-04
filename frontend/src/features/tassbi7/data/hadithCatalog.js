/**
 * Catalogue STATIQUE des hadiths affichés sous les adhkar (embarqué dans le front, 100 % hors ligne).
 *
 * RÈGLES ÉDITORIALES
 *  - Aucun hadith généré, reformulé ou complété : textes arabes repris de Sahih Muslim / Sahih al-Bukhari.
 *  - `isExcerpt: true` quand le texte affiché n'est qu'un extrait d'un hadith plus long.
 *  - Les traductions (`translationFr/En`) sont des traductions du SENS, jamais des citations originales.
 *  - `recommendedDailyCount` : renseigné UNIQUEMENT si la source cite un nombre précis, sinon `null`.
 *    Un « plus de soixante-dix fois » n'est jamais converti en objectif de 70.
 *  - `sourceChecked` : date de la vérification du texte et du numéro sur `sourceUrl`. Une entrée sans cette date n'est
 *    JAMAIS affichée (voir `isDisplayable`).
 *  - `humanReviewed` : passer à `true` UNIQUEMENT après relecture par une personne qualifiée (texte, traductions,
 *    contexte). Tant qu'il vaut `false`, la carte indique que la relecture est en cours.
 *  - Un même hadith n'est stocké qu'une fois ; `relatedDhikrIds` (ci-dessous) et `hadithIds` (dhikrCatalog.js)
 *    sont les deux faces de la même association (cohérence vérifiée par test).
 *  - Les liens (`sourceUrl`) servent uniquement à consulter la source : aucun appel réseau n'est fait au rendu.
 *
 * @typedef {import('../types/tassbi7.types.js').Hadith} Hadith
 */

/** Recueils : noms localisés. */
export const HADITH_COLLECTIONS = {
  muslim: { ar: 'صحيح مسلم', fr: 'Sahih Muslim', en: 'Sahih Muslim' },
  bukhari: { ar: 'صحيح البخاري', fr: 'Sahih al-Bukhari', en: 'Sahih al-Bukhari' },
};

/** Degrés d'authenticité : libellé arabe fixe (« حديث صحيح »). */
export const HADITH_GRADES = {
  sahih: { ar: 'حديث صحيح', fr: 'Authentique (Sahih)', en: 'Authentic (Sahih)' },
};

const CHECKED = '2026-12-04';

/** @type {Hadith[]} */
export const HADITH_CATALOG = [
  {
    id: 'hadith-muslim-2137a',
    arabicText: 'أَحَبُّ الْكَلَامِ إِلَى اللَّهِ أَرْبَعٌ: سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ.',
    translationFr:
      "Les quatre paroles les plus aimées d'Allah sont : Gloire à Allah, Louange à Allah, Il n'y a de divinité digne d'adoration qu'Allah et Allah est le Plus Grand.",
    translationEn:
      'The dearest words to Allah are four: Glory be to Allah, Praise be to Allah, There is no god but Allah, and Allah is the Greatest.',
    narratorAr: 'سمرة بن جندب',
    narratorFr: 'Samura ibn Jundub',
    narratorEn: 'Samura ibn Jundub',
    collection: 'muslim',
    reference: '2137a',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/muslim:2137a',
    isExcerpt: true,
    recommendedDailyCount: null,
    repetitionContext: null,
    scopeNote: null,
    relatedDhikrIds: ['subhan-allah', 'alhamdulillah', 'allahu-akbar', 'la-ilaha-illallah'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
  {
    id: 'hadith-muslim-223',
    arabicText: 'وَالْحَمْدُ لِلَّهِ تَمْلَأُ الْمِيزَانَ.',
    translationFr: 'La parole Alhamdulillah remplit la balance.',
    translationEn: 'Alhamdulillah fills the scale.',
    narratorAr: 'أبو مالك الأشعري',
    narratorFr: 'Abu Malik Al-Ashari',
    narratorEn: 'Abu Malik Al-Ashari',
    collection: 'muslim',
    reference: '223',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/muslim:223',
    isExcerpt: true,
    recommendedDailyCount: null,
    repetitionContext: null,
    scopeNote: null,
    relatedDhikrIds: ['alhamdulillah'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
  {
    id: 'hadith-muslim-2702a',
    arabicText: 'وَإِنِّي لَأَسْتَغْفِرُ اللَّهَ فِي الْيَوْمِ مِائَةَ مَرَّةٍ.',
    translationFr: 'Je demande pardon à Allah cent fois par jour.',
    translationEn: 'I seek forgiveness from Allah a hundred times a day.',
    narratorAr: 'الأغر المزني',
    narratorFr: 'Al-Agharr Al-Muzani',
    narratorEn: 'Al-Agharr Al-Muzani',
    collection: 'muslim',
    reference: '2702a',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/muslim:2702a',
    isExcerpt: true,
    recommendedDailyCount: 100,
    repetitionContext: 'prophetic-practice',
    scopeNote: null,
    relatedDhikrIds: ['astaghfirullah'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
  {
    id: 'hadith-bukhari-6384',
    arabicText: 'قُلْ لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ فَإِنَّهَا كَنْزٌ مِنْ كُنُوزِ الْجَنَّةِ.',
    translationFr:
      'Dis La hawla wa la quwwata illa billah, car cette parole est un trésor parmi les trésors du Paradis.',
    translationEn: 'Say: La hawla wa la quwwata illa billah, for it is one of the treasures of Paradise.',
    narratorAr: 'أبو موسى الأشعري',
    narratorFr: 'Abu Musa Al-Ashari',
    narratorEn: 'Abu Musa Al-Ashari',
    collection: 'bukhari',
    reference: '6384',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/bukhari:6384',
    isExcerpt: true,
    recommendedDailyCount: null,
    repetitionContext: null,
    scopeNote: null,
    relatedDhikrIds: ['la-hawla'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
  {
    id: 'hadith-bukhari-6405',
    arabicText:
      'مَنْ قَالَ سُبْحَانَ اللَّهِ وَبِحَمْدِهِ فِي يَوْمٍ مِائَةَ مَرَّةٍ حُطَّتْ خَطَايَاهُ، وَإِنْ كَانَتْ مِثْلَ زَبَدِ الْبَحْرِ.',
    translationFr:
      "Celui qui prononce Subhan Allah wa bihamdihi cent fois dans une journée voit ses péchés effacés, même s'ils sont aussi nombreux que l'écume de la mer.",
    translationEn:
      'Whoever says "Subhan Allah wa bihamdihi" a hundred times in a day, his sins are wiped away, even if they are like the foam of the sea.',
    narratorAr: 'أبو هريرة',
    narratorFr: 'Abu Hurayra',
    narratorEn: 'Abu Hurayra',
    collection: 'bukhari',
    reference: '6405',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/bukhari:6405',
    isExcerpt: false,
    recommendedDailyCount: 100,
    repetitionContext: 'stated-in-hadith',
    scopeNote: null,
    relatedDhikrIds: ['subhan-allah-wa-bihamdih'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
  {
    id: 'hadith-bukhari-6406',
    arabicText:
      'كَلِمَتَانِ خَفِيفَتَانِ عَلَى اللِّسَانِ، ثَقِيلَتَانِ فِي الْمِيزَانِ، حَبِيبَتَانِ إِلَى الرَّحْمَنِ: سُبْحَانَ اللَّهِ الْعَظِيمِ، سُبْحَانَ اللَّهِ وَبِحَمْدِهِ.',
    translationFr:
      "Deux paroles faciles à prononcer, lourdes dans la balance et aimées du Tout Miséricordieux : Subhan Allah Al-Adhim et Subhan Allah wa bihamdihi.",
    translationEn:
      'Two words that are light on the tongue, heavy in the scale, and beloved to the Most Merciful: Subhan Allah al-Adhim and Subhan Allah wa bihamdihi.',
    narratorAr: 'أبو هريرة',
    narratorFr: 'Abu Hurayra',
    narratorEn: 'Abu Hurayra',
    collection: 'bukhari',
    reference: '6406',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/bukhari:6406',
    isExcerpt: false,
    recommendedDailyCount: null,
    repetitionContext: null,
    scopeNote: null,
    relatedDhikrIds: ['subhan-allah-al-azim', 'subhan-allah-wa-bihamdih', 'subhan-allah-bihamdih-al-azim'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
  {
    id: 'hadith-bukhari-6307',
    arabicText: 'وَاللَّهِ إِنِّي لَأَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ فِي الْيَوْمِ أَكْثَرَ مِنْ سَبْعِينَ مَرَّةً.',
    translationFr:
      'Par Allah, je demande pardon à Allah et me repens auprès de Lui plus de soixante-dix fois par jour.',
    translationEn: 'By Allah, I seek forgiveness from Allah and repent to Him more than seventy times a day.',
    narratorAr: 'أبو هريرة',
    narratorFr: 'Abu Hurayra',
    narratorEn: 'Abu Hurayra',
    collection: 'bukhari',
    reference: '6307',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/bukhari:6307',
    isExcerpt: false,
    // « plus de soixante-dix fois » : indication de fréquence, PAS un objectif de 70.
    recommendedDailyCount: null,
    repetitionContext: 'prophetic-practice',
    scopeNote: null,
    relatedDhikrIds: ['astaghfirullah-wa-atubu'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
  {
    id: 'hadith-muslim-408',
    arabicText: 'مَنْ صَلَّى عَلَيَّ وَاحِدَةً صَلَّى اللَّهُ عَلَيْهِ عَشْرًا.',
    translationFr: 'Celui qui prie sur moi une fois, Allah prie sur lui dix fois.',
    translationEn: 'Whoever sends blessings upon me once, Allah sends blessings upon him ten times.',
    narratorAr: 'أبو هريرة',
    narratorFr: 'Abu Hurayra',
    narratorEn: 'Abu Hurayra',
    collection: 'muslim',
    reference: '408',
    authenticity: 'sahih',
    sourceUrl: 'https://sunnah.com/muslim:408',
    isExcerpt: false,
    recommendedDailyCount: null,
    repetitionContext: null,
    // Mérite GÉNÉRAL de la prière sur le Prophète ﷺ : ne prescrit pas une formule unique.
    scopeNote: 'general-salat',
    relatedDhikrIds: ['salat-nabi'],
    sourceChecked: CHECKED,
    humanReviewed: false,
  },
];

const BY_ID = new Map(HADITH_CATALOG.map((h) => [h.id, h]));

export function getHadith(id) {
  return BY_ID.get(id) ?? null;
}

/** Un hadith n'est affiché que si sa source a été vérifiée (texte + numéro) : jamais de mérite non confirmé. */
export function isDisplayable(hadith) {
  return Boolean(hadith && hadith.sourceChecked && hadith.sourceUrl && hadith.reference && hadith.arabicText);
}

/** Hadiths affichables d'un dhikr, dans l'ordre déclaré par `dhikr.hadithIds`. */
export function hadithsForDhikr(dhikr) {
  return (dhikr?.hadithIds ?? []).map(getHadith).filter(isDisplayable);
}

export function hadithTranslation(hadith, language) {
  if (language === 'ENGLISH') return hadith.translationEn;
  if (language === 'ARABIC') return '';
  return hadith.translationFr;
}

export function hadithNarrator(hadith, language) {
  if (language === 'ENGLISH') return hadith.narratorEn;
  if (language === 'ARABIC') return hadith.narratorAr;
  return hadith.narratorFr;
}

export function collectionName(hadith, language) {
  const c = HADITH_COLLECTIONS[hadith.collection];
  if (!c) return hadith.collection;
  return language === 'ENGLISH' ? c.en : language === 'ARABIC' ? c.ar : c.fr;
}
