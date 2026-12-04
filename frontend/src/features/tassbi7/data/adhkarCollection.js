/**
 * Catalogue STATIQUE et VÉRIFIABLE des adhkar (aucune table en base).
 *
 * RÈGLES ÉDITORIALES
 *  - Ne jamais inventer de hadith, de référence ou de nombre de répétitions.
 *  - `repeat` vaut `null` lorsqu'aucun nombre n'est établi pour cette invocation (l'interface n'affiche alors pas de nombre).
 *  - `reference` renvoie à la source ; pour certains textes seul le recueil/chapitre est indiqué quand le numéro exact
 *    n'a pas été vérifié.
 *  - `reviewed: false` jusqu'à validation HUMAINE (texte arabe, traduction, source, nombre). Tant qu'au moins un élément
 *    n'est pas validé, l'interface affiche un bandeau « en cours de relecture ». Voir `docs/TASSBI7.md` (§ Validation).
 *
 * @typedef {import('../types/tassbi7.types.js').AdhkarItem} AdhkarItem
 */

export const ADHKAR_CATEGORIES = [
  { id: 'morning', ar: 'أذكار الصباح', fr: 'Adhkar du matin', en: 'Morning adhkar' },
  { id: 'evening', ar: 'أذكار المساء', fr: 'Adhkar du soir', en: 'Evening adhkar' },
  { id: 'sleep', ar: 'أذكار النوم', fr: 'Adhkar du coucher', en: 'Before sleep' },
  { id: 'waking', ar: 'أذكار الاستيقاظ', fr: 'Adhkar du réveil', en: 'Upon waking' },
  { id: 'after-prayer', ar: 'أذكار بعد الصلاة', fr: 'Adhkar après la prière', en: 'After prayer' },
  { id: 'istighfar', ar: 'الاستغفار', fr: 'Istighfar', en: 'Seeking forgiveness' },
  { id: 'salat-nabi', ar: 'الصلاة على النبي', fr: 'Prière sur le Prophète', en: 'Prayers upon the Prophet' },
  { id: 'general', ar: 'أذكار عامة', fr: 'Adhkar généraux', en: 'General adhkar' },
];

/** @type {AdhkarItem[]} */
export const ADHKAR_ITEMS = [
  {
    id: 'ayat-al-kursi',
    sourceType: 'quran',
    quranRef: { surah: 2, surahAr: 'البقرة', surahFr: 'Al-Baqarah', surahEn: 'Al-Baqarah', from: 255, to: 255 },
    categories: ['morning', 'evening', 'sleep'],
    ar: 'اللَّهُ لَا إِلَٰهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ ۚ لَا تَأْخُذُهُ سِنَةٌ وَلَا نَوْمٌ ۚ لَهُ مَا فِي السَّمَاوَاتِ وَمَا فِي الْأَرْضِ ۗ مَن ذَا الَّذِي يَشْفَعُ عِندَهُ إِلَّا بِإِذْنِهِ ۚ يَعْلَمُ مَا بَيْنَ أَيْدِيهِمْ وَمَا خَلْفَهُمْ ۖ وَلَا يُحِيطُونَ بِشَيْءٍ مِّنْ عِلْمِهِ إِلَّا بِمَا شَاءَ ۚ وَسِعَ كُرْسِيُّهُ السَّمَاوَاتِ وَالْأَرْضَ ۖ وَلَا يَئُودُهُ حِفْظُهُمَا ۚ وَهُوَ الْعَلِيُّ الْعَظِيمُ',
    translations: {
      fr: "Allah ! Il n'y a de divinité que Lui, le Vivant, Celui qui subsiste par Lui-même. Ni somnolence ni sommeil ne Le saisissent. À Lui appartient tout ce qui est dans les cieux et sur la terre. Qui peut intercéder auprès de Lui sans Sa permission ? Il connaît leur passé et leur avenir. Et de Sa science, ils n'embrassent que ce qu'Il veut. Son Trône déborde les cieux et la terre, et leur garde ne Lui coûte aucune peine. Et Il est le Très Haut, l'Immense.",
      en: 'Allah! There is no god but He, the Ever-Living, the Self-Sustaining. Neither drowsiness nor sleep overtakes Him. To Him belongs all that is in the heavens and on the earth. Who can intercede with Him except by His permission? He knows what is before them and what is behind them, and they encompass nothing of His knowledge except what He wills. His Throne extends over the heavens and the earth, and preserving them does not tire Him. He is the Most High, the Most Great.',
    },
    repeat: 1,
    reference: 'القرآن الكريم، سورة البقرة، الآية 255 — وردت ضمن حصن المسلم (الصباح والمساء والنوم)',
    reviewed: false,
  },
  {
    id: 'surah-ikhlas',
    sourceType: 'quran',
    quranRef: { surah: 112, surahAr: 'الإخلاص', surahFr: 'Al-Ikhlas', surahEn: 'Al-Ikhlas', from: 1, to: 4 },
    categories: ['morning', 'evening', 'sleep'],
    ar: 'قُلْ هُوَ اللَّهُ أَحَدٌ ۝ اللَّهُ الصَّمَدُ ۝ لَمْ يَلِدْ وَلَمْ يُولَدْ ۝ وَلَمْ يَكُن لَّهُ كُفُوًا أَحَدٌ',
    translations: {
      fr: "Dis : « Il est Allah, Unique. Allah, le Seul à être imploré pour ce que nous désirons. Il n'a jamais engendré, n'a pas été engendré non plus. Et nul n'est égal à Lui. »",
      en: 'Say: He is Allah, the One. Allah, the Eternal Refuge. He neither begets nor is born, nor is there any equal to Him.',
    },
    repeat: 3,
    reference: 'سورة الإخلاص — أبو داود 5082، الترمذي 3575 (الصباح والمساء)؛ البخاري 5017 (النوم)',
    reviewed: false,
  },
  {
    id: 'surah-falaq',
    sourceType: 'quran',
    quranRef: { surah: 113, surahAr: 'الفلق', surahFr: 'Al-Falaq', surahEn: 'Al-Falaq', from: 1, to: 5 },
    categories: ['morning', 'evening', 'sleep'],
    ar: 'قُلْ أَعُوذُ بِرَبِّ الْفَلَقِ ۝ مِن شَرِّ مَا خَلَقَ ۝ وَمِن شَرِّ غَاسِقٍ إِذَا وَقَبَ ۝ وَمِن شَرِّ النَّفَّاثَاتِ فِي الْعُقَدِ ۝ وَمِن شَرِّ حَاسِدٍ إِذَا حَسَدَ',
    translations: {
      fr: "Dis : « Je cherche protection auprès du Seigneur de l'aube naissante, contre le mal des êtres qu'Il a créés, contre le mal de l'obscurité quand elle s'approfondit, contre le mal de celles qui soufflent sur les nœuds, et contre le mal de l'envieux quand il envie. »",
      en: 'Say: I seek refuge in the Lord of the daybreak, from the evil of what He has created, from the evil of darkness when it settles, from the evil of those who blow on knots, and from the evil of an envier when he envies.',
    },
    repeat: 3,
    reference: 'سورة الفلق — أبو داود 5082، الترمذي 3575 (الصباح والمساء)؛ البخاري 5017 (النوم)',
    reviewed: false,
  },
  {
    id: 'surah-nas',
    sourceType: 'quran',
    quranRef: { surah: 114, surahAr: 'الناس', surahFr: 'An-Nas', surahEn: 'An-Nas', from: 1, to: 6 },
    categories: ['morning', 'evening', 'sleep'],
    ar: 'قُلْ أَعُوذُ بِرَبِّ النَّاسِ ۝ مَلِكِ النَّاسِ ۝ إِلَٰهِ النَّاسِ ۝ مِن شَرِّ الْوَسْوَاسِ الْخَنَّاسِ ۝ الَّذِي يُوَسْوِسُ فِي صُدُورِ النَّاسِ ۝ مِنَ الْجِنَّةِ وَالنَّاسِ',
    translations: {
      fr: "Dis : « Je cherche protection auprès du Seigneur des hommes, le Souverain des hommes, le Dieu des hommes, contre le mal du mauvais conseiller furtif, qui souffle le mal dans les poitrines des hommes, qu'il soit djinn ou être humain. »",
      en: 'Say: I seek refuge in the Lord of mankind, the Sovereign of mankind, the God of mankind, from the evil of the retreating whisperer, who whispers in the hearts of mankind, from among jinn and mankind.',
    },
    repeat: 3,
    reference: 'سورة الناس — أبو داود 5082، الترمذي 3575 (الصباح والمساء)؛ البخاري 5017 (النوم)',
    reviewed: false,
  },
  {
    id: 'sayyid-al-istighfar',
    sourceType: 'hadith',
    categories: ['morning', 'evening', 'istighfar'],
    ar: 'اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ، وَأَبُوءُ لَكَ بِذَنْبِي فَاغْفِرْ لِي، فَإِنَّهُ لَا يَغْفِرُ الذُّنُوبَ إِلَّا أَنْتَ',
    translations: {
      fr: "Ô Allah, Tu es mon Seigneur, il n'y a de divinité que Toi. Tu m'as créé et je suis Ton serviteur ; je m'en tiens à mon engagement et à ma promesse envers Toi autant que je le peux. Je cherche refuge auprès de Toi contre le mal que j'ai commis. Je reconnais Ton bienfait envers moi et je reconnais mon péché : pardonne-moi, car nul ne pardonne les péchés en dehors de Toi.",
      en: 'O Allah, You are my Lord, there is no god but You. You created me and I am Your servant, and I keep Your covenant and promise as best I can. I seek refuge in You from the evil I have done. I acknowledge Your favour upon me and I acknowledge my sin, so forgive me, for none forgives sins but You.',
    },
    repeat: 1,
    reference: 'صحيح البخاري 6306 (سيد الاستغفار)',
    reviewed: false,
  },
  {
    id: 'bismillah-la-yadurru',
    sourceType: 'hadith',
    categories: ['morning', 'evening'],
    ar: 'بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ',
    translations: {
      fr: "Au nom d'Allah, avec le nom de qui rien ne peut nuire, ni sur terre ni dans le ciel. Et Il est l'Audient, l'Omniscient.",
      en: 'In the name of Allah, with whose name nothing on earth or in the heavens can cause harm, and He is the All-Hearing, the All-Knowing.',
    },
    repeat: 3,
    reference: 'أبو داود 5088، الترمذي 3388',
    reviewed: false,
  },
  {
    id: 'radeetu-billahi-rabba',
    sourceType: 'hadith',
    categories: ['morning', 'evening'],
    ar: 'رَضِيتُ بِاللَّهِ رَبًّا، وَبِالْإِسْلَامِ دِينًا، وَبِمُحَمَّدٍ ﷺ نَبِيًّا',
    translations: {
      fr: "J'agrée Allah comme Seigneur, l'Islam comme religion et Muhammad ﷺ comme prophète.",
      en: 'I am pleased with Allah as my Lord, Islam as my religion, and Muhammad ﷺ as my Prophet.',
    },
    repeat: 3,
    reference: 'رواه أبو داود والترمذي (راجع حصن المسلم، أذكار الصباح والمساء)',
    reviewed: false,
  },
  {
    id: 'subhan-allah-wa-bihamdih-100',
    sourceType: 'hadith',
    categories: ['morning', 'evening'],
    ar: 'سُبْحَانَ اللَّهِ وَبِحَمْدِهِ',
    translations: {
      fr: 'Gloire et louange à Allah.',
      en: 'Glory and praise be to Allah.',
    },
    repeat: 100,
    reference: 'صحيح مسلم 2692 (الصباح والمساء، مائة مرة)',
    reviewed: false,
  },
  {
    id: 'la-ilaha-illallah-wahdahu-100',
    sourceType: 'hadith',
    categories: ['morning', 'general'],
    ar: 'لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ، وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ',
    translations: {
      fr: "Il n'y a de divinité qu'Allah, Seul, sans associé. À Lui la royauté et la louange, et Il est capable de toute chose.",
      en: 'There is no god but Allah, alone, without partner. His is the dominion and His is the praise, and He is over all things capable.',
    },
    repeat: 100,
    reference: 'صحيح البخاري 3293، صحيح مسلم 2691 (مائة مرة في اليوم)',
    reviewed: false,
  },
  {
    id: 'after-prayer-istighfar',
    sourceType: 'hadith',
    categories: ['after-prayer', 'istighfar'],
    ar: 'أَسْتَغْفِرُ اللَّهَ',
    translations: {
      fr: 'Je demande pardon à Allah.',
      en: 'I seek forgiveness from Allah.',
    },
    repeat: 3,
    reference: 'صحيح مسلم 591 (بعد السلام من الصلاة)',
    reviewed: false,
  },
  {
    id: 'allahumma-antas-salam',
    sourceType: 'hadith',
    categories: ['after-prayer'],
    ar: 'اللَّهُمَّ أَنْتَ السَّلَامُ وَمِنْكَ السَّلَامُ، تَبَارَكْتَ يَا ذَا الْجَلَالِ وَالْإِكْرَامِ',
    translations: {
      fr: "Ô Allah, Tu es la Paix et la paix vient de Toi. Béni sois-Tu, ô Détenteur de la majesté et de la générosité.",
      en: 'O Allah, You are Peace and from You comes peace. Blessed are You, O Possessor of majesty and honour.',
    },
    repeat: 1,
    reference: 'صحيح مسلم 591',
    reviewed: false,
  },
  {
    id: 'after-prayer-subhan-allah',
    sourceType: 'hadith',
    categories: ['after-prayer'],
    ar: 'سُبْحَانَ اللَّهِ',
    translations: { fr: 'Gloire à Allah.', en: 'Glory be to Allah.' },
    repeat: 33,
    reference: 'رواه مسلم (كتاب المساجد، باب استحباب الذكر بعد الصلاة وبيان صفته)',
    reviewed: false,
  },
  {
    id: 'after-prayer-alhamdulillah',
    sourceType: 'hadith',
    categories: ['after-prayer'],
    ar: 'الْحَمْدُ لِلَّهِ',
    translations: { fr: 'Louange à Allah.', en: 'All praise is due to Allah.' },
    repeat: 33,
    reference: 'رواه مسلم (كتاب المساجد، باب استحباب الذكر بعد الصلاة وبيان صفته)',
    reviewed: false,
  },
  {
    id: 'after-prayer-allahu-akbar',
    sourceType: 'hadith',
    categories: ['after-prayer'],
    ar: 'اللَّهُ أَكْبَرُ',
    translations: { fr: 'Allah est le Plus Grand.', en: 'Allah is the Greatest.' },
    repeat: 34,
    reference: 'رواه مسلم (كتاب المساجد، باب استحباب الذكر بعد الصلاة وبيان صفته)',
    reviewed: false,
  },
  {
    id: 'sleep-bismika',
    sourceType: 'hadith',
    categories: ['sleep'],
    ar: 'بِاسْمِكَ اللَّهُمَّ أَمُوتُ وَأَحْيَا',
    translations: {
      fr: "C'est en Ton nom, ô Allah, que je meurs et que je vis.",
      en: 'In Your name, O Allah, I die and I live.',
    },
    repeat: 1,
    reference: 'صحيح البخاري 6324',
    reviewed: false,
  },
  {
    id: 'sleep-subhan-allah',
    sourceType: 'hadith',
    categories: ['sleep'],
    ar: 'سُبْحَانَ اللَّهِ',
    translations: { fr: 'Gloire à Allah.', en: 'Glory be to Allah.' },
    repeat: 33,
    reference: 'رواه البخاري (3705) ومسلم (2727)',
    reviewed: false,
  },
  {
    id: 'sleep-alhamdulillah',
    sourceType: 'hadith',
    categories: ['sleep'],
    ar: 'الْحَمْدُ لِلَّهِ',
    translations: { fr: 'Louange à Allah.', en: 'All praise is due to Allah.' },
    repeat: 33,
    reference: 'رواه البخاري (3705) ومسلم (2727)',
    reviewed: false,
  },
  {
    id: 'sleep-allahu-akbar',
    sourceType: 'hadith',
    categories: ['sleep'],
    ar: 'اللَّهُ أَكْبَرُ',
    translations: { fr: 'Allah est le Plus Grand.', en: 'Allah is the Greatest.' },
    repeat: 34,
    reference: 'رواه البخاري (3705) ومسلم (2727)',
    reviewed: false,
  },
  {
    id: 'waking-alhamdulillah-ahyana',
    sourceType: 'hadith',
    categories: ['waking'],
    ar: 'الْحَمْدُ لِلَّهِ الَّذِي أَحْيَانَا بَعْدَ مَا أَمَاتَنَا وَإِلَيْهِ النُّشُورُ',
    translations: {
      fr: "Louange à Allah qui nous a rendu la vie après nous avoir fait mourir, et c'est vers Lui que sera la résurrection.",
      en: 'All praise is due to Allah who gave us life after having taken it from us, and to Him is the resurrection.',
    },
    repeat: 1,
    reference: 'صحيح البخاري 6312',
    reviewed: false,
  },
  {
    id: 'istighfar-azim',
    sourceType: 'hadith',
    categories: ['istighfar'],
    ar: 'أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ الَّذِي لَا إِلَهَ إِلَّا هُوَ الْحَيَّ الْقَيُّومَ وَأَتُوبُ إِلَيْهِ',
    translations: {
      fr: "Je demande pardon à Allah l'Immense, il n'y a de divinité que Lui, le Vivant, Celui qui subsiste par Lui-même, et je me repens à Lui.",
      en: 'I seek forgiveness from Allah the Magnificent, there is no god but Him, the Ever-Living, the Self-Sustaining, and I repent to Him.',
    },
    repeat: null,
    reference: 'أبو داود 1517، الترمذي 3577',
    reviewed: false,
  },
  {
    id: 'istighfar-wa-atubu-100',
    sourceType: 'hadith',
    categories: ['istighfar'],
    ar: 'أَسْتَغْفِرُ اللَّهَ وَأَتُوبُ إِلَيْهِ',
    translations: {
      fr: 'Je demande pardon à Allah et me repens à Lui.',
      en: 'I seek forgiveness from Allah and repent to Him.',
    },
    repeat: 100,
    reference: 'صحيح مسلم 2702 (التوبة مائة مرة في اليوم)',
    reviewed: false,
  },
  {
    id: 'salat-nabi-muslim',
    sourceType: 'hadith',
    categories: ['salat-nabi'],
    ar: 'اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ',
    translations: {
      fr: 'Ô Allah, prie et salue notre Prophète Muhammad.',
      en: 'O Allah, send prayers and peace upon our Prophet Muhammad.',
    },
    repeat: null,
    reference: 'صحيح مسلم 408 (فضل الصلاة على النبي ﷺ)',
    reviewed: false,
  },
  {
    id: 'salat-ibrahimiyya',
    sourceType: 'hadith',
    categories: ['salat-nabi'],
    ar: 'اللَّهُمَّ صَلِّ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا صَلَّيْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ. اللَّهُمَّ بَارِكْ عَلَى مُحَمَّدٍ وَعَلَى آلِ مُحَمَّدٍ، كَمَا بَارَكْتَ عَلَى إِبْرَاهِيمَ وَعَلَى آلِ إِبْرَاهِيمَ، إِنَّكَ حَمِيدٌ مَجِيدٌ',
    translations: {
      fr: "Ô Allah, prie sur Muhammad et sur la famille de Muhammad comme Tu as prié sur Ibrahim et sur la famille d'Ibrahim ; Tu es Digne de louange et de gloire. Ô Allah, bénis Muhammad et la famille de Muhammad comme Tu as béni Ibrahim et la famille d'Ibrahim ; Tu es Digne de louange et de gloire.",
      en: 'O Allah, send prayers upon Muhammad and the family of Muhammad as You sent prayers upon Ibrahim and the family of Ibrahim; You are Praiseworthy and Glorious. O Allah, bless Muhammad and the family of Muhammad as You blessed Ibrahim and the family of Ibrahim; You are Praiseworthy and Glorious.',
    },
    repeat: null,
    reference: 'صحيح البخاري 3370',
    reviewed: false,
  },
  {
    id: 'general-subhan-allah-bihamdih-azim',
    sourceType: 'hadith',
    categories: ['general'],
    ar: 'سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ',
    translations: {
      fr: "Gloire et louange à Allah, gloire à Allah l'Immense.",
      en: 'Glory and praise be to Allah, glory be to Allah the Magnificent.',
    },
    repeat: null,
    reference: 'صحيح البخاري 6406، صحيح مسلم 2694',
    reviewed: false,
  },
  {
    id: 'general-la-hawla',
    sourceType: 'hadith',
    categories: ['general'],
    ar: 'لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ',
    translations: {
      fr: "Il n'y a de force ni de puissance qu'en Allah.",
      en: 'There is no might nor power except with Allah.',
    },
    repeat: null,
    reference: 'صحيح البخاري 6384، صحيح مسلم 2704',
    reviewed: false,
  },
  {
    id: 'general-best-words',
    sourceType: 'hadith',
    categories: ['general'],
    ar: 'سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ',
    translations: {
      fr: "Gloire à Allah, louange à Allah, il n'y a de divinité qu'Allah, et Allah est le Plus Grand.",
      en: 'Glory be to Allah, praise be to Allah, there is no god but Allah, and Allah is the Greatest.',
    },
    repeat: null,
    reference: 'صحيح مسلم 2137a',
    reviewed: false,
  },
];

export function itemsForCategory(categoryId) {
  return ADHKAR_ITEMS.filter((i) => i.categories.includes(categoryId));
}

export function getCategory(id) {
  return ADHKAR_CATEGORIES.find((c) => c.id === id) ?? null;
}

/** Vrai tant qu'au moins un élément n'a pas été validé par une relecture humaine. */
export function hasUnreviewedAdhkar() {
  return ADHKAR_ITEMS.some((i) => !i.reviewed);
}

export function itemTranslation(item, language) {
  if (language === 'ENGLISH') return item.translations.en ?? '';
  if (language === 'ARABIC') return '';
  return item.translations.fr ?? '';
}
