import { useUiLanguage } from '../../i18n/index.js';

const MUZZAMMIL_SRC = '/images/muzzammil.png';

export default function YomnaQuoteDecor({ variant = 'default' }) {
  const { t } = useUiLanguage();
  const alt = `${t('yomnaLuxury.quoteText')} — ${t('yomnaLuxury.quoteRef')}`;

  return (
    <aside className={`yomna-quote-decor${variant === 'hero' ? ' yomna-quote-decor--hero' : ''}`}>
      <img
        src={MUZZAMMIL_SRC}
        alt={alt}
        className="yomna-quote-decor__image"
        decoding="async"
        loading="lazy"
      />
    </aside>
  );
}
