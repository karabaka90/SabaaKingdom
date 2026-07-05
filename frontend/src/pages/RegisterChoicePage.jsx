import { Link } from 'react-router-dom';
import { useUiLanguage } from '../i18n/index.js';

export default function RegisterChoicePage() {
  const { t } = useUiLanguage();

  return (
    <div className="container py-5" style={{ maxWidth: 560 }} data-testid="register-choice-page">
      <h1 className="h4 mb-2">{t('register.title')}</h1>
      <p className="small text-muted mb-4">{t('register.subtitle')}</p>
      <div className="row g-3">
        <div className="col-12 col-md-6">
          <Link
            to="/inscription/particulier"
            className="text-decoration-none d-block h-100"
            data-testid="register-choice-simple"
          >
            <div className="card h-100 p-4 shadow-sm auth-choice-card">
              <h2 className="h6 mb-2">{t('register.userTitle')}</h2>
              <p className="small text-muted mb-0">{t('register.userDesc')}</p>
            </div>
          </Link>
        </div>
        <div className="col-12 col-md-6">
          <Link
            to="/inscription/ecole"
            className="text-decoration-none d-block h-100"
            data-testid="register-choice-school"
          >
            <div className="card h-100 p-4 shadow-sm auth-choice-card">
              <h2 className="h6 mb-2">{t('register.schoolTitle')}</h2>
              <p className="small text-muted mb-0">{t('register.schoolDesc')}</p>
            </div>
          </Link>
        </div>
      </div>
      <p className="small mt-4 mb-0">
        <Link to="/connexion">{t('register.alreadyAccount')}</Link>
        {' · '}
        <Link to="/">{t('common.home')}</Link>
      </p>
    </div>
  );
}
