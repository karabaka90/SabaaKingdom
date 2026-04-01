import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { createCreditsCheckout, getBillingMe, getDashboard, updateGenerationMode } from '../api.js';

function dayLabel(day) {
  const map = {
    MONDAY: 'Lun',
    TUESDAY: 'Mar',
    WEDNESDAY: 'Mer',
    THURSDAY: 'Jeu',
    FRIDAY: 'Ven',
    SATURDAY: 'Sam',
    SUNDAY: 'Dim',
  };
  return map[day] || day;
}

function asPercent(value, total) {
  if (!total) return '0%';
  return `${Math.round((value / total) * 100)}%`;
}

function modeLabel(mode) {
  if (mode === 'OPENAI') return 'OPENAI';
  if (mode === 'FALLBACK_ONLY') return 'FALLBACK';
  return mode || '-';
}

export default function DashboardPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [updatingMode, setUpdatingMode] = useState(false);
  const [billing, setBilling] = useState(null);
  const [loadingBilling, setLoadingBilling] = useState(false);

  async function load() {
    setLoading(true);
    setError('');
    try {
      const d = await getDashboard();
      setData(d);
    } catch (e) {
      setError("Impossible de charger le dashboard.");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
    loadBilling();
  }, []);

  async function loadBilling() {
    const accountId = localStorage.getItem('sabaaBillingAccountId');
    if (!accountId) return;
    setLoadingBilling(true);
    try {
      const b = await getBillingMe(accountId);
      setBilling(b);
    } catch {
      // silent in dashboard
    } finally {
      setLoadingBilling(false);
    }
  }

  async function changeMode(mode) {
    setUpdatingMode(true);
    setError('');
    try {
      const updated = await updateGenerationMode(mode);
      setData(updated);
    } catch (e) {
      setError('Impossible de changer le mode de generation.');
    } finally {
      setUpdatingMode(false);
    }
  }

  async function buyCredits(packCode) {
    const accountId = localStorage.getItem('sabaaBillingAccountId');
    if (!accountId) {
      setError('Aucun accountId billing. Passe par la page Tarifs.');
      return;
    }
    try {
      const result = await createCreditsCheckout({
        accountId,
        packCode,
        successUrl: `${window.location.origin}/dashboard?checkout=success`,
        cancelUrl: `${window.location.origin}/dashboard?checkout=cancel`,
      });
      window.location.href = result.url;
    } catch (e) {
      setError(e.response?.data?.detail || 'Impossible de lancer le checkout credits.');
    }
  }

  return (
    <div className="container py-3 py-md-4">
      <div className="d-flex justify-content-between align-items-center mb-3">
        <h2 className="h4 mb-0">Dashboard Sabaa</h2>
        <div className="d-flex gap-2">
          <button className="btn btn-outline-dark btn-sm" onClick={load}>Actualiser</button>
          <Link to="/pricing" className="btn btn-outline-primary btn-sm">Tarifs</Link>
          <Link to="/" className="btn btn-outline-secondary btn-sm">Accueil</Link>
        </div>
      </div>

      {!loading && (
        <div className="card p-3 mb-3">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2">
            <div>
              <div className="small text-muted">Billing</div>
              {billing ? (
                <div className="fw-semibold">
                  Plan: {billing.plan} | Credits IA: {billing.aiCredits} | Sessions aujourd'hui: {billing.todaySessions}
                </div>
              ) : (
                <div className="small text-muted">Associe un compte via la page Tarifs.</div>
              )}
            </div>
            <div className="d-flex gap-2">
              <button className="btn btn-sm btn-outline-dark" onClick={loadBilling} disabled={loadingBilling}>Refresh billing</button>
              <button className="btn btn-sm btn-outline-success" onClick={() => buyCredits('S')}>Acheter credits S</button>
            </div>
          </div>
        </div>
      )}

      {!loading && data && (
        <div className="card p-3 mb-3">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2">
            <div>
              <div className="small text-muted">Mode actuel</div>
              <div className="fw-semibold">{data.generationMode === 'OPENAI' ? 'OPENAI' : 'FALLBACK ONLY'}</div>
            </div>
            <div className="d-flex gap-2">
              <button
                className={`btn btn-sm ${data.generationMode === 'FALLBACK_ONLY' ? 'btn-dark' : 'btn-outline-dark'}`}
                onClick={() => changeMode('FALLBACK_ONLY')}
                disabled={updatingMode}
              >
                Forcer FALLBACK
              </button>
              <button
                className={`btn btn-sm ${data.generationMode === 'OPENAI' ? 'btn-success' : 'btn-outline-success'}`}
                onClick={() => changeMode('OPENAI')}
                disabled={updatingMode}
              >
                Forcer OPENAI
              </button>
            </div>
          </div>
          <div className="small text-muted mt-2">
            Par defaut, le serveur demarre en mode FALLBACK.
          </div>
        </div>
      )}

      {loading && <div className="alert alert-info">Chargement des statistiques…</div>}
      {error && <div className="alert alert-danger">{error}</div>}

      {!loading && !error && data && (
        <>
          <div className="row g-3 mb-3">
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Sessions totales</div><div className="h4 mb-0">{data.totalSessions}</div></div></div>
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Sessions ouvertes</div><div className="h4 mb-0">{data.openSessions}</div></div></div>
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Sessions terminées</div><div className="h4 mb-0">{data.finishedSessions}</div></div></div>
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Joueurs uniques</div><div className="h4 mb-0">{data.totalDistinctPlayers}</div></div></div>
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Moyenne joueurs/session</div><div className="h4 mb-0">{data.avgPlayersPerSession}</div></div></div>
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Réponses totales</div><div className="h4 mb-0">{data.totalAnswers}</div></div></div>
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Bonnes réponses</div><div className="h4 mb-0 text-success">{data.totalCorrectAnswers}</div></div></div>
            <div className="col-6 col-md-3"><div className="card p-3 h-100"><div className="text-muted small">Fausses réponses</div><div className="h4 mb-0 text-danger">{data.totalWrongAnswers}</div></div></div>
          </div>

          <div className="row g-3 mb-3">
            <div className="col-12 col-lg-6">
              <div className="card p-3 h-100">
                <h3 className="h6">Ouverture des sessions (semaine)</h3>
                {data.sessionsByWeekday.map((d) => (
                  <div key={d.day} className="mb-2">
                    <div className="d-flex justify-content-between small"><span>{dayLabel(d.day)}</span><span>{d.count}</span></div>
                    <div className="progress" role="progressbar" aria-label={d.day}>
                      <div className="progress-bar" style={{ width: asPercent(d.count, data.totalSessions || 1) }} />
                    </div>
                  </div>
                ))}
              </div>
            </div>
            <div className="col-12 col-lg-6">
              <div className="card p-3 h-100">
                <h3 className="h6">Connexions utilisateurs (semaine)</h3>
                {data.joinsByWeekday.map((d) => (
                  <div key={d.day} className="mb-2">
                    <div className="d-flex justify-content-between small"><span>{dayLabel(d.day)}</span><span>{d.count}</span></div>
                    <div className="progress" role="progressbar" aria-label={d.day}>
                      <div className="progress-bar bg-success" style={{ width: asPercent(d.count, data.totalDistinctPlayers || 1) }} />
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>

          <div className="card p-3">
            <h3 className="h6 mb-3">Détail par session et par utilisateur</h3>
            <div className="table-responsive">
              <table className="table table-sm align-middle">
                <thead>
                  <tr>
                    <th>Session</th>
                    <th>Statut</th>
                    <th>Source</th>
                    <th>Appels API</th>
                    <th>Tokens</th>
                    <th>Quota estime ($)</th>
                    <th>Niveau</th>
                    <th>Langue</th>
                    <th>Ouverte le</th>
                    <th>Users</th>
                    <th>Bonnes</th>
                    <th>Fausses</th>
                  </tr>
                </thead>
                <tbody>
                  {data.sessions.map((s) => (
                    <tr key={s.sessionId}>
                      <td>{s.sessionId}</td>
                      <td>{s.status}</td>
                      <td>{modeLabel(s.generationModeUsed)}</td>
                      <td>{s.openAiCallCount}</td>
                      <td>{s.estimatedTotalTokens}</td>
                      <td>{Number(s.estimatedQuotaUsd || 0).toFixed(6)}</td>
                      <td>{s.level}</td>
                      <td>{s.language}</td>
                      <td>{s.openedAt ? new Date(s.openedAt).toLocaleString() : '-'}</td>
                      <td>{s.totalPlayers}</td>
                      <td className="text-success">{s.totalCorrect}</td>
                      <td className="text-danger">{s.totalWrong}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            {data.sessions.map((s) => (
              <div key={`${s.sessionId}-players`} className="border rounded p-2 mb-2">
                <div className="fw-semibold mb-2">Session {s.sessionId} - Réponses par utilisateur</div>
                <div className="table-responsive">
                  <table className="table table-sm mb-0">
                    <thead>
                      <tr>
                        <th>Utilisateur</th>
                        <th>Correctes</th>
                        <th>Fausses</th>
                      </tr>
                    </thead>
                    <tbody>
                      {s.players.map((p) => (
                        <tr key={p.playerId}>
                          <td>{p.playerName}</td>
                          <td className="text-success">{p.correctAnswers}</td>
                          <td className="text-danger">{p.wrongAnswers}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            ))}
          </div>
        </>
      )}
    </div>
  );
}
