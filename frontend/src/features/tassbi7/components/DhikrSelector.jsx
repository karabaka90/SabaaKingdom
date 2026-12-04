import { useEffect, useState } from 'react';
import { useUiLanguage } from '../../../i18n/index.js';
import { DHIKR_CATALOG, dhikrTranslation } from '../data/dhikrCatalog.js';

/**
 * Sélecteur de dhikr : une carte compacte ouvre une feuille en bas d'écran (atteignable d'une seule main).
 */
export default function DhikrSelector({ value, onChange, counts }) {
  const { t, language } = useUiLanguage();
  const [open, setOpen] = useState(false);
  const current = DHIKR_CATALOG.find((d) => d.id === value) ?? DHIKR_CATALOG[0];

  useEffect(() => {
    if (!open) return undefined;
    const onKey = (e) => e.key === 'Escape' && setOpen(false);
    document.addEventListener('keydown', onKey);
    return () => document.removeEventListener('keydown', onKey);
  }, [open]);

  function pick(id) {
    onChange(id);
    setOpen(false);
  }

  return (
    <>
      <button
        type="button"
        className="tx7-selector"
        onClick={() => setOpen(true)}
        aria-haspopup="dialog"
        aria-expanded={open}
        data-testid="tassbi7-selector"
      >
        <span className="tx7-selector__label">{t('tassbi7.home.chooseDhikr')}</span>
        <span className="tx7-selector__current" lang="ar" dir="rtl">
          {current.ar}
        </span>
        <span className="tx7-selector__change">{t('tassbi7.home.changeDhikr')} ▾</span>
      </button>

      {open && (
        <div className="tx7-sheet-overlay" role="presentation" onClick={() => setOpen(false)}>
          <div
            className="tx7-sheet"
            role="dialog"
            aria-modal="true"
            aria-label={t('tassbi7.home.chooseDhikr')}
            onClick={(e) => e.stopPropagation()}
          >
            <div className="tx7-sheet__grip" aria-hidden="true" />
            <h2 className="tx7-sheet__title">{t('tassbi7.home.chooseDhikr')}</h2>
            <ul className="tx7-sheet__list" role="listbox">
              {DHIKR_CATALOG.map((d) => (
                <li key={d.id} role="option" aria-selected={d.id === value}>
                  <button
                    type="button"
                    className={`tx7-option${d.id === value ? ' is-selected' : ''}`}
                    onClick={() => pick(d.id)}
                    data-testid={`tassbi7-option-${d.id}`}
                  >
                    <span className="tx7-option__ar" lang="ar" dir="rtl">
                      {d.ar}
                    </span>
                    <span className="tx7-option__sub">{dhikrTranslation(d, language)}</span>
                    <span className="tx7-option__count">{counts?.[d.id] ?? 0}</span>
                  </button>
                </li>
              ))}
            </ul>
          </div>
        </div>
      )}
    </>
  );
}
