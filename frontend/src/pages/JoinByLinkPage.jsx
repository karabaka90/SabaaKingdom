import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { joinSession } from '../api.js';
import { extractApiError } from '../apiError.js';
import { useUiLanguage } from '../i18n/index.js';

export default function JoinByLinkPage() {
  const { sessionId } = useParams();
  const nav = useNavigate();
  const { t } = useUiLanguage();
  const [firstName, setFirstName] = useState('');
  const [error, setError] = useState('');
  const normalizedSessionId = (sessionId || '').trim().toUpperCase();

  async function submit(e) {
    e.preventDefault();
    setError('');
    try {
      const response = await joinSession(normalizedSessionId, { firstName });
      sessionStorage.setItem('quizPlayer', JSON.stringify(response));
      nav(`/play/${response.sessionId}`);
    } catch (err) {
      setError(extractApiError(err, t('join.errorDefault')));
    }
  }

  return (
    <div className="container py-3 py-md-4">
      <div className="row justify-content-center">
        <div className="col-12 col-md-8 col-lg-6">
          <div className="card quiz-card p-3 p-md-4">
            <h2 className="h4 text-center mb-1">{t('join.title')}</h2>
            <p className="text-center text-muted mb-3">{t('join.codeLabel', { id: normalizedSessionId })}</p>
            <form onSubmit={submit} className="d-grid gap-3">
              <input
                className="form-control form-control-lg"
                placeholder={t('common.firstName')}
                value={firstName}
                onChange={(e) => setFirstName(e.target.value)}
                required
              />
              {error && <div className="alert alert-danger py-2 mb-0">{error}</div>}
              <button className="btn btn-dark big-btn">{t('join.submit')}</button>
            </form>
            <div className="text-center mt-3">
              <Link to="/" className="btn btn-outline-secondary btn-sm">{t('common.backHome')}</Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}
