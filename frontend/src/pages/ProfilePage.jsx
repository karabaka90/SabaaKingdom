import { useCallback, useEffect, useState } from 'react';
import { Link, Navigate } from 'react-router-dom';
import { extractApiError } from '../apiError.js';
import {
  APP_AUTH_JWT_KEY,
  APP_AUTH_USER_KEY,
  confirmAppPasswordChange,
  getAppMe,
  getBillingMe,
  patchAppProfile,
  persistAppSession,
  requestAppPasswordChange,
  startAppEmailChange,
  verifyAppEmailChangeNew,
  verifyAppEmailChangeOld,
} from '../api.js';

const PLAN_LABEL = { FREE: 'Gratuit', PRO: 'Pro', TEAM: 'Équipe' };

export default function ProfilePage() {
  const [jwt, setJwt] = useState(() => localStorage.getItem(APP_AUTH_JWT_KEY));
  const [loading, setLoading] = useState(true);
  const [user, setUser] = useState(null);
  const [billing, setBilling] = useState(null);
  const [error, setError] = useState('');
  const [ok, setOk] = useState('');

  const [displayName, setDisplayName] = useState('');
  const [schoolName, setSchoolName] = useState('');
  const [phone, setPhone] = useState('');
  const [addressLine, setAddressLine] = useState('');
  const [city, setCity] = useState('');
  const [postalCode, setPostalCode] = useState('');
  const [country, setCountry] = useState('');
  const [website, setWebsite] = useState('');

  const [pwdCode, setPwdCode] = useState('');
  const [pwdNew, setPwdNew] = useState('');
  const [pwdLoading, setPwdLoading] = useState(false);

  const [newEmail, setNewEmail] = useState('');
  const [emailChannel, setEmailChannel] = useState('EMAIL');
  const [codeOld, setCodeOld] = useState('');
  const [codeNew, setCodeNew] = useState('');
  const [emailStep, setEmailStep] = useState(0);
  const [emailLoading, setEmailLoading] = useState(false);

  const load = useCallback(async () => {
    if (!localStorage.getItem(APP_AUTH_JWT_KEY)) return;
    setLoading(true);
    setError('');
    try {
      const me = await getAppMe();
      setUser(me);
      setDisplayName(me.displayName || '');
      setSchoolName(me.schoolName || '');
      setPhone(me.phone || '');
      setAddressLine(me.addressLine || '');
      setCity(me.city || '');
      setPostalCode(me.postalCode || '');
      setCountry(me.country || '');
      setWebsite(me.website || '');
      const accountId = me.billingAccountId;
      if (accountId) {
        const b = await getBillingMe(accountId);
        setBilling(b);
      }
    } catch (e) {
      setError(extractApiError(e, 'Impossible de charger le profil'));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    setJwt(localStorage.getItem(APP_AUTH_JWT_KEY));
  }, []);

  useEffect(() => {
    if (jwt) load();
  }, [jwt, load]);

  if (!jwt) {
    return <Navigate to="/connexion" replace />;
  }

  async function handleSaveProfile(e) {
    e.preventDefault();
    setOk('');
    setError('');
    try {
      const payload = {
        displayName: displayName.trim(),
        schoolName: schoolName.trim() || undefined,
        phone: phone.trim() || undefined,
        addressLine: addressLine.trim() || undefined,
        city: city.trim() || undefined,
        postalCode: postalCode.trim() || undefined,
        country: country.trim() || undefined,
        website: website.trim() || undefined,
      };
      const me = await patchAppProfile(payload);
      setUser(me);
      localStorage.setItem(APP_AUTH_USER_KEY, JSON.stringify(me));
      window.dispatchEvent(new Event('sabaa-app-login'));
      setOk('Profil enregistré.');
    } catch (err) {
      setError(extractApiError(err, 'Enregistrement impossible'));
    }
  }

  async function handleRequestPwd() {
    setOk('');
    setError('');
    setPwdLoading(true);
    try {
      await requestAppPasswordChange();
      setOk('Un code vous a été envoyé par e-mail pour changer le mot de passe.');
    } catch (err) {
      setError(extractApiError(err, 'Envoi impossible'));
    } finally {
      setPwdLoading(false);
    }
  }

  async function handleConfirmPwd(e) {
    e.preventDefault();
    setOk('');
    setError('');
    setPwdLoading(true);
    try {
      await confirmAppPasswordChange({ code: pwdCode.trim(), newPassword: pwdNew });
      setPwdCode('');
      setPwdNew('');
      setOk('Mot de passe mis à jour.');
    } catch (err) {
      setError(extractApiError(err, 'Validation impossible'));
    } finally {
      setPwdLoading(false);
    }
  }

  async function handleStartEmail(e) {
    e.preventDefault();
    setOk('');
    setError('');
    setEmailLoading(true);
    try {
      await startAppEmailChange({
        newEmail: newEmail.trim(),
        channel: emailChannel,
      });
      setEmailStep(1);
      setOk(
        emailChannel === 'PHONE'
          ? 'Code envoyé (notification par e-mail en attendant le SMS). Saisissez-le ci-dessous.'
          : 'Code envoyé à votre adresse e-mail actuelle. Saisissez-le ci-dessous.'
      );
    } catch (err) {
      setError(extractApiError(err, 'Demande impossible'));
    } finally {
      setEmailLoading(false);
    }
  }

  async function handleVerifyOld(e) {
    e.preventDefault();
    setOk('');
    setError('');
    setEmailLoading(true);
    try {
      await verifyAppEmailChangeOld({ code: codeOld.trim() });
      setEmailStep(2);
      setCodeOld('');
      setOk('Code envoyé à la nouvelle adresse e-mail. Saisissez le second code.');
    } catch (err) {
      setError(extractApiError(err, 'Code incorrect ou expiré'));
    } finally {
      setEmailLoading(false);
    }
  }

  async function handleVerifyNew(e) {
    e.preventDefault();
    setOk('');
    setError('');
    setEmailLoading(true);
    try {
      const data = await verifyAppEmailChangeNew({ code: codeNew.trim() });
      persistAppSession(data.token, data.user);
      setCodeNew('');
      setNewEmail('');
      setEmailStep(0);
      setUser(data.user);
      setOk('Adresse e-mail mise à jour. Vous êtes reconnecté·e.');
    } catch (err) {
      setError(extractApiError(err, 'Validation impossible'));
    } finally {
      setEmailLoading(false);
    }
  }

  if (loading && !user) {
    return (
      <div className="container py-5" data-testid="profile-page">
        <p className="text-muted">Chargement…</p>
      </div>
    );
  }

  const isSchool = user?.userType === 'SCHOOL';

  return (
    <div className="container py-4 py-md-5 profile-page" data-testid="profile-page" style={{ maxWidth: 640 }}>
      <h1 className="h4 mb-3">Mon profil</h1>
      <p className="small text-muted mb-4">
        Coordonnées, sécurité du compte et offre associée à votre compte Sabaa.
      </p>

      {error && <div className="alert alert-danger py-2 small mb-3">{error}</div>}
      {ok && <div className="alert alert-success py-2 small mb-3">{ok}</div>}

      <section className="card shadow-sm mb-4 p-4">
        <h2 className="h6 mb-3">Offre & crédits</h2>
        {billing ? (
          <ul className="list-unstyled small mb-0">
            <li>
              <strong>Compte facturation :</strong> {billing.accountId}
            </li>
            <li>
              <strong>Formule :</strong> {PLAN_LABEL[billing.plan] ?? billing.plan}
            </li>
            <li>
              <strong>Pack crédits (référence) :</strong> Pack {billing.creditPackTier ?? 'S'} — crédits IA :{' '}
              {billing.aiCredits}
            </li>
            <li className="text-muted mt-2">
              Par défaut le pack de référence est le <strong>pack S</strong> tant qu’aucun achat M/L n’a été enregistré.
            </li>
          </ul>
        ) : (
          <p className="small text-muted mb-0">Chargement facturation…</p>
        )}
        <Link to="/pricing" className="btn btn-outline-secondary btn-sm mt-3">
          Voir les offres et packs
        </Link>
      </section>

      <section className="card shadow-sm mb-4 p-4">
        <h2 className="h6 mb-3">Données du profil</h2>
        <form onSubmit={handleSaveProfile}>
          {isSchool && (
            <>
              <label className="form-label small">Nom de l’établissement</label>
              <input
                className="form-control form-control-sm mb-2"
                value={schoolName}
                onChange={(e) => setSchoolName(e.target.value)}
                required
                maxLength={200}
              />
            </>
          )}
          <label className="form-label small">{isSchool ? 'Contact (nom affiché)' : 'Nom ou pseudo'}</label>
          <input
            className="form-control form-control-sm mb-2"
            value={displayName}
            onChange={(e) => setDisplayName(e.target.value)}
            required
            maxLength={160}
          />
          <label className="form-label small">Téléphone</label>
          <input
            className="form-control form-control-sm mb-2"
            value={phone}
            onChange={(e) => setPhone(e.target.value)}
            maxLength={32}
          />
          <label className="form-label small">Adresse</label>
          <input
            className="form-control form-control-sm mb-2"
            value={addressLine}
            onChange={(e) => setAddressLine(e.target.value)}
            maxLength={255}
          />
          <div className="row g-2">
            <div className="col-md-4">
              <label className="form-label small">Code postal</label>
              <input
                className="form-control form-control-sm"
                value={postalCode}
                onChange={(e) => setPostalCode(e.target.value)}
                maxLength={32}
              />
            </div>
            <div className="col-md-8">
              <label className="form-label small">Ville</label>
              <input
                className="form-control form-control-sm"
                value={city}
                onChange={(e) => setCity(e.target.value)}
                maxLength={120}
              />
            </div>
          </div>
          <label className="form-label small mt-2">Pays</label>
          <input
            className="form-control form-control-sm mb-2"
            value={country}
            onChange={(e) => setCountry(e.target.value)}
            maxLength={80}
          />
          <label className="form-label small">Site web</label>
          <input
            className="form-control form-control-sm mb-3"
            value={website}
            onChange={(e) => setWebsite(e.target.value)}
            maxLength={320}
          />
          <button type="submit" className="btn btn-dark btn-sm">
            Enregistrer
          </button>
        </form>
      </section>

      <section className="card shadow-sm mb-4 p-4">
        <h2 className="h6 mb-2">Mot de passe</h2>
        <p className="small text-muted mb-3">
          Un code de validation est envoyé par <strong>e-mail</strong> avant de définir le nouveau mot de passe.
        </p>
        <button type="button" className="btn btn-outline-dark btn-sm mb-3" onClick={handleRequestPwd} disabled={pwdLoading}>
          {pwdLoading ? 'Envoi…' : 'Recevoir un code par e-mail'}
        </button>
        <form onSubmit={handleConfirmPwd} className="border-top pt-3">
          <label className="form-label small">Code reçu</label>
          <input
            className="form-control form-control-sm mb-2"
            value={pwdCode}
            onChange={(e) => setPwdCode(e.target.value)}
            inputMode="numeric"
            maxLength={16}
          />
          <label className="form-label small">Nouveau mot de passe (8–72 caractères)</label>
          <input
            type="password"
            className="form-control form-control-sm mb-2"
            value={pwdNew}
            onChange={(e) => setPwdNew(e.target.value)}
            minLength={8}
            maxLength={72}
            autoComplete="new-password"
          />
          <button type="submit" className="btn btn-dark btn-sm" disabled={pwdLoading}>
            Valider le nouveau mot de passe
          </button>
        </form>
      </section>

      <section className="card shadow-sm mb-4 p-4">
        <h2 className="h6 mb-2">Adresse e-mail</h2>
        <p className="small text-muted mb-3">
          <strong>Étape 1 :</strong> code vers l’ancienne adresse (ou notification « téléphone » si vous choisissez ce
          mode). <strong>Étape 2 :</strong> code vers la nouvelle adresse.
        </p>
        {emailStep === 0 && (
          <form onSubmit={handleStartEmail}>
            <label className="form-label small">Nouvelle adresse e-mail</label>
            <input
              type="email"
              className="form-control form-control-sm mb-2"
              value={newEmail}
              onChange={(e) => setNewEmail(e.target.value)}
              required
            />
            <label className="form-label small">Recevoir le premier code par</label>
            <select
              className="form-select form-select-sm mb-3"
              value={emailChannel}
              onChange={(e) => setEmailChannel(e.target.value)}
            >
              <option value="EMAIL">E-mail actuel</option>
              <option value="PHONE">Téléphone (notification e-mail en attendant SMS)</option>
            </select>
            <button type="submit" className="btn btn-dark btn-sm" disabled={emailLoading}>
              Envoyer le code (étape 1)
            </button>
          </form>
        )}
        {emailStep === 1 && (
          <form onSubmit={handleVerifyOld}>
            <p className="small mb-2">Saisissez le code reçu (étape 1).</p>
            <input
              className="form-control form-control-sm mb-2"
              value={codeOld}
              onChange={(e) => setCodeOld(e.target.value)}
              inputMode="numeric"
              maxLength={16}
              required
            />
            <button type="submit" className="btn btn-dark btn-sm me-2" disabled={emailLoading}>
              Valider et recevoir le code sur la nouvelle e-mail
            </button>
            <button
              type="button"
              className="btn btn-link btn-sm"
              onClick={() => {
                setEmailStep(0);
                setCodeOld('');
              }}
            >
              Annuler
            </button>
          </form>
        )}
        {emailStep === 2 && (
          <form onSubmit={handleVerifyNew}>
            <p className="small mb-2">Saisissez le code reçu sur la <strong>nouvelle</strong> adresse e-mail.</p>
            <input
              className="form-control form-control-sm mb-2"
              value={codeNew}
              onChange={(e) => setCodeNew(e.target.value)}
              inputMode="numeric"
              maxLength={16}
              required
            />
            <button type="submit" className="btn btn-dark btn-sm me-2" disabled={emailLoading}>
              Confirmer la nouvelle adresse
            </button>
            <button
              type="button"
              className="btn btn-link btn-sm"
              onClick={() => {
                setEmailStep(0);
                setCodeNew('');
              }}
            >
              Annuler
            </button>
          </form>
        )}
      </section>

      <p className="small mb-0">
        <Link to="/">← Accueil</Link>
      </p>
    </div>
  );
}
