import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { createSession, joinSession } from '../api.js';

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
  const [timerSeconds, setTimerSeconds] = useState(10);
  const [useSpeedScoring, setUseSpeedScoring] = useState(true);
  const [error, setError] = useState('');
  const i18n = LEVEL_LABELS[language] || LEVEL_LABELS.FRENCH;

  async function submit(e) {
    e.preventDefault();
    setError('');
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
          timerSeconds,
          useSpeedScoring,
        });
      } else {
        response = await joinSession(sessionId.trim().toUpperCase(), { firstName });
      }
      sessionStorage.setItem('quizPlayer', JSON.stringify(response));
      nav(`/play/${response.sessionId}`);
    } catch (err) {
      setError(err.response?.data?.detail || 'Impossible de continuer');
    }
  }

  return (
    <div className="container pb-4 pb-md-5">
      <div className="row justify-content-center">
        <div className="col-12 col-md-8 col-lg-6">
          <div className="card quiz-card p-3 p-md-4">
            <h2 className="h4 text-center mb-1">Quiz en temps réel</h2>
            <p className="text-center text-muted mb-4">Rapide, mobile, multi-joueurs</p>

            <div className="btn-group w-100 mb-3">
              <button className={`btn ${mode === 'create' ? 'btn-dark' : 'btn-outline-dark'}`} onClick={() => setMode('create')}>
                Narrateur
              </button>
              <button className={`btn ${mode === 'join' ? 'btn-dark' : 'btn-outline-dark'}`} onClick={() => setMode('join')}>
                Rejoindre
              </button>
            </div>

            <form onSubmit={submit} className="d-grid gap-3">
              <input
                className="form-control form-control-lg"
                placeholder="Prénom"
                value={firstName}
                onChange={(e) => setFirstName(e.target.value)}
                required
              />
              {mode === 'create' ? (
                <>
                  <select className="form-select form-select-lg" value={language} onChange={(e) => setLanguage(e.target.value)}>
                    <option value="FRENCH">Français</option>
                    <option value="ARABIC">العربية</option>
                    <option value="ENGLISH">English</option>
                  </select>
                  <select className="form-select form-select-lg" value={level} onChange={(e) => setLevel(e.target.value)}>
                    <option value="CHILD">{i18n.CHILD}</option>
                    <option value="ADULT">{i18n.ADULT}</option>
                    <option value="MUSLIM_PRO">{i18n.MUSLIM_PRO}</option>
                    <option value="MUSLIM_PRO_MAX">{i18n.MUSLIM_PRO_MAX}</option>
                    <option value="MUSLIM_PRO_MAX_PLUS">{i18n.MUSLIM_PRO_MAX_PLUS}</option>
                  </select>
                  <div className="small text-muted">{i18n.premiumNote}</div>
                  <div>
                    <label className="form-label fw-semibold">Temps par question: {timerSeconds}s</label>
                    <input
                      type="range"
                      className="form-range"
                      min="5"
                      max="20"
                      step="1"
                      value={timerSeconds}
                      onChange={(e) => setTimerSeconds(Number(e.target.value))}
                    />
                    <div className="d-flex justify-content-between small text-muted">
                      <span>5s</span><span>20s</span>
                    </div>
                  </div>
                  <div>
                    <label className="form-label fw-semibold mb-2">Mode de score</label>
                    <div className="d-grid gap-2">
                      <button
                        type="button"
                        className={`btn ${useSpeedScoring ? 'btn-dark' : 'btn-outline-dark'}`}
                        onClick={() => setUseSpeedScoring(true)}
                      >
                        Ajouter la rapidite (score actuel)
                      </button>
                      <button
                        type="button"
                        className={`btn ${!useSpeedScoring ? 'btn-dark' : 'btn-outline-dark'}`}
                        onClick={() => setUseSpeedScoring(false)}
                      >
                        Score fixe (10 points par bonne reponse)
                      </button>
                    </div>
                    <div className="small text-muted mt-1">
                      Faux ou sans reponse = 0 point.
                    </div>
                  </div>
                </>
              ) : (
                <input
                  className="form-control form-control-lg"
                  placeholder="Code session (ex: 5F2A9C10)"
                  value={sessionId}
                  onChange={(e) => setSessionId(e.target.value)}
                  required
                />
              )}
              {error && <div className="alert alert-danger py-2 mb-0">{error}</div>}
              <button className="btn btn-dark big-btn">{mode === 'create' ? 'Créer la session' : 'Entrer dans le lobby'}</button>
            </form>
            <div className="mt-3 small text-muted text-center">
              Avis: le contenu peut contenir des imprécisions et n'est pas fiable a 100%. Merci pour votre comprehension.
            </div>
            <div className="mt-2 text-center">
              <button className="btn btn-link p-0" onClick={() => nav('/pricing')}>
                Voir les tarifs et packs credits
              </button>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
