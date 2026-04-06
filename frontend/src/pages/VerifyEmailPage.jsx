import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { extractApiError } from '../apiError.js';
import { persistAppSession, verifyAppEmail } from '../api.js';

function readEmailFromRouter(loc) {
  const fromState = loc.state?.email;
  if (fromState && String(fromState).trim()) return String(fromState).trim();
  const q = new URLSearchParams(loc.search).get('email');
  return q ? q.trim() : '';
}

export default function VerifyEmailPage() {
  const nav = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState(() => readEmailFromRouter(location));
  const [code, setCode] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  async function handleSubmit(e) {
    e.preventDefault();
    if (!email) {
      setError('Indiquez l’e-mail utilisé à l’inscription.');
      return;
    }
    setError('');
    setLoading(true);
    try {
      const data = await verifyAppEmail({ email, code: code.trim() });
      persistAppSession(data.token, data.user);
      nav('/', { replace: true });
    } catch (err) {
      setError(extractApiError(err, 'Code invalide ou expiré'));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container py-5" style={{ maxWidth: 420 }} data-testid="verify-email-page">
      <h1 className="h4 mb-2">Valider votre e-mail</h1>
      <p className="small text-muted mb-4">
        Saisissez le code à 6 chiffres reçu par e-mail. Sans serveur mail configuré, le code apparaît aussi dans les logs du
        serveur.
      </p>
      <form onSubmit={handleSubmit} className="card p-4 shadow-sm">
        <label className="form-label small">E-mail</label>
        <input
          type="email"
          className="form-control form-control-sm mb-3"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value.trim())}
          required
        />
        <label className="form-label small">Code</label>
        <input
          className="form-control form-control-sm mb-3"
          inputMode="numeric"
          autoComplete="one-time-code"
          placeholder="000000"
          maxLength={16}
          value={code}
          onChange={(e) => setCode(e.target.value.replace(/\s/g, ''))}
          required
        />
        {error && <div className="alert alert-danger py-2 small mb-0">{error}</div>}
        <div className="d-flex flex-column gap-2 mt-3">
          <button type="submit" className="btn btn-dark" disabled={loading}>
            {loading ? 'Validation…' : 'Valider et ouvrir ma session'}
          </button>
          <div className="d-flex justify-content-between small">
            <Link to="/inscription">Recommencer l’inscription</Link>
            <Link to="/connexion">J’ai déjà validé</Link>
          </div>
        </div>
      </form>
    </div>
  );
}
