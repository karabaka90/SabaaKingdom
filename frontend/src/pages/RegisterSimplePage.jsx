import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { extractApiError } from '../apiError.js';
import { registerAppStart } from '../api.js';
import { useUiLanguage } from '../i18n/index.js';

export default function RegisterSimplePage() {
  const nav = useNavigate();
  const { t } = useUiLanguage();
  const [displayName, setDisplayName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [phone, setPhone] = useState('');
  const [city, setCity] = useState('');
  const [country, setCountry] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  async function handleSubmit(e) {
    e.preventDefault();
    setError('');
    setLoading(true);
    try {
      await registerAppStart({
        userType: 'SIMPLE_USER',
        email: email.trim(),
        password,
        displayName: displayName.trim(),
        phone: phone.trim() || undefined,
        city: city.trim() || undefined,
        country: country.trim() || undefined,
      });
      nav('/inscription/verifier', { state: { email: email.trim() }, replace: true });
    } catch (err) {
      setError(extractApiError(err, t('register.errorDefault')));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container py-5" style={{ maxWidth: 420 }} data-testid="register-simple-page">
      <h1 className="h4 mb-2">{t('register.simpleTitle')}</h1>
      <p className="small text-muted mb-4">{t('register.simpleSubtitle')}</p>
      <form onSubmit={handleSubmit} className="card p-4 shadow-sm">
        <label className="form-label small">{t('register.displayNameLabel')}</label>
        <input
          className="form-control form-control-sm mb-3"
          autoComplete="nickname"
          placeholder={t('register.displayNamePlaceholder')}
          value={displayName}
          onChange={(e) => setDisplayName(e.target.value)}
          required
          maxLength={160}
        />
        <label className="form-label small">{t('common.email')}</label>
        <input
          type="email"
          className="form-control form-control-sm mb-3"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <label className="form-label small">{t('register.passwordHint')}</label>
        <input
          type="password"
          className="form-control form-control-sm mb-3"
          autoComplete="new-password"
          minLength={8}
          maxLength={72}
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          required
        />
        <p className="small text-muted mb-2">{t('register.optionalContact')}</p>
        <label className="form-label small">{t('register.phone')}</label>
        <input
          className="form-control form-control-sm mb-2"
          autoComplete="tel"
          value={phone}
          onChange={(e) => setPhone(e.target.value)}
          maxLength={32}
        />
        <label className="form-label small">{t('register.city')}</label>
        <input
          className="form-control form-control-sm mb-2"
          autoComplete="address-level2"
          value={city}
          onChange={(e) => setCity(e.target.value)}
          maxLength={120}
        />
        <label className="form-label small">{t('register.country')}</label>
        <input
          className="form-control form-control-sm mb-3"
          autoComplete="country-name"
          value={country}
          onChange={(e) => setCountry(e.target.value)}
          maxLength={80}
        />
        {error && <div className="alert alert-danger py-2 small mb-0">{error}</div>}
        <div className="d-flex flex-column gap-2 mt-3">
          <button type="submit" className="btn btn-dark" disabled={loading}>
            {loading ? t('common.sending') : t('common.continue')}
          </button>
          <div className="d-flex justify-content-between small">
            <Link to="/inscription">{t('register.otherAccountType')}</Link>
            <Link to="/connexion">{t('register.alreadyRegistered')}</Link>
          </div>
        </div>
      </form>
    </div>
  );
}
