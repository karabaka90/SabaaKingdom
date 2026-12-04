import { useState } from 'react';
import { useUiLanguage } from '../../../i18n/index.js';
import { getDhikr } from '../data/dhikrCatalog.js';

/** Total du jour (pastille) + détail par dhikr sur demande. Reste discret : l'écran n'est pas un tableau de bord. */
export default function DailySummary({ total, counts }) {
  const { t } = useUiLanguage();
  const [open, setOpen] = useState(false);
  const rows = Object.entries(counts).filter(([, n]) => n > 0);

  return (
    <div className="tx7-summary">
      <button
        type="button"
        className="tx7-summary__pill"
        onClick={() => rows.length && setOpen((v) => !v)}
        aria-expanded={open}
        data-testid="tassbi7-total"
      >
        <span className="tx7-summary__label">{t('tassbi7.home.today')}</span>
        <strong className="tx7-summary__value" data-testid="tassbi7-total-value">
          {total}
        </strong>
        <span className="tx7-summary__label">{t('tassbi7.home.unit')}</span>
      </button>
      {open && rows.length > 0 && (
        <ul className="tx7-summary__list" aria-label={t('tassbi7.home.breakdown')}>
          {rows.map(([id, n]) => (
            <li key={id}>
              <span lang="ar" dir="rtl">
                {getDhikr(id)?.ar}
              </span>
              <strong>{n}</strong>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
