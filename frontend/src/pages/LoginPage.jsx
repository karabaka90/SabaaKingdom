import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { extractApiError } from '../apiError.js';
import { APP_WELCOME_FLASH_KEY, loginApp, persistAppSession } from '../api.js';
import { useUiLanguage } from '../i18n/index.js';

export default function LoginPage() {
  const nav = useNavigate();
  const { t } = useUiLanguage();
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
      const msg = extractApiError(err, t('login.errorDefault'));
      setError(msg);
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container py-5" style={{ maxWidth: 420 }} data-testid="app-login-page">
      <h1 className="h4 mb-2">{t('login.title')}</h1>
      <p className="small text-muted mb-4">{t('login.subtitle')}</p>
      <form onSubmit={handleSubmit} className="card p-4 shadow-sm">
        <label className="form-label small">{t('common.email')}</label>
        <input
          type="email"
          className="form-control form-control-sm mb-3"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <label className="form-label small">{t('common.password')}</label>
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
            {loading ? t('login.submitting') : t('login.submit')}
          </button>
          <div className="d-flex justify-content-between small">
            <Link to="/inscription">{t('login.createAccount')}</Link>
            <Link to="/">{t('common.home')}</Link>
          </div>
        </div>
      </form>
    </div>
  );
}
