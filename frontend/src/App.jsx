import { Link, Navigate, Route, Routes } from 'react-router-dom';
import { useEffect, useState } from 'react';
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
import IslamicHeader from './components/IslamicHeader.jsx';

function FooterAuthLinks() {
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
      Profil
    </Link>
  ) : (
    <>
      <Link className="footer-meta-link footer-auth-pill" to="/inscription" data-testid="footer-register">
        Inscription
      </Link>
      <span className="footer-meta-sep" aria-hidden="true">
        {' | '}
      </span>
      <Link className="footer-meta-link footer-auth-pill" to="/connexion" data-testid="footer-login">
        Connexion
      </Link>
    </>
  );
}

export default function App() {
  return (
    <div className="app-shell">
      <IslamicHeader />
      <main className="app-content">
        <Routes>
          <Route path="/" element={<HomePage />} />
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
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      <footer className="app-footer">
        <div className="container">
          <span>© 2026 Royaume Sabaa. Tous droits réservés.</span>
          <span className="footer-meta-sep" aria-hidden="true">
            {' | '}
          </span>
          <Link className="footer-meta-link" to="/mentions-legales" data-testid="footer-mentions">
            Mentions légales
          </Link>
          <span className="footer-meta-sep" aria-hidden="true">
            {' | '}
          </span>
          <Link className="footer-meta-link" to="/politique-de-confidentialite" data-testid="footer-privacy">
            Politique de confidentialité
          </Link>
          <span className="footer-meta-sep" aria-hidden="true">
            {' | '}
          </span>
          <FooterAuthLinks />
        </div>
        <div className="footer-meta-credit">
          Réalisé par la startup <span className="footer-meta-brand">Infoclick</span>.
        </div>
      </footer>
    </div>
  );
}
