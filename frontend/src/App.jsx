import { Navigate, Route, Routes } from 'react-router-dom';
import HomePage from './pages/HomePage.jsx';
import PlayPage from './pages/PlayPage.jsx';
import IslamicHeader from './components/IslamicHeader.jsx';

export default function App() {
  return (
    <div className="app-shell">
      <IslamicHeader />
      <Routes>
        <Route path="/" element={<HomePage />} />
        <Route path="/play/:sessionId" element={<PlayPage />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </div>
  );
}
