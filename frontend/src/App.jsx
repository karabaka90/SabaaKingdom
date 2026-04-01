import { Navigate, Route, Routes } from 'react-router-dom';
import HomePage from './pages/HomePage.jsx';
import PlayPage from './pages/PlayPage.jsx';
import DashboardPage from './pages/DashboardPage.jsx';
import JoinByLinkPage from './pages/JoinByLinkPage.jsx';
import PricingPage from './pages/PricingPage.jsx';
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
          <Route path="/dashboard" element={<DashboardPage />} />
          <Route path="/pricing" element={<PricingPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
      <footer className="app-footer">
        infoclick copyright, C 2026
      </footer>
    </div>
  );
}
