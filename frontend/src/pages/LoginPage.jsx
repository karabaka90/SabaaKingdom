import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { extractApiError } from '../apiError.js';
import { APP_WELCOME_FLASH_KEY, loginApp, persistAppSession } from '../api.js';

export default function LoginPage() {
  const nav = useNavigate();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      const data = await loginApp({ email: email.trim(), password });
      sessionStorage.setItem(APP_WELCOME_FLASH_KEY, '1');
      persistAppSession(data.token, data.user);
      nav('/', { replace: true });
    } catch (err) {
      const msg = extractApiError(err, 'Connexion impossible');
      setError(msg);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container py-5" style={{ maxWidth: 420 }} data-testid="app-login-page">
      <h1 className="h4 mb-2">Connexion</h1>
      <p className="small text-muted mb-4">
        E-mail et mot de passe du compte Royaume de Sabaa (après validation de l’inscription).
      </p>
      <form onSubmit={handleSubmit} className="card p-4 shadow-sm">
        <label className="form-label small">E-mail</label>
        <input
          type="email"
          className="form-control form-control-sm mb-3"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <label className="form-label small">Mot de passe</label>
        <input
          type="password"
          className="form-control form-control-sm mb-3"
          autoComplete="current-password"
          maxLength={72}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        {error && <div className="alert alert-danger py-2 small mb-0">{error}</div>}
        <div className="d-flex flex-column gap-2 mt-3">
          <button type="submit" className="btn btn-dark" disabled={loading}>
            {loading ? 'Connexion…' : 'Se connecter'}
          </button>
          <div className="d-flex justify-content-between small">
            <Link to="/inscription">Créer un compte</Link>
            <Link to="/">Accueil</Link>
          </div>
        </div>
      </form>
    </div>
  );
}
