import { useEffect, useMemo, useState } from 'react';
import { DASHBOARD_AUTH_STORAGE_KEY } from '../api.js';
import DashboardLogin from './DashboardLogin.jsx';
import DashboardPage from './DashboardPage.jsx';

export default function DashboardGate() {
  const [tokenVersion, setTokenVersion] = useState(0);

  useEffect(() => {
    const onLogout = () => setTokenVersion((v) => v + 1);
    window.addEventListener('sabaa-dashboard-logout', onLogout);
    return () => window.removeEventListener('sabaa-dashboard-logout', onLogout);
  }, []);

  const hasAuth = useMemo(
    () => !!sessionStorage.getItem(DASHBOARD_AUTH_STORAGE_KEY),
    [tokenVersion]
  );

  const handleLoginSuccess = () => setTokenVersion((v) => v + 1);

  const handleLogout = () => {
    sessionStorage.removeItem(DASHBOARD_AUTH_STORAGE_KEY);
    setTokenVersion((v) => v + 1);
  };

  if (!hasAuth) {
    return <DashboardLogin onSuccess={handleLoginSuccess} />;
  }
  return <DashboardPage onLogout={handleLogout} />;
}
