import { Link } from 'react-router-dom';
import { useUiLanguage } from '../../../i18n/index.js';
import Tassbi7Logo from './Tassbi7Logo.jsx';
import './tassbi7-card.css';

/** Carte d'entrée vers TASSBI7 sur la page d'accueil (légère : n'embarque aucun service du module). */
export default function Tassbi7HomeCard() {
  const { t } = useUiLanguage();
  return (
    <section className="tx7-card" aria-label={t('tassbi7.cardAria')} data-testid="tassbi7-home-card">
      <Tassbi7Logo size={72} />
      <div className="tx7-card__body">
        <h2 className="tx7-card__title">
          {t('tassbi7.brand')} <span lang="ar">{t('tassbi7.brandAr')}</span>
        </h2>
        <p className="tx7-card__tagline">{t('tassbi7.tagline')}</p>
        <p className="tx7-card__slogan" lang="ar" dir="rtl">
          {t('tassbi7.slogan')}
        </p>
        <Link to="/tassbi7" className="tx7-card__cta" data-testid="tassbi7-card-cta">
          {t('tassbi7.start')}
        </Link>
        <small className="tx7-card__free">{t('tassbi7.free')}</small>
      </div>
    </section>
  );
}
