/**
 * Catalogue STATIQUE des adhkar du compteur (aucune table en base).
 * Les identifiants sont stables et partagés avec le backend (liste blanche `Tassbi7Text.DHIKR_IDS`).
 *
 * `goal` : objectif PERSONNEL par défaut (anneau du compteur), jamais présenté comme une prescription religieuse.
 * Les repères religieux chiffrés viennent exclusivement de `hadithCatalog.js` (`recommendedDailyCount`).
 * `hadithIds` : hadiths associés (voir `hadithCatalog.js`) ; ne modifie ni les identifiants ni le moteur vocal.
 * `variants` : formes que le moteur vocal peut rencontrer (graphies, ajouts courants). Elles sont normalisées
 * par le moteur : diacritiques, alef, ya, ta marbuta et « و » conjonctif sont ignorés.
 *
 * @typedef {import('../types/tassbi7.types.js').DhikrDefinition} DhikrDefinition
 * @type {DhikrDefinition[]}
 */
export const DHIKR_CATALOG = [
  {
    id: 'subhan-allah',
    hadithIds: ['hadith-muslim-2137a'],
    ar: 'سُبْحَانَ اللَّهِ',
    translit: 'Subḥān Allāh',
    fr: 'Gloire à Allah',
    en: 'Glory be to Allah',
    category: 'general',
    goal: 33,
    variants: ['سبحان الله', 'سبحان اله', 'سبحان لله', 'سبحانالله'],
  },
  {
    id: 'alhamdulillah',
    hadithIds: ['hadith-muslim-2137a', 'hadith-muslim-223'],
    ar: 'الْحَمْدُ لِلَّهِ',
    translit: 'Al-ḥamdu lillāh',
    fr: 'Louange à Allah',
    en: 'All praise is due to Allah',
    category: 'general',
    goal: 33,
    variants: ['الحمد لله', 'الحمد لله رب العالمين', 'الحمدلله', 'الحمد للّه'],
  },
  {
    id: 'allahu-akbar',
    hadithIds: ['hadith-muslim-2137a'],
    ar: 'اللَّهُ أَكْبَرُ',
    translit: 'Allāhu akbar',
    fr: 'Allah est le Plus Grand',
    en: 'Allah is the Greatest',
    category: 'general',
    goal: 34,
    variants: ['الله اكبر', 'الله الاكبر', 'اللهاكبر'],
  },
  {
    id: 'astaghfirullah',
    hadithIds: ['hadith-muslim-2702a'],
    ar: 'أَسْتَغْفِرُ اللَّهَ',
    translit: 'Astaghfirullāh',
    fr: "Je demande pardon à Allah",
    en: 'I seek forgiveness from Allah',
    category: 'istighfar',
    goal: null,
    variants: ['استغفر الله', 'استغفر الله العظيم', 'استغفر اله', 'استغفرالله'],
  },
  {
    id: 'la-ilaha-illallah',
    hadithIds: ['hadith-muslim-2137a'],
    ar: 'لَا إِلَهَ إِلَّا اللَّهُ',
    translit: 'Lā ilāha illā Allāh',
    fr: "Il n'y a de divinité qu'Allah",
    en: 'There is no god but Allah',
    category: 'general',
    goal: null,
    variants: ['لا اله الا الله', 'لا اله الا اله', 'لا اله الا الله وحده لا شريك له'],
  },
  {
    id: 'la-hawla',
    hadithIds: ['hadith-bukhari-6384'],
    ar: 'لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ',
    translit: 'Lā ḥawla wa lā quwwata illā billāh',
    fr: "Il n'y a de force ni de puissance qu'en Allah",
    en: 'There is no might nor power except with Allah',
    category: 'general',
    goal: null,
    variants: ['لا حول ولا قوه الا بالله', 'لا حول ولا قوه الا بالله العلي العظيم', 'لا حول و لا قوه الا بالله'],
  },
  {
    id: 'subhan-allah-wa-bihamdih',
    hadithIds: ['hadith-bukhari-6405', 'hadith-bukhari-6406'],
    ar: 'سُبْحَانَ اللَّهِ وَبِحَمْدِهِ',
    translit: 'Subḥān Allāh wa bi-ḥamdih',
    fr: 'Gloire et louange à Allah',
    en: 'Glory and praise be to Allah',
    category: 'general',
    goal: 100,
    variants: ['سبحان الله وبحمده', 'سبحان الله بحمده', 'سبحان الله و بحمده'],
  },
  {
    id: 'subhan-allah-al-azim',
    hadithIds: ['hadith-bukhari-6406'],
    ar: 'سُبْحَانَ اللَّهِ الْعَظِيمِ',
    translit: 'Subḥān Allāh al-ʿaẓīm',
    fr: "Gloire à Allah, l'Immense",
    en: 'Glory be to Allah, the Magnificent',
    category: 'general',
    goal: null,
    variants: ['سبحان الله العظيم'],
  },
  {
    id: 'subhan-allah-bihamdih-al-azim',
    hadithIds: ['hadith-bukhari-6406'],
    ar: 'سُبْحَانَ اللَّهِ وَبِحَمْدِهِ سُبْحَانَ اللَّهِ الْعَظِيمِ',
    translit: 'Subḥān Allāh wa bi-ḥamdih, subḥān Allāh al-ʿaẓīm',
    fr: "Gloire et louange à Allah, gloire à Allah l'Immense",
    en: 'Glory and praise be to Allah, glory be to Allah the Magnificent',
    category: 'general',
    goal: null,
    variants: ['سبحان الله وبحمده سبحان الله العظيم', 'سبحان الله بحمده سبحان الله العظيم'],
  },
  {
    id: 'astaghfirullah-wa-atubu',
    hadithIds: ['hadith-bukhari-6307'],
    ar: 'أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ',
    translit: 'Astaghfirullāh wa atūbu ilayh',
    fr: 'Je demande pardon à Allah et me repens à Lui',
    en: 'I seek forgiveness from Allah and repent to Him',
    category: 'istighfar',
    goal: null,
    variants: [
      'استغفر الله واتوب اليه',
      'استغفر الله و اتوب اليه',
      'استغفر الله العظيم واتوب اليه',
      'استغفر الله اتوب اليه',
    ],
  },
  {
    id: 'salat-nabi',
    hadithIds: ['hadith-muslim-408'],
    ar: 'اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ',
    translit: 'Allāhumma ṣalli wa sallim ʿalā nabiyyinā Muḥammad',
    fr: 'Ô Allah, prie et salue notre Prophète Muhammad',
    en: 'O Allah, send prayers and peace upon our Prophet Muhammad',
    category: 'salat-nabi',
    goal: null,
    variants: [
      'اللهم صل وسلم على نبينا محمد',
      'اللهم صلي وسلم على نبينا محمد',
      'اللهم صل وسلم على سيدنا محمد',
      'اللهم صل على نبينا محمد',
      'اللهم صل على محمد',
      'اللهم صلي على محمد',
      'صلي الله عليه وسلم',
      'صل الله عليه وسلم',
    ],
  },
];

export const DEFAULT_DHIKR_ID = 'subhan-allah';

const BY_ID = new Map(DHIKR_CATALOG.map((d) => [d.id, d]));

export function getDhikr(id) {
  return BY_ID.get(id) ?? null;
}

/** Texte de traduction selon la langue d'interface (l'arabe n'affiche pas de traduction). */
export function dhikrTranslation(dhikr, language) {
  if (!dhikr) return '';
  if (language === 'ENGLISH') return dhikr.en;
  if (language === 'ARABIC') return dhikr.translit;
  return dhikr.fr;
}
