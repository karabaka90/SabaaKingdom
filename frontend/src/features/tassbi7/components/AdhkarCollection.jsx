import { useUiLanguage } from '../../../i18n/index.js';
import { ADHKAR_CATEGORIES, hasUnreviewedAdhkar, itemsForCategory } from '../data/adhkarCollection.js';

const ICONS = {
  morning: '☀',
  evening: '☾',
  sleep: '✦',
  waking: '❂',
  'after-prayer': '۞',
  istighfar: '❈',
  'salat-nabi': '﷽',
  general: '✧',
};

function categoryLabel(cat, language) {
  if (language === 'ENGLISH') return cat.en;
  if (language === 'FRENCH') return cat.fr;
  return null;
}

/** Les 8 catégories d'adhkar. */
export default function AdhkarCollection({ onSelect }) {
  const { t, language } = useUiLanguage();
  return (
    <div className="tx7-collection" data-testid="tassbi7-collection">
      <h2 className="tx7-h2">{t('tassbi7.adhkar.categories')}</h2>
      {hasUnreviewedAdhkar() && (
        <p className="tx7-review" role="note" data-testid="tassbi7-review-banner">
          {t('tassbi7.adhkar.review')}
        </p>
      )}
      <ul className="tx7-cat-grid">
        {ADHKAR_CATEGORIES.map((cat) => {
          const secondary = categoryLabel(cat, language);
          return (
            <li key={cat.id}>
              <button type="button" className="tx7-cat" onClick={() => onSelect(cat.id)} data-testid={`tassbi7-cat-${cat.id}`}>
                <span className="tx7-cat__icon" aria-hidden="true">
                  {ICONS[cat.id]}
                </span>
                <span className="tx7-cat__ar" lang="ar" dir="rtl">
                  {cat.ar}
                </span>
                {secondary && <span className="tx7-cat__sub">{secondary}</span>}
                <span className="tx7-cat__n">{itemsForCategory(cat.id).length}</span>
              </button>
            </li>
          );
        })}
      </ul>
    </div>
  );
}
