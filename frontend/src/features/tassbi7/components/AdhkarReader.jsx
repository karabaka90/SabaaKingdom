import { useEffect, useMemo, useState } from 'react';
import { useUiLanguage } from '../../../i18n/index.js';
import { getCategory, hasUnreviewedAdhkar, itemTranslation, itemsForCategory } from '../data/adhkarCollection.js';
import { vibrate } from '../utils/share.js';

/** « Sourate Al-Ikhlas (112), versets 1–4 » dans la langue d'interface. */
function quranRefLabel(ref, language, t) {
  const name = language === 'ARABIC' ? ref.surahAr : language === 'ENGLISH' ? ref.surahEn : ref.surahFr;
  const range = ref.from === ref.to ? `${ref.from}` : `${ref.from}–${ref.to}`;
  const unit = ref.from === ref.to ? t('tassbi7.virtue.verse') : t('tassbi7.virtue.verses');
  return `${t('tassbi7.virtue.surah')} ${name} (${ref.surah}) · ${unit} ${range}`;
}

/**
 * Lecteur d'une catégorie : un dhikr à la fois, avec texte arabe, traduction facultative, nombre de répétitions
 * (seulement lorsqu'il est établi), progression, bouton de comptage, référence et bouton « Suivant ».
 * La progression de lecture n'est pas stockée (elle ne dépend d'aucun compte).
 */
export default function AdhkarReader({ categoryId, onBack, vibrateEnabled = true }) {
  const { t, language } = useUiLanguage();
  const category = getCategory(categoryId);
  const items = useMemo(() => itemsForCategory(categoryId), [categoryId]);
  const [index, setIndex] = useState(0);
  const [done, setDone] = useState({}); // id -> nombre de comptages effectués

  useEffect(() => {
    setIndex(0);
    setDone({});
  }, [categoryId]);

  if (!category || items.length === 0) return null;
  const item = items[Math.min(index, items.length - 1)];
  const target = item.repeat; // null = non établi : on ne montre aucun nombre
  const n = done[item.id] ?? 0;
  const complete = target ? n >= target : n > 0;
  const finished = index >= items.length - 1 && complete;
  const translation = itemTranslation(item, language);
  const progress = target ? Math.min(n / target, 1) : n > 0 ? 1 : 0;

  function count() {
    setDone((d) => ({ ...d, [item.id]: (d[item.id] ?? 0) + 1 }));
    if (vibrateEnabled) vibrate(10);
  }

  function next() {
    if (index < items.length - 1) setIndex(index + 1);
  }

  return (
    <article className="tx7-reader" data-testid="tassbi7-reader">
      <header className="tx7-reader__head">
        <button type="button" className="tx7-link" onClick={onBack} data-testid="tassbi7-reader-back">
          ‹ {t('tassbi7.adhkar.back')}
        </button>
        <h2 className="tx7-reader__cat" lang="ar" dir="rtl">
          {category.ar}
        </h2>
        <span className="tx7-reader__pos">{t('tassbi7.adhkar.progress', { current: index + 1, total: items.length })}</span>
      </header>

      {hasUnreviewedAdhkar() && <p className="tx7-review">{t('tassbi7.adhkar.review')}</p>}

      <div className="tx7-reader__card">
        <div className="tx7-reader__badges">
          <span className="tx7-source" data-testid="tassbi7-source-type">
            {item.sourceType === 'quran' ? t('tassbi7.virtue.sourceQuran') : t('tassbi7.virtue.sourceHadith')}
          </span>
          {!item.reviewed && <span className="tx7-source tx7-source--warn">{t('tassbi7.virtue.sourceUnverified')}</span>}
          {item.quranRef && (
            <span className="tx7-source" data-testid="tassbi7-quran-ref">
              {quranRefLabel(item.quranRef, language, t)}
            </span>
          )}
        </div>
        <p className="tx7-reader__ar" lang="ar" dir="rtl" data-testid="tassbi7-reader-ar">
          {item.ar}
        </p>
        {translation && <p className="tx7-reader__tr">{translation}</p>}
        <p className="tx7-reader__repeat">{target ? t('tassbi7.adhkar.times', { n: target }) : t('tassbi7.adhkar.noRepeat')}</p>
        <div className="tx7-progress" role="progressbar" aria-valuemin={0} aria-valuemax={target ?? 1} aria-valuenow={target ? n : n > 0 ? 1 : 0}>
          <span style={{ width: `${progress * 100}%` }} />
        </div>
        <button
          type="button"
          className={`tx7-reader__count${complete ? ' is-complete' : ''}`}
          onClick={count}
          data-testid="tassbi7-reader-count"
        >
          <strong>{target ? `${n} / ${target}` : n}</strong>
          <span>{complete ? t('tassbi7.adhkar.done') : t('tassbi7.adhkar.tap')}</span>
        </button>
        <p className="tx7-reader__ref">
          <span>{t('tassbi7.adhkar.reference')} : </span>
          <bdi lang="ar" dir="rtl">
            {item.reference}
          </bdi>
        </p>
      </div>

      <div className="tx7-reader__nav">
        <button type="button" className="tx7-chip-btn" onClick={() => setIndex(Math.max(0, index - 1))} disabled={index === 0}>
          {t('tassbi7.adhkar.previous')}
        </button>
        {finished ? (
          <span className="tx7-reader__finished" role="status">
            {t('tassbi7.adhkar.finished')}
          </span>
        ) : (
          <button type="button" className="tx7-primary" onClick={next} disabled={index >= items.length - 1} data-testid="tassbi7-reader-next">
            {t('tassbi7.adhkar.next')}
          </button>
        )}
      </div>
    </article>
  );
}
