import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import MalekGptChat from '../components/MalekGptChat.jsx';
import { createSession, joinSession } from '../api.js';
import { extractApiError } from '../apiError.js';

const LEVEL_LABELS = {
  FRENCH: {
    CHILD: '🌱 Apprenti du Royaume',
    ADULT: '🏹 Citoyen de Sabaa',
    MUSLIM_PRO: '🛡️ Gardien du Savoir',
    MUSLIM_PRO_MAX: '⚔️ Élite de Sabaa (bientôt 1€ / session)',
    MUSLIM_PRO_MAX_PLUS: '👑 Sage du Royaume (bientôt 2€ / session)',
    premiumNote:
      'Modèle premium prévu: Élite de Sabaa à 1€ / session, Sage du Royaume à 2€ / session.',
  },
  ARABIC: {
    CHILD: '🌱 متدرّب المملكة',
    ADULT: '🏹 مواطن سبأ',
    MUSLIM_PRO: '🛡️ حارس المعرفة',
    MUSLIM_PRO_MAX: '⚔️ نخبة سبأ (قريبًا 1€ للجلسة)',
    MUSLIM_PRO_MAX_PLUS: '👑 حكيم المملكة (قريبًا 2€ للجلسة)',
    premiumNote:
      'نظام مميز قريبًا: نخبة سبأ بـ 1€ للجلسة، وحكيم المملكة بـ 2€ للجلسة.',
  },
  ENGLISH: {
    CHILD: '🌱 Kingdom Apprentice',
    ADULT: '🏹 Citizen of Sabaa',
    MUSLIM_PRO: '🛡️ Guardian of Knowledge',
    MUSLIM_PRO_MAX: '⚔️ Elite of Sabaa (coming soon €1 / session)',
    MUSLIM_PRO_MAX_PLUS: '👑 Sage of the Kingdom (coming soon €2 / session)',
    premiumNote:
      'Future premium model: Elite of Sabaa at €1/session, Sage of the Kingdom at €2/session.',
  },
};

export default function HomePage() {
  const nav = useNavigate();
  const [mode, setMode] = useState('create');
  const [firstName, setFirstName] = useState('');
  const [sessionId, setSessionId] = useState('');
  const [language, setLanguage] = useState('FRENCH');
  const [level, setLevel] = useState('CHILD');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [malekGptOpen, setMalekGptOpen] = useState(false);
  const i18n = LEVEL_LABELS[language] || LEVEL_LABELS.FRENCH;

  async function submit(e) {
    e.preventDefault();
    if (submitting) return;
    setError('');
    setSubmitting(true);
    try {
      let response;
      if (mode === 'create') {
        const billingAccountId = (localStorage.getItem('sabaaBillingAccountId') || firstName || '').trim().toLowerCase();
        if (billingAccountId) {
          localStorage.setItem('sabaaBillingAccountId', billingAccountId);
        }
        response = await createSession({
          hostName: firstName,
          accountId: billingAccountId,
          language,
          level,
        });
      } else {
        response = await joinSession(sessionId.trim().toUpperCase(), { firstName });
      }
      sessionStorage.setItem('quizPlayer', JSON.stringify(response));
      nav(`/play/${response.sessionId}`);
    } catch (err) {
      setError(extractApiError(err, 'Impossible de continuer'));
      setSubmitting(false);
    }
  }

  return (
    <>
      <div className="container pb-4 pb-md-5" data-testid="home-page">
        <div className="row justify-content-center">
          <div className="col-12 col-md-8 col-lg-6">
            <div className="card quiz-card home-session-card p-3 p-md-4">
              {submitting && (
                <div className="home-session-loading-overlay" aria-live="polite" aria-busy="true">
                  <div className="home-session-loading-box">
                    <div className="spinner-border text-dark" role="status">
                      <span className="visually-hidden">Chargement</span>
                    </div>
                    <p className="mb-0 mt-3 small fw-semibold text-dark">
                      {mode === 'create' ? 'Création du lobby…' : 'Ouverture du lobby…'}
                    </p>
                    {mode === 'create' ? (
                      <p className="mb-0 mt-2 small text-muted">
                        Aucune génération de questions à cette étape : tu pourras tout régler dans le lobby.
                      </p>
                    ) : (
                      <p className="mb-0 mt-2 small text-muted">Connexion à la session…</p>
                    )}
                  </div>
                </div>
              )}
              <h2 className="h4 text-center mb-1">Quiz en temps réel</h2>
              <p className="text-center text-muted mb-4">Rapide, mobile, multi-joueurs</p>

              <div className="btn-group w-100 mb-3">
                <button
                  type="button"
                  data-testid="home-mode-narrator"
                  className={`btn ${mode === 'create' ? 'btn-dark' : 'btn-outline-dark'}`}
                  disabled={submitting}
                  onClick={() => setMode('create')}
                >
                  Narrateur
                </button>
                <button
                  type="button"
                  data-testid="home-mode-join"
                  className={`btn ${mode === 'join' ? 'btn-dark' : 'btn-outline-dark'}`}
                  disabled={submitting}
                  onClick={() => setMode('join')}
                >
                  Rejoindre
                </button>
              </div>

              <form onSubmit={submit} className="d-grid gap-3" aria-busy={submitting} data-testid="home-session-form">
                <input
                  className="form-control form-control-lg"
                  data-testid="home-firstname"
                  placeholder="Prénom"
                  value={firstName}
                  onChange={(e) => setFirstName(e.target.value)}
                  disabled={submitting}
                  required
                />
                {mode === 'create' ? (
                  <>
                    <select
                      className="form-select form-select-lg"
                      data-testid="home-language"
                      value={language}
                      onChange={(e) => setLanguage(e.target.value)}
                      disabled={submitting}
                    >
                      <option value="FRENCH">Français</option>
                      <option value="ARABIC">العربية</option>
                      <option value="ENGLISH">English</option>
                    </select>
                    <select
                      className="form-select form-select-lg"
                      value={level}
                      onChange={(e) => setLevel(e.target.value)}
                      disabled={submitting}
                    >
                      <option value="CHILD">{i18n.CHILD}</option>
                      <option value="ADULT">{i18n.ADULT}</option>
                      <option value="MUSLIM_PRO">{i18n.MUSLIM_PRO}</option>
                      <option value="MUSLIM_PRO_MAX">{i18n.MUSLIM_PRO_MAX}</option>
                      <option value="MUSLIM_PRO_MAX_PLUS">{i18n.MUSLIM_PRO_MAX_PLUS}</option>
                    </select>
                    <div className="small text-muted">{i18n.premiumNote}</div>
                  </>
                ) : (
                  <input
                    className="form-control form-control-lg"
                    placeholder="Code session (ex: 5F2A9C10)"
                    value={sessionId}
                    onChange={(e) => setSessionId(e.target.value)}
                    disabled={submitting}
                    required
                  />
                )}
                {error && <div className="alert alert-danger py-2 mb-0">{error}</div>}
                <button type="submit" className="btn btn-dark big-btn" data-testid="home-submit" disabled={submitting}>
                  {submitting ? (
                    <>
                      <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true" />
                      {mode === 'create' ? 'Préparation…' : 'Connexion…'}
                    </>
                  ) : mode === 'create' ? (
                    'Créer la session'
                  ) : (
                    'Entrer dans le lobby'
                  )}
                </button>
              </form>
              <div className="mt-3 small text-muted text-center">
                Avis : imprécisions possibles — merci pour votre compréhension. Nous comptons sur vos retours et vos
                signalements pour améliorer le service.
              </div>
              <div className="mt-2 text-center">
                <button
                  type="button"
                  className="btn btn-link p-0"
                  data-testid="home-pricing-link"
                  disabled={submitting}
                  onClick={() => nav('/pricing')}
                >
                  Voir les tarifs et packs credits
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>
      <MalekGptChat open={malekGptOpen} onOpenChange={setMalekGptOpen} />
    </>
  );
}
