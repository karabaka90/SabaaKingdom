import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  correctGeneratedQuestion,
  createCreditsCheckout,
  getBillingMe,
  getDashboard,
  getGeneratedQuestionForEdit,
  markClaimRead,
  markQuestionReportRead,
  updateBillingMode,
  loadQuestionBank,
  updateQuranSettings,
} from '../api.js';
import { extractApiError } from '../apiError.js';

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
  if (mode === 'BANK') return 'Banque locale';
  if (mode === 'OPENAI') return 'OPENAI';
  if (mode === 'MIXED') return 'Mixte (OpenAI + fallback)';
  if (mode === 'FALLBACK_EFFECTIVE') return 'Fallback (OpenAI indisponible)';
  if (mode === 'FALLBACK_ONLY') return 'Banque locale';
  return mode || '-';
}

function sessionStatusLabel(status) {
  const normalized = String(status || '').trim().toUpperCase();
  if (normalized === 'RUNNING' || normalized === 'STARTED') return 'Démarrée';
  if (normalized === 'WAITING') return 'En attente';
  if (normalized === 'FINISHED') return 'Terminée';
  return status || '-';
}

function sessionStatusBadgeClass(status) {
  const normalized = String(status || '').trim().toUpperCase();
  if (normalized === 'RUNNING' || normalized === 'STARTED') return 'text-bg-success';
  if (normalized === 'WAITING') return 'text-bg-secondary';
  if (normalized === 'FINISHED') return 'text-bg-dark';
  return 'text-bg-light text-dark';
}

export default function DashboardPage({ onLogout }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [updatingMode, setUpdatingMode] = useState(false);
  const [loadingBank, setLoadingBank] = useState(false);
  const [billing, setBilling] = useState(null);
  const [loadingBilling, setLoadingBilling] = useState(false);
  const [detailsExpanded, setDetailsExpanded] = useState(false);
  const [claimsExpanded, setClaimsExpanded] = useState(false);
  const [bankReportsExpanded, setBankReportsExpanded] = useState(false);
  const [correctionModal, setCorrectionModal] = useState(null);
  const [correctionLoading, setCorrectionLoading] = useState(false);
  const [correctionQuestionText, setCorrectionQuestionText] = useState('');
  const [correctionChoices, setCorrectionChoices] = useState(['', '', '', '']);
  const [correctionCorrectIndex, setCorrectionCorrectIndex] = useState(0);
  const [correctionSaving, setCorrectionSaving] = useState(false);
  const [quranGuestLimit, setQuranGuestLimit] = useState('3');
  const [quranUserLimit, setQuranUserLimit] = useState('30');
  const [quranSchoolLimit, setQuranSchoolLimit] = useState('60');
  const [quranMaxVerses, setQuranMaxVerses] = useState('30');
  const [quranMaxRecording, setQuranMaxRecording] = useState('180');
  const [savingQuranSettings, setSavingQuranSettings] = useState(false);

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

  useEffect(() => {
    const q = data?.quranSettings;
    if (!q) return;
    setQuranGuestLimit(String(q.dailyLimitGuest ?? 3));
    setQuranUserLimit(String(q.dailyLimitSimpleUser ?? 30));
    setQuranSchoolLimit(String(q.dailyLimitSchool ?? 60));
    setQuranMaxVerses(String(q.maxVersesPerSession ?? 30));
    setQuranMaxRecording(String(q.maxRecordingSeconds ?? 180));
  }, [data?.quranSettings]);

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

  async function changeBillingMode(mode) {
    setUpdatingMode(true);
    setError('');
    try {
      const updated = await updateBillingMode(mode);
      setData(updated);
    } catch (e) {
      setError('Impossible de changer le mode billing.');
    } finally {
      setUpdatingMode(false);
    }
  }

  async function handleLoadQuestionBank() {
    setLoadingBank(true);
    setError('');
    try {
      const updated = await loadQuestionBank(50);
      setData(updated);
    } catch (e) {
      setError(extractApiError(e, 'Impossible de charger la banque de questions.'));
    } finally {
      setLoadingBank(false);
    }
  }

  async function saveQuranSettings() {
    setSavingQuranSettings(true);
    setError('');
    try {
      const updated = await updateQuranSettings({
        dailyLimitGuest: Number(quranGuestLimit),
        dailyLimitSimpleUser: Number(quranUserLimit),
        dailyLimitSchool: Number(quranSchoolLimit),
        maxVersesPerSession: Number(quranMaxVerses),
        maxRecordingSeconds: Number(quranMaxRecording),
      });
      setData(updated);
    } catch (e) {
      setError('Impossible de sauvegarder les quotas Forteresse de YOMNA.');
    } finally {
      setSavingQuranSettings(false);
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
      setError(extractApiError(e, 'Impossible de lancer le checkout credits.'));
    }
  }

  async function markAsRead(claimId) {
    setError('');
    try {
      const updated = await markClaimRead(claimId);
      setData(updated);
    } catch (e) {
      setError(extractApiError(e, 'Impossible de marquer la reclamation comme lue.'));
    }
  }

  async function markBankReportReadOnly(reportId) {
    setError('');
    try {
      const updated = await markQuestionReportRead(reportId);
      setData(updated);
    } catch (e) {
      setError(extractApiError(e, 'Impossible de marquer le signalement comme lu.'));
    }
  }

  async function openBankReportCorrection(report) {
    setError('');
    setCorrectionModal({
      questionId: report.questionId,
      reportId: report.id,
      reportText: report.reportText ?? '',
      reporterEmail: report.reporterEmail ?? '',
    });
    setCorrectionLoading(true);
    try {
      const d = await getGeneratedQuestionForEdit(report.questionId);
      setCorrectionQuestionText(d.questionText || '');
      setCorrectionChoices(Array.isArray(d.choices) && d.choices.length === 4 ? [...d.choices] : ['', '', '', '']);
      setCorrectionCorrectIndex(Number.isInteger(d.correctIndex) ? d.correctIndex : 0);
      const updated = await markQuestionReportRead(report.id);
      setData(updated);
    } catch (e) {
      setError(extractApiError(e, 'Impossible de charger la question.'));
      setCorrectionModal(null);
    } finally {
      setCorrectionLoading(false);
    }
  }

  async function saveBankCorrection() {
    if (!correctionModal) return;
    setCorrectionSaving(true);
    setError('');
    try {
      const updated = await correctGeneratedQuestion(correctionModal.questionId, {
        questionText: correctionQuestionText,
        choices: correctionChoices,
        correctIndex: correctionCorrectIndex,
      });
      setData(updated);
      setCorrectionModal(null);
    } catch (e) {
      setError(extractApiError(e, 'Enregistrement impossible.'));
    } finally {
      setCorrectionSaving(false);
    }
  }

  function setChoiceAt(i, value) {
    setCorrectionChoices((prev) => {
      const next = [...prev];
      next[i] = value;
      return next;
    });
  }

  return (
    <div className="container py-3 py-md-4" data-testid="dashboard-page">
      <div className="d-flex justify-content-between align-items-center mb-3">
        <h2 className="h4 mb-0">Dashboard Sabaa</h2>
        <div className="d-flex gap-2">
          <button className="btn btn-outline-dark btn-sm" onClick={load}>Actualiser</button>
          <Link to="/pricing" className="btn btn-outline-primary btn-sm">Tarifs</Link>
          <Link to="/" className="btn btn-outline-secondary btn-sm">Accueil</Link>
          {typeof onLogout === 'function' && (
            <button type="button" className="btn btn-outline-danger btn-sm" onClick={onLogout}>
              Déconnexion
            </button>
          )}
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
              <button
                className={`btn btn-sm ${data?.billingMode === 'UNLIMITED_FREE' ? 'btn-dark' : 'btn-outline-dark'}`}
                onClick={() => changeBillingMode('UNLIMITED_FREE')}
                disabled={updatingMode}
              >
                Illimite gratuit
              </button>
              <button
                className={`btn btn-sm ${data?.billingMode === 'LIMITED' ? 'btn-success' : 'btn-outline-success'}`}
                onClick={() => changeBillingMode('LIMITED')}
                disabled={updatingMode}
              >
                Limite + paiement
              </button>
              {data?.paymentFlowEnabled && (
                <button className="btn btn-sm btn-outline-success" onClick={() => buyCredits('S')}>Acheter credits S</button>
              )}
            </div>
          </div>
          <div className="small text-muted mt-2">
            Mode billing: <strong>{data?.billingMode || '-'}</strong> {data?.paymentFlowEnabled ? '(paiement actif)' : '(tout gratuit)'}
          </div>
        </div>
      )}

      {!loading && data?.quranSettings && (
        <div className="card p-3 mb-3" data-testid="dashboard-quran-settings">
          <div className="d-flex flex-wrap justify-content-between align-items-start gap-2 mb-3">
            <div>
              <div className="small text-muted">Forteresse de YOMNA — quotas journaliers</div>
              <div className="fw-semibold">
                Riwaya {data.quranSettings.riwaya}
                {' · '}
                Module {data.quranSettings.enabled ? 'actif' : 'désactivé'}
              </div>
              <div className="small text-muted mt-1">
                Une analyse de récitation = 1 quota. Compteur réinitialisé chaque jour (fuseau serveur).
                {' '}
                Durée audio max : {data.quranSettings.maxRecordingSeconds ?? 180} s par récitation.
              </div>
            </div>
            <button
              type="button"
              className="btn btn-sm btn-dark"
              onClick={saveQuranSettings}
              disabled={savingQuranSettings}
              data-testid="dashboard-quran-save"
            >
              {savingQuranSettings ? 'Enregistrement…' : 'Enregistrer'}
            </button>
          </div>
          <div className="row g-3">
            <div className="col-6 col-md-3">
              <label className="form-label small mb-1" htmlFor="quran-guest-limit">Invité / jour</label>
              <input
                id="quran-guest-limit"
                type="number"
                min="0"
                className="form-control form-control-sm"
                value={quranGuestLimit}
                onChange={(e) => setQuranGuestLimit(e.target.value)}
                data-testid="quran-guest-limit"
              />
            </div>
            <div className="col-6 col-md-3">
              <label className="form-label small mb-1" htmlFor="quran-user-limit">Utilisateur / jour</label>
              <input
                id="quran-user-limit"
                type="number"
                min="0"
                className="form-control form-control-sm"
                value={quranUserLimit}
                onChange={(e) => setQuranUserLimit(e.target.value)}
                data-testid="quran-user-limit"
              />
            </div>
            <div className="col-6 col-md-3">
              <label className="form-label small mb-1" htmlFor="quran-school-limit">École / jour</label>
              <input
                id="quran-school-limit"
                type="number"
                min="0"
                className="form-control form-control-sm"
                value={quranSchoolLimit}
                onChange={(e) => setQuranSchoolLimit(e.target.value)}
                data-testid="quran-school-limit"
              />
            </div>
            <div className="col-6 col-md-3">
              <label className="form-label small mb-1" htmlFor="quran-max-verses">Versets max / session</label>
              <input
                id="quran-max-verses"
                type="number"
                min="1"
                className="form-control form-control-sm"
                value={quranMaxVerses}
                onChange={(e) => setQuranMaxVerses(e.target.value)}
                data-testid="quran-max-verses"
              />
            </div>
            <div className="col-6 col-md-3">
              <label className="form-label small mb-1" htmlFor="quran-max-recording">Durée max audio (s)</label>
              <input
                id="quran-max-recording"
                type="number"
                min="1"
                className="form-control form-control-sm"
                value={quranMaxRecording}
                onChange={(e) => setQuranMaxRecording(e.target.value)}
                data-testid="quran-max-recording"
              />
            </div>
          </div>
        </div>
      )}

      {!loading && data && (
        <div className="card p-3 mb-3">
          <div className="d-flex flex-wrap justify-content-between align-items-center gap-2">
            <div>
              <div className="small text-muted">Banque de questions</div>
              <div className="fw-semibold">
                {data.generatedQuestionBankCount ?? 0} question(s) en base
              </div>
              <div className="small text-muted mt-1">
                Les sessions piochent toujours dans la banque (statique + base).
                OpenAI sert uniquement au chargement admin.
                {' · '}
                Clé OpenAI :{' '}
                <strong className={data.openAiConfigured ? 'text-success' : 'text-warning'}>
                  {data.openAiConfigured ? 'configurée' : 'manquante ou placeholder'}
                </strong>
              </div>
              {data.lastBankLoad && (
                <div className="small text-muted mt-2">
                  Dernier chargement : {data.lastBankLoad.questionsAccepted} acceptée(s) /{' '}
                  {data.lastBankLoad.questionsRequestedTotal} demandée(s),{' '}
                  {data.lastBankLoad.openAiCalls} appel(s) API,{' '}
                  {(data.lastBankLoad.durationMs / 1000).toFixed(1)} s
                  {data.lastBankLoad.batchErrors?.length > 0 && (
                    <span className="text-warning"> · {data.lastBankLoad.batchErrors.length} lot(s) en erreur</span>
                  )}
                </div>
              )}
            </div>
            <div className="d-flex gap-2">
              <button
                type="button"
                className="btn btn-sm btn-success"
                onClick={handleLoadQuestionBank}
                disabled={loadingBank || !data.openAiConfigured}
                data-testid="load-question-bank"
              >
                {loadingBank ? 'Chargement…' : 'Charger la banque (50×3 langues)'}
              </button>
            </div>
          </div>
          <div className="small text-muted mt-2">
            Génère <strong>50 questions par langue</strong> (FR, AR, EN), soit{' '}
            <strong>10 par niveau</strong>, avec les mêmes règles de domaine et difficulté.
            Peut prendre plusieurs minutes.
          </div>
        </div>
      )}

      {!loading && data && (
        <div className="card p-3 mb-3">
          <div className="d-flex justify-content-between align-items-center mb-2">
            <button
              type="button"
              className="btn btn-link text-decoration-none p-0 d-flex align-items-center gap-2"
              onClick={() => setClaimsExpanded((v) => !v)}
              aria-expanded={claimsExpanded}
            >
              <span className="fw-semibold text-dark">Reclamations</span>
              {data.unreadClaims > 0 && <span className="unread-dot" title="Reclamations non lues" />}
              <span className="badge text-bg-dark">{claimsExpanded ? '-' : '+'}</span>
            </button>
            <span className="small text-muted">{data.unreadClaims || 0} non lue(s)</span>
          </div>
          {claimsExpanded && (
            <>
              {!data.claims?.length && <div className="small text-muted">Aucune reclamation pour le moment.</div>}
              {!!data.claims?.length && (
                <div className="table-responsive">
                  <table className="table table-sm align-middle mb-0">
                    <thead>
                      <tr>
                        <th>Etat</th>
                        <th>Session</th>
                        <th>Joueur</th>
                        <th>Question</th>
                        <th>Choix joueur</th>
                        <th>Bonne reponse site</th>
                        <th>Autres choix</th>
                        <th>Remarque</th>
                        <th>Date</th>
                        <th></th>
                      </tr>
                    </thead>
                    <tbody>
                      {data.claims.map((c) => (
                        <tr key={c.id}>
                          <td>{c.read ? <span className="badge text-bg-secondary">Lue</span> : <span className="badge text-bg-danger">Non lue</span>}</td>
                          <td>{c.sessionId}</td>
                          <td>{c.playerName}</td>
                          <td>{c.questionText || '-'}</td>
                          <td>{c.userSelectedAnswer || '-'}</td>
                          <td>{c.siteCorrectAnswer || '-'}</td>
                          <td>{Array.isArray(c.otherChoices) ? c.otherChoices.join(' | ') : '-'}</td>
                          <td>{c.message}</td>
                          <td>{c.createdAt ? new Date(c.createdAt).toLocaleString() : '-'}</td>
                          <td>
                            {!c.read && (
                              <button className="btn btn-outline-dark btn-sm" onClick={() => markAsRead(c.id)}>
                                Marquer lue
                              </button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
        </div>
      )}

      {!loading && data && (
        <div className="card p-3 mb-3">
          <div className="d-flex justify-content-between align-items-center mb-2">
            <button
              type="button"
              className="btn btn-link text-decoration-none p-0 d-flex align-items-center gap-2"
              onClick={() => setBankReportsExpanded((v) => !v)}
              aria-expanded={bankReportsExpanded}
            >
              <span className="fw-semibold text-dark">Signalements banque (questions)</span>
              {(data.unreadQuestionReports ?? 0) > 0 && (
                <span className="unread-dot" title="Signalements non lus" />
              )}
              <span className="badge text-bg-dark">{bankReportsExpanded ? '-' : '+'}</span>
            </button>
            <span className="small text-muted">{data.unreadQuestionReports ?? 0} non lu(s)</span>
          </div>
          {bankReportsExpanded && (
            <>
              {!data.questionReports?.length && (
                <div className="small text-muted">Aucun signalement sur la banque de questions.</div>
              )}
              {!!data.questionReports?.length && (
                <div className="table-responsive">
                  <table className="table table-sm align-middle mb-0">
                    <thead>
                      <tr>
                        <th>Etat</th>
                        <th>ID question</th>
                        <th>Aperçu</th>
                        <th>Email</th>
                        <th>Rapport</th>
                        <th>Date</th>
                        <th></th>
                      </tr>
                    </thead>
                    <tbody>
                      {data.questionReports.map((r) => (
                        <tr key={r.id}>
                          <td>
                            {r.readByAdmin ? (
                              <span className="badge text-bg-secondary">Lu</span>
                            ) : (
                              <span className="badge text-bg-danger">Non lu</span>
                            )}
                          </td>
                          <td>
                            <code className="small">{r.questionId}</code>
                          </td>
                          <td className="small" style={{ maxWidth: 220 }}>
                            {r.questionTextPreview || '—'}
                          </td>
                          <td className="small">{r.reporterEmail}</td>
                          <td className="small" style={{ maxWidth: 200 }}>
                            {r.reportText}
                          </td>
                          <td className="small">{r.createdAt ? new Date(r.createdAt).toLocaleString() : '—'}</td>
                          <td>
                            <div className="d-flex flex-wrap gap-1">
                              {!r.readByAdmin && (
                                <button
                                  type="button"
                                  className="btn btn-outline-secondary btn-sm"
                                  onClick={() => markBankReportReadOnly(r.id)}
                                >
                                  Marquer lu
                                </button>
                              )}
                              <button
                                type="button"
                                className="btn btn-dark btn-sm"
                                onClick={() => openBankReportCorrection(r)}
                              >
                                Corriger
                              </button>
                            </div>
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </>
          )}
        </div>
      )}

      {correctionModal && (
        <div className="claim-popup-overlay" role="dialog" aria-modal="true" aria-label="Corriger la question">
          <div className="claim-popup-card" style={{ maxWidth: 560, width: '100%' }}>
            <h3 className="h6 mb-2">Correction question banque (ID {correctionModal.questionId})</h3>
            <p className="small text-muted mb-2">
              Modifiez le texte et les réponses si besoin, cochez la bonne réponse, puis enregistrez.{' '}
              <code>reported</code> repasse à faux et les signalements sont archivés.
            </p>
            {correctionModal.reporterEmail?.trim() && (
              <div className="small mb-2">
                <span className="text-muted">E-mail du signaleur : </span>
                <span className="fw-semibold">{correctionModal.reporterEmail.trim()}</span>
              </div>
            )}
            <div className="mb-3">
              <div className="small fw-semibold text-muted mb-1">Signalement</div>
              <div
                className="small border rounded p-2 bg-light"
                style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}
              >
                {(correctionModal.reportText ?? '').trim() || '—'}
              </div>
            </div>
            {correctionLoading ? (
              <div className="py-3 text-center text-muted">Chargement…</div>
            ) : (
              <>
                <div className="mb-2">
                  <label className="form-label small fw-semibold mb-1">Question (cliquez pour modifier)</label>
                  <textarea
                    className="form-control form-control-sm"
                    rows={4}
                    value={correctionQuestionText}
                    onChange={(e) => setCorrectionQuestionText(e.target.value)}
                  />
                </div>
                <div className="mb-2">
                  <span className="small fw-semibold">Réponses (cliquez pour modifier)</span>
                  {[0, 1, 2, 3].map((i) => (
                    <div key={i} className="d-flex align-items-center gap-2 mt-2">
                      <input
                        type="radio"
                        className="form-check-input"
                        name="correctChoice"
                        checked={correctionCorrectIndex === i}
                        onChange={() => setCorrectionCorrectIndex(i)}
                        aria-label={`Bonne réponse ${String.fromCharCode(65 + i)}`}
                      />
                      <span className="text-muted small" style={{ width: 22 }}>
                        {String.fromCharCode(65 + i)}.
                      </span>
                      <input
                        type="text"
                        className="form-control form-control-sm flex-grow-1"
                        value={correctionChoices[i] ?? ''}
                        onChange={(e) => setChoiceAt(i, e.target.value)}
                        placeholder={`Choix ${String.fromCharCode(65 + i)}`}
                      />
                    </div>
                  ))}
                </div>
              </>
            )}
            <div className="d-flex gap-2 mt-3">
              <button
                type="button"
                className="btn btn-outline-dark flex-fill"
                onClick={() => setCorrectionModal(null)}
                disabled={correctionSaving}
              >
                Annuler
              </button>
              <button
                type="button"
                className="btn btn-dark flex-fill"
                onClick={() => saveBankCorrection()}
                disabled={correctionSaving || correctionLoading}
              >
                {correctionSaving ? 'Enregistrement…' : 'Enregistrer'}
              </button>
            </div>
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
            <button
              type="button"
              className="btn btn-link text-decoration-none p-0 mb-3 d-flex align-items-center gap-2"
              onClick={() => setDetailsExpanded((v) => !v)}
              aria-expanded={detailsExpanded}
            >
              <span className="fw-semibold text-dark">Détail par session et par utilisateur</span>
              <span className="badge text-bg-dark">{detailsExpanded ? '-' : '+'}</span>
            </button>

            {detailsExpanded && (
              <>
                <div className="table-responsive">
                  <table className="table table-sm align-middle">
                    <thead>
                      <tr>
                        <th>Session</th>
                        <th>Statut</th>
                        <th>Source</th>
                        <th>Appels API</th>
                        <th>Tokens</th>
                        <th>Génération (s)</th>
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
                          <td>
                            <span className={`badge ${sessionStatusBadgeClass(s.status)}`}>
                              {sessionStatusLabel(s.status)}
                            </span>
                          </td>
                          <td>{modeLabel(s.generationModeUsed)}</td>
                          <td>{s.openAiCallCount}</td>
                          <td>{s.estimatedTotalTokens}</td>
                          <td>
                            {s.generationToFirstQuestionSeconds != null
                              ? `${Number(s.generationToFirstQuestionSeconds).toFixed(1)} s`
                              : '-'}
                          </td>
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
              </>
            )}
          </div>
        </>
      )}
    </div>
  );
}
