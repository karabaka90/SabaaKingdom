import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import MalekGptChat from '../components/MalekGptChat.jsx';
import Tassbi7HomeCard from '../features/tassbi7/components/Tassbi7HomeCard.jsx';
import { createSession, joinSession } from '../api.js';
import { resolveApiError } from '../apiError.js';
import { useUiLanguage } from '../i18n/index.js';

export default function HomePage() {
  const nav = useNavigate();
  const { language, setLanguage, t, languageOptions } = useUiLanguage();
  const [mode, setMode] = useState('create');
  const [firstName, setFirstName] = useState('');
  const [sessionId, setSessionId] = useState('');
  const [level, setLevel] = useState('CHILD');
  const [error, setError] = useState('');
  const [errorCode, setErrorCode] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [malekGptOpen, setMalekGptOpen] = useState(false);

  async function submit(e) {
    e.preventDefault();
    if (submitting) return;
    setError('');
    setErrorCode(null);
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
      const resolved = resolveApiError(err, t, 'home.errorDefault');
      setError(resolved.message);
      setErrorCode(resolved.code);
      setSubmitting(false);
    }
  }

  return (
    <>
      <div className="container pb-4 pb-md-5" data-testid="home-page">
        <div className="row justify-content-center">
          <div className="col-12 col-md-8 col-lg-6">
            <Tassbi7HomeCard />
            <div className="card quiz-card home-session-card p-3 p-md-4">
              {submitting && (
                <div className="home-session-loading-overlay" aria-live="polite" aria-busy="true">
                  <div className="home-session-loading-box">
                    <div className="spinner-border text-dark" role="status">
                      <span className="visually-hidden">{t('common.loading')}</span>
                    </div>
                    <p className="mb-0 mt-3 small fw-semibold text-dark">
                      {mode === 'create' ? t('home.loadingCreate') : t('home.loadingJoin')}
                    </p>
                    {mode === 'create' ? (
                      <p className="mb-0 mt-2 small text-muted">{t('home.loadingCreateHint')}</p>
                    ) : (
                      <p className="mb-0 mt-2 small text-muted">{t('home.loadingJoinHint')}</p>
                    )}
                  </div>
                </div>
              )}
              <h2 className="h4 text-center mb-1">{t('home.title')}</h2>
              <p className="text-center text-muted mb-4">{t('home.subtitle')}</p>

              <div className="btn-group w-100 mb-3">
                <button
                  type="button"
                  data-testid="home-mode-narrator"
                  className={`btn ${mode === 'create' ? 'btn-dark' : 'btn-outline-dark'}`}
                  disabled={submitting}
                  onClick={() => setMode('create')}
                >
                  {t('home.modeHost')}
                </button>
                <button
                  type="button"
                  data-testid="home-mode-join"
                  className={`btn ${mode === 'join' ? 'btn-dark' : 'btn-outline-dark'}`}
                  disabled={submitting}
                  onClick={() => setMode('join')}
                >
                  {t('home.modeJoin')}
                </button>
              </div>

              <form onSubmit={submit} className="d-grid gap-3" aria-busy={submitting} data-testid="home-session-form">
                <input
                  className="form-control form-control-lg"
                  data-testid="home-firstname"
                  placeholder={t('common.firstName')}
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
                      aria-label={t('common.uiLanguage')}
                    >
                      {languageOptions.map((opt) => (
                        <option key={opt.value} value={opt.value}>
                          {opt.label}
                        </option>
                      ))}
                    </select>
                    <select
                      className="form-select form-select-lg"
                      value={level}
                      onChange={(e) => setLevel(e.target.value)}
                      disabled={submitting}
                    >
                      <option value="CHILD">{t('home.levels.CHILD')}</option>
                      <option value="ADULT">{t('home.levels.ADULT')}</option>
                      <option value="MUSLIM_PRO">{t('home.levels.MUSLIM_PRO')}</option>
                      <option value="MUSLIM_PRO_MAX">{t('home.levels.MUSLIM_PRO_MAX')}</option>
                      <option value="MUSLIM_PRO_MAX_PLUS">{t('home.levels.MUSLIM_PRO_MAX_PLUS')}</option>
                    </select>
                    <div className="small text-muted">{t('home.levels.premiumNote')}</div>
                  </>
                ) : (
                  <input
                    className="form-control form-control-lg"
                    placeholder={t('home.sessionCodePlaceholder')}
                    value={sessionId}
                    onChange={(e) => setSessionId(e.target.value)}
                    disabled={submitting}
                    required
                  />
                )}
                {error && (
                  <div className="alert alert-danger py-2 mb-0">
                    <div>{error}</div>
                    {errorCode === 'BILLING_FREE_DAILY_LIMIT' && (
                      <button
                        type="button"
                        className="btn btn-link p-0 mt-1 fw-semibold"
                        onClick={() => nav('/pricing')}
                      >
                        {t('home.billingFreeLimitCta')}
                      </button>
                    )}
                  </div>
                )}
                <button type="submit" className="btn btn-dark big-btn" data-testid="home-submit" disabled={submitting}>
                  {submitting ? (
                    <>
                      <span className="spinner-border spinner-border-sm me-2" role="status" aria-hidden="true" />
                      {mode === 'create' ? t('home.submittingCreate') : t('home.submittingJoin')}
                    </>
                  ) : mode === 'create' ? (
                    t('home.submitCreate')
                  ) : (
                    t('home.submitJoin')
                  )}
                </button>
              </form>
              <div className="mt-3 small text-muted text-center">{t('home.disclaimer')}</div>
              <div className="mt-2 text-center">
                <button
                  type="button"
                  className="btn btn-link p-0"
                  data-testid="home-pricing-link"
                  disabled={submitting}
                  onClick={() => nav('/pricing')}
                >
                  {t('home.pricingLink')}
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
