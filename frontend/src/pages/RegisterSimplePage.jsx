import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { extractApiError } from '../apiError.js';
import { registerAppStart } from '../api.js';

export default function RegisterSimplePage() {
  const nav = useNavigate();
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
      setError(extractApiError(err, 'Inscription impossible'));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container py-5" style={{ maxWidth: 420 }} data-testid="register-simple-page">
      <h1 className="h4 mb-2">Inscription — utilisateur</h1>
      <p className="small text-muted mb-4">Trois champs suffisent. Vous validerez votre e-mail à l’étape suivante.</p>
      <form onSubmit={handleSubmit} className="card p-4 shadow-sm">
        <label className="form-label small">Comment vous appeler ?</label>
        <input
          className="form-control form-control-sm mb-3"
          autoComplete="nickname"
          placeholder="Prénom ou pseudo"
          value={displayName}
          onChange={(e) => setDisplayName(e.target.value)}
          required
          maxLength={160}
        />
        <label className="form-label small">E-mail</label>
        <input
          type="email"
          className="form-control form-control-sm mb-3"
          autoComplete="email"
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          required
        />
        <label className="form-label small">Mot de passe (au moins 8 caractères)</label>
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
        <p className="small text-muted mb-2">Coordonnées (optionnel)</p>
        <label className="form-label small">Téléphone</label>
        <input
          className="form-control form-control-sm mb-2"
          autoComplete="tel"
          value={phone}
          onChange={(e) => setPhone(e.target.value)}
          maxLength={32}
        />
        <label className="form-label small">Ville</label>
        <input
          className="form-control form-control-sm mb-2"
          autoComplete="address-level2"
          value={city}
          onChange={(e) => setCity(e.target.value)}
          maxLength={120}
        />
        <label className="form-label small">Pays</label>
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
            {loading ? 'Envoi…' : 'Continuer'}
          </button>
          <div className="d-flex justify-content-between small">
            <Link to="/inscription">Autre type de compte</Link>
            <Link to="/connexion">Déjà inscrit</Link>
          </div>
        </div>
      </form>
    </div>
  );
}
