import { Link, Navigate, Route, Routes } from 'react-router-dom';
import HomePage from './pages/HomePage.jsx';
import PlayPage from './pages/PlayPage.jsx';
import DashboardGate from './pages/DashboardGate.jsx';
import JoinByLinkPage from './pages/JoinByLinkPage.jsx';
import PricingPage from './pages/PricingPage.jsx';
import MentionsLegalesPage from './pages/MentionsLegalesPage.jsx';
import PolitiqueConfidentialitePage from './pages/PolitiqueConfidentialitePage.jsx';
import IslamicHeader from './components/IslamicHeader.jsx';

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
        </div>
        <div className="footer-meta-credit">
          Réalisé par la startup <span className="footer-meta-brand">Infoclick</span>.
        </div>
      </footer>
    </div>
  );
}
