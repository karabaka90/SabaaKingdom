import { useState } from 'react';
import { useUiLanguage } from '../../../i18n/index.js';
import {
  HADITH_GRADES,
  collectionName,
  hadithNarrator,
  hadithTranslation,
  hadithsForDhikr,
} from '../data/hadithCatalog.js';

function BookIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path
        d="M4 5.5A2.5 2.5 0 016.5 3H20v15H6.5A2.5 2.5 0 004 20.5v-15zM4 20.5A2.5 2.5 0 006.5 23H20v-5"
        stroke="currentColor"
        strokeWidth="1.7"
        strokeLinejoin="round"
      />
      <path d="M9 8h7M9 11.5h5" stroke="currentColor" strokeWidth="1.5" strokeLinecap="round" />
    </svg>
  );
}

/**
 * Mérite du dhikr sélectionné : hadith authentique (texte arabe, traduction du sens, rapporteur, recueil, numéro,
 * degré, lien de consultation). Contenu 100 % statique et hors ligne ; n'affecte jamais le comptage.
 *
 * - `count` : compteur du jour du dhikr (sert uniquement à la barre du repère cité par la source) ;
 * - aucun calcul de récompense : le compteur ne représente que les récitations enregistrées ;
 * - le repère chiffré est un repère, jamais un blocage : on peut continuer au-delà.
 */
export default function DhikrVirtueCard({ dhikr, count, collapsed, onToggle }) {
  const { t, language } = useUiLanguage();
  const [index, setIndex] = useState(0);
  const hadiths = hadithsForDhikr(dhikr);
  if (hadiths.length === 0) return null; // aucune source vérifiée : on n'affiche aucun mérite

  const hadith = hadiths[Math.min(index, hadiths.length - 1)];
  const translation = hadithTranslation(hadith, language);
  const goal = hadith.recommendedDailyCount;
  const bodyId = `tx7-virtue-body-${dhikr.id}`;
  const context =
    hadith.repetitionContext === 'prophetic-practice'
      ? t('tassbi7.virtue.contextPractice')
      : hadith.repetitionContext === 'stated-in-hadith'
        ? t('tassbi7.virtue.contextStated')
        : null;

  return (
    <section className="tx7-virtue" aria-label={t('tassbi7.virtue.title')} data-testid="tassbi7-virtue">
      <button
        type="button"
        className="tx7-virtue__head"
        onClick={onToggle}
        aria-expanded={!collapsed}
        aria-controls={bodyId}
        data-testid="tassbi7-virtue-toggle"
      >
        <span className="tx7-virtue__icon">
          <BookIcon />
        </span>
        <span className="tx7-virtue__titles">
          <strong>{t('tassbi7.virtue.title')}</strong>
          {language !== 'ARABIC' && (
            <span className="tx7-virtue__title-ar" lang="ar" dir="rtl">
              {t('tassbi7.virtue.titleAr')}
            </span>
          )}
          {collapsed && (
            <small className="tx7-virtue__sub" data-testid="tassbi7-virtue-sub">
              {collectionName(hadith, language)} · {t('tassbi7.virtue.reference')} {hadith.reference}
            </small>
          )}
        </span>
        <span className="tx7-virtue__chev" aria-label={collapsed ? t('tassbi7.virtue.expand') : t('tassbi7.virtue.collapse')}>
          {collapsed ? '▾' : '▴'}
        </span>
      </button>

      {!collapsed && (
        <div id={bodyId} className="tx7-virtue__body">
          {hadiths.length > 1 && (
            <div className="tx7-virtue__pager">
              <button
                type="button"
                className="tx7-link"
                onClick={() => setIndex((i) => Math.max(0, i - 1))}
                disabled={index === 0}
                aria-label={t('tassbi7.virtue.prev')}
              >
                ‹
              </button>
              <span>{t('tassbi7.virtue.pager', { current: index + 1, total: hadiths.length })}</span>
              <button
                type="button"
                className="tx7-link"
                onClick={() => setIndex((i) => Math.min(hadiths.length - 1, i + 1))}
                disabled={index >= hadiths.length - 1}
                aria-label={t('tassbi7.virtue.next')}
                data-testid="tassbi7-virtue-next"
              >
                ›
              </button>
            </div>
          )}

          <blockquote className="tx7-virtue__ar" lang="ar" dir="rtl" data-testid="tassbi7-virtue-ar">
            {hadith.arabicText}
          </blockquote>
          {hadith.isExcerpt && <span className="tx7-virtue__chip">{t('tassbi7.virtue.excerpt')}</span>}

          {translation && (
            <p className="tx7-virtue__tr">
              <span className="tx7-virtue__label">{t('tassbi7.virtue.translation')}</span>
              {translation}
            </p>
          )}
          {hadith.scopeNote === 'general-salat' && <p className="tx7-virtue__note">{t('tassbi7.virtue.scopeSalat')}</p>}

          <dl className="tx7-virtue__meta">
            <div>
              <dt>{t('tassbi7.virtue.narrator')}</dt>
              <dd lang={language === 'ARABIC' ? 'ar' : undefined}>{hadithNarrator(hadith, language)}</dd>
            </div>
            <div>
              <dt>{t('tassbi7.virtue.collection')}</dt>
              <dd>
                {collectionName(hadith, language)} · {t('tassbi7.virtue.reference')} {hadith.reference}
              </dd>
            </div>
            <div>
              <dt>{t('tassbi7.virtue.grade')}</dt>
              <dd>
                <span className="tx7-virtue__grade" lang="ar" dir="rtl">
                  {HADITH_GRADES[hadith.authenticity].ar}
                </span>
                {language !== 'ARABIC' && (
                  <span className="tx7-virtue__grade-loc">
                    {language === 'ENGLISH' ? HADITH_GRADES[hadith.authenticity].en : HADITH_GRADES[hadith.authenticity].fr}
                  </span>
                )}
              </dd>
            </div>
          </dl>

          {goal != null && (
            <div className="tx7-virtue__goal" data-testid="tassbi7-virtue-goal">
              <div className="tx7-virtue__goal-head">
                <span>{t('tassbi7.virtue.religiousGoal')}</span>
                <strong>
                  <bdi dir="ltr">{t('tassbi7.virtue.goalLine', { count, goal })}</bdi>
                </strong>
              </div>
              <div
                className="tx7-progress"
                role="progressbar"
                aria-valuemin={0}
                aria-valuemax={goal}
                aria-valuenow={Math.min(count, goal)}
              >
                <span style={{ width: `${Math.min(count / goal, 1) * 100}%` }} />
              </div>
              {context && <small>{context}</small>}
            </div>
          )}
          {goal == null && context && <p className="tx7-virtue__note">{context}</p>}

          <div className="tx7-virtue__foot">
            <a
              className="tx7-virtue__link"
              href={hadith.sourceUrl}
              target="_blank"
              rel="noopener noreferrer"
              data-testid="tassbi7-virtue-link"
            >
              {t('tassbi7.virtue.fullLink')} ↗
            </a>
            {!hadith.humanReviewed && <small className="tx7-virtue__review">{t('tassbi7.virtue.reviewPending')}</small>}
          </div>
          <small className="tx7-virtue__counter-note">{t('tassbi7.virtue.counterNote')}</small>
        </div>
      )}
    </section>
  );
}
