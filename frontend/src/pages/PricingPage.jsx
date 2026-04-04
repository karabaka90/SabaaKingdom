import { useState } from 'react';
import { useEffect } from 'react';
import { Link } from 'react-router-dom';
import { billingLogin, createCreditsCheckout, createSubscriptionCheckout, getBillingConfig } from '../api.js';
import { extractApiError } from '../apiError.js';

const BILLING_KEY = 'sabaaBillingAccountId';

export default function PricingPage() {
  const [accountId, setAccountId] = useState(localStorage.getItem(BILLING_KEY) || '');
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(false);
  const [config, setConfig] = useState(null);
  const [password, setPassword] = useState('');
  const [me, setMe] = useState(null);

  useEffect(() => {
    getBillingConfig().then(setConfig).catch(() => {});
  }, []);

  async function login() {
    if (!accountId.trim()) {
      setError('Identifiant obligatoire.');
      return;
    }
    if (!password.trim()) {
      setError('Mot de passe obligatoire.');
      return;
    }
    setError('');
    setLoading(true);
    try {
      const result = await billingLogin({ accountId: accountId.trim(), password });
      localStorage.setItem(BILLING_KEY, result.accountId);
      setMe(result);
    } catch (e) {
      setError(extractApiError(e, 'Connexion impossible.'));
    } finally {
      setLoading(false);
    }
  }

  async function goSubscription(planCode) {
    if (!accountId.trim()) {
      setError('Renseigne ton identifiant narrateur (email ou pseudo).');
      return;
    }
    setLoading(true);
    setError('');
    try {
      localStorage.setItem(BILLING_KEY, accountId.trim().toLowerCase());
      const result = await createSubscriptionCheckout({
        accountId: accountId.trim(),
        planCode,
        successUrl: `${window.location.origin}/dashboard?checkout=success`,
        cancelUrl: `${window.location.origin}/pricing?checkout=cancel`,
      });
      window.location.href = result.url;
    } catch (e) {
      setError(e.response?.data?.detail || 'Impossible de lancer le paiement.');
    } finally {
      setLoading(false);
    }
  }

  async function goCredits(packCode) {
    if (!accountId.trim()) {
      setError('Renseigne ton identifiant narrateur (email ou pseudo).');
      return;
    }
    setLoading(true);
    setError('');
    try {
      localStorage.setItem(BILLING_KEY, accountId.trim().toLowerCase());
      const result = await createCreditsCheckout({
        accountId: accountId.trim(),
        packCode,
        successUrl: `${window.location.origin}/dashboard?checkout=success`,
        cancelUrl: `${window.location.origin}/pricing?checkout=cancel`,
      });
      window.location.href = result.url;
    } catch (e) {
      setError(extractApiError(e, 'Impossible de lancer le paiement.'));
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="container py-3 py-md-4" data-testid="pricing-page">
      <div className="mb-3">
        <Link to="/" className="btn btn-outline-secondary btn-sm">Retour accueil</Link>
      </div>
      <h2 className="h4 mb-3">Tarifs Sabaa</h2>
      {config && !config.stripeReady && (
        <div className="alert alert-warning">
          Configuration Stripe incomplete. Missing: {config.missingKeys.join(', ')}
        </div>
      )}
      {config && !config.paymentFlowEnabled && (
        <div className="alert alert-info">
          Le mode "illimite gratuit" est actif depuis le dashboard. Le flow de paiement est desactive.
        </div>
      )}
      <div className="card p-3 mb-3">
        <label className="form-label fw-semibold">Identifiant de facturation</label>
        <input
          className="form-control"
          placeholder="ex: you@email.com ou pseudo-narrateur"
          value={accountId}
          onChange={(e) => setAccountId(e.target.value)}
        />
        <label className="form-label fw-semibold mt-3">Mot de passe</label>
        <input
          type="password"
          className="form-control"
          placeholder="Mot de passe"
          value={password}
          onChange={(e) => setPassword(e.target.value)}
        />
        <div className="d-flex gap-2 mt-3">
          <button className="btn btn-dark" onClick={login} disabled={loading}>
            Connexion
          </button>
        </div>
        <div className="small text-muted mt-2">
          Si l'identifiant n'existe pas encore, il sera cree automatiquement avec 0 credit.
        </div>
        {me && (
          <div className="alert alert-info mt-2 mb-0">
            Connecte: {me.accountId} | Plan: {me.plan} | Credits IA: {me.aiCredits}
          </div>
        )}
      </div>

      <div className="row g-3 mb-3">
        <div className="col-12 col-md-4">
          <div className="card p-3 h-100">
            <div className="h6">Free</div>
            <div className="display-6">0€</div>
            <div className="small text-muted mb-3">3 sessions/jour, mode OpenAI bloque par defaut.</div>
            <button className="btn btn-outline-dark" disabled>Plan actuel par defaut</button>
          </div>
        </div>
        <div className="col-12 col-md-4">
          <div className="card p-3 h-100">
            <div className="h6">Pro</div>
            <div className="display-6">9€/mois</div>
            <div className="small text-muted mb-3">Quotas plus larges et usage OpenAI avec credits.</div>
            <button className="btn btn-dark" onClick={() => goSubscription('PRO')} disabled={loading || (config && !config.paymentFlowEnabled)}>
              Passer Pro
            </button>
          </div>
        </div>
        <div className="col-12 col-md-4">
          <div className="card p-3 h-100">
            <div className="h6">Team</div>
            <div className="display-6">29€/mois</div>
            <div className="small text-muted mb-3">Volume plus eleve pour ecole/association.</div>
            <button className="btn btn-success" onClick={() => goSubscription('TEAM')} disabled={loading || (config && !config.paymentFlowEnabled)}>
              Passer Team
            </button>
          </div>
        </div>
      </div>

      <div className="card p-3">
        <h3 className="h6 mb-3">Packs credits IA</h3>
        <div className="d-flex flex-wrap gap-2">
          <button className="btn btn-outline-dark" onClick={() => goCredits('S')} disabled={loading || (config && !config.paymentFlowEnabled)}>Pack S</button>
          <button className="btn btn-outline-dark" onClick={() => goCredits('M')} disabled={loading || (config && !config.paymentFlowEnabled)}>Pack M</button>
          <button className="btn btn-outline-dark" onClick={() => goCredits('L')} disabled={loading || (config && !config.paymentFlowEnabled)}>Pack L</button>
        </div>
      </div>

      {error && <div className="alert alert-danger mt-3 mb-0">{error}</div>}
    </div>
  );
}
