import { Link, Navigate, Route, Routes } from 'react-router-dom';
import { Suspense, lazy, useEffect, useState } from 'react';
import { APP_AUTH_JWT_KEY } from './api.js';
import HomePage from './pages/HomePage.jsx';
import PlayPage from './pages/PlayPage.jsx';
import DashboardGate from './pages/DashboardGate.jsx';
import JoinByLinkPage from './pages/JoinByLinkPage.jsx';
import PricingPage from './pages/PricingPage.jsx';
import MentionsLegalesPage from './pages/MentionsLegalesPage.jsx';
import PolitiqueConfidentialitePage from './pages/PolitiqueConfidentialitePage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import RegisterChoicePage from './pages/RegisterChoicePage.jsx';
import RegisterSimplePage from './pages/RegisterSimplePage.jsx';
import RegisterSchoolPage from './pages/RegisterSchoolPage.jsx';
import VerifyEmailPage from './pages/VerifyEmailPage.jsx';
import ProfilePage from './pages/ProfilePage.jsx';
import HifzPage from './pages/HifzPage.jsx';
import HifzReglesPage from './pages/HifzReglesPage.jsx';
import AcademyPage from './pages/AcademyPage.jsx';
import IslamicHeader from './components/IslamicHeader.jsx';
import { useUiLanguage } from './i18n/index.js';

// Démo GitHub Pages (VITE_STATIC_DEMO=1) : l'accueil ouvre directement TASSBI7, sans backend.
import { IS_STATIC_DEMO } from './features/tassbi7/utils/demo.js';

// TASSBI7 : chargé à la demande, il n'alourdit pas le bundle des autres modules.
const Tassbi7Routes = lazy(() => import('./features/tassbi7/Tassbi7Routes.jsx'));

function FooterAuthLinks() {
  const { t } = useUiLanguage();
  const [logged, setLogged] = useState(() => Boolean(localStorage.getItem(APP_AUTH_JWT_KEY)));
  useEffect(() => {
    function sync() {
      setLogged(Boolean(localStorage.getItem(APP_AUTH_JWT_KEY)));
    }
    window.addEventListener('sabaa-app-login', sync);
    window.addEventListener('sabaa-app-logout', sync);
    window.addEventListener('storage', sync);
    return () => {
      window.removeEventListener('sabaa-app-login', sync);
      window.removeEventListener('sabaa-app-logout', sync);
      window.removeEventListener('storage', sync);
    };
  }, []);
  return logged ? (
    <Link className="footer-meta-link footer-auth-pill" to="/profil" data-testid="footer-profile">
      {t('common.profile')}
    </Link>
  ) : (
    <>
      <Link className="footer-meta-link footer-auth-pill" to="/inscription" data-testid="footer-register">
        {t('common.register')}
      </Link>
      <span className="footer-meta-sep" aria-hidden="true">
        {' | '}
      </span>
      <Link className="footer-meta-link footer-auth-pill" to="/connexion" data-testid="footer-login">
        {t('common.login')}
      </Link>
    </>
  );
}

export default function App() {
  const { t } = useUiLanguage();
  return (
    <div className="app-shell">
      <IslamicHeader />
      <main className="app-content">
        <Routes>
          <Route path="/" element={IS_STATIC_DEMO ? <Navigate to="/tassbi7" replace /> : <HomePage />} />
          <Route path="/join/:sessionId" element={<JoinByLinkPage />} />
          <Route path="/play/:sessionId" element={<PlayPage />} />
          <Route path="/dashboard" element={<DashboardGate />} />
          <Route path="/pricing" element={<PricingPage />} />
          <Route path="/mentions-legales" element={<MentionsLegalesPage />} />
          <Route path="/politique-de-confidentialite" element={<PolitiqueConfidentialitePage />} />
          <Route path="/connexion" element={<LoginPage />} />
          <Route path="/inscription" element={<RegisterChoicePage />} />
          <Route path="/inscription/particulier" element={<RegisterSimplePage />} />
          <Route path="/inscription/ecole" element={<RegisterSchoolPage />} />
          <Route path="/inscription/verifier" element={<VerifyEmailPage />} />
          <Route path="/profil" element={<ProfilePage />} />
          <Route path="/yomna" element={<HifzPage />} />
          <Route path="/yomna/regles" element={<HifzReglesPage />} />
          <Route path="/balkiss-academy" element={<AcademyPage />} />
          <Route
            path="/tassbi7/*"
            element={
              <Suspense fallback={<div className="container py-5 text-center" aria-busy="true">…</div>}>
                <Tassbi7Routes />
              </Suspense>
            }
          />
          <Route path="/hifz" element={<Navigate to="/yomna" replace />} />
          <Route path="/hifz/regles" element={<Navigate to="/yomna/regles" replace />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      <footer className="app-footer">
        <div className="container">
          <span>{t('footer.copyright')}</span>
          <span className="footer-meta-sep" aria-hidden="true">
            {' | '}
          </span>
          <Link className="footer-meta-link" to="/mentions-legales" data-testid="footer-mentions">
            {t('footer.legal')}
          </Link>
          <span className="footer-meta-sep" aria-hidden="true">
            {' | '}
          </span>
          <Link className="footer-meta-link" to="/politique-de-confidentialite" data-testid="footer-privacy">
            {t('footer.privacy')}
          </Link>
          <span className="footer-meta-sep" aria-hidden="true">
            {' | '}
          </span>
          <FooterAuthLinks />
        </div>
        <div className="footer-meta-credit">
          {t('footer.credit')} <span className="footer-meta-brand">Infoclick</span>.
        </div>
      </footer>
    </div>
  );
}
