import { useState } from 'react';
import { Link } from 'react-router-dom';
import { loginDashboard } from '../api.js';

export default function DashboardLogin({ onSuccess }) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await loginDashboard(username, password);
      onSuccess();
    } catch {
      setError('Identifiants incorrects ou impossible de joindre le serveur.');
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container py-5" style={{ maxWidth: 420 }} data-testid="dashboard-login-page">
      <h1 className="h4 mb-3">Connexion dashboard</h1>
      <p className="small text-muted mb-4">
        Accès réservé aux administrateurs. Les identifiants sont configurés côté serveur (
        <code className="small">ADMIN_USERNAME</code>, <code className="small">ADMIN_PASSWORD</code>).
      </p>
      <form onSubmit={handleSubmit} className="card p-4 shadow-sm" data-testid="dashboard-login-form">
        <label className="form-label small">Nom d&apos;utilisateur</label>
        <input
          className="form-control form-control-sm mb-3"
          data-testid="dashboard-username"
          autoComplete="username"
          value={username}
          onChange={(e) => setUsername(e.target.value)}
          required
        />
        <label className="form-label small">Mot de passe</label>
        <input
          type="password"
          className="form-control form-control-sm mb-3"
          data-testid="dashboard-password"
          autoComplete="current-password"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        {error && <div className="alert alert-danger py-2 small">{error}</div>}
        <div className="d-flex gap-2 mt-3">
          <Link to="/" className="btn btn-outline-secondary flex-fill">
            Accueil
          </Link>
          <button type="submit" className="btn btn-dark flex-fill" data-testid="dashboard-login-submit" disabled={loading}>
            {loading ? 'Connexion…' : 'Se connecter'}
          </button>
        </div>
      </form>
    </div>
  );
}
