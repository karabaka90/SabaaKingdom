import { useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useUiLanguage } from '../../../i18n/index.js';
import { useGroups } from '../hooks/useGroups.js';
import { useProfile } from '../Tassbi7Context.jsx';

/** Arrivée par lien d'invitation : aucun compte requis ; le partage des compteurs est désactivé par défaut. */
export default function JoinGroupPage() {
  const { t } = useUiLanguage();
  const { inviteToken } = useParams();
  const navigate = useNavigate();
  const [profile, patchProfile] = useProfile();
  const g = useGroups();
  const [name, setName] = useState(profile.name);
  const [share, setShare] = useState(false);

  async function submit(e) {
    e.preventDefault();
    const displayName = name.trim().slice(0, 24);
    const joined = await g.joinGroup({ inviteToken, displayName, sharingEnabled: share });
    if (joined) {
      if (displayName && !profile.name) patchProfile({ name: displayName });
      navigate('/tassbi7/friends', { replace: true });
    }
  }

  return (
    <form className="tx7-join" onSubmit={submit} data-testid="tassbi7-join">
      <h2 className="tx7-h2">{t('tassbi7.join.title')}</h2>
      <p className="tx7-muted">{t('tassbi7.join.subtitle')}</p>
      <p className="tx7-muted">{t('tassbi7.friends.privacy')}</p>

      {g.error && (
        <p className="tx7-voice__alert" role="alert" data-testid="tassbi7-join-error">
          {g.error === 'INVITE_INVALID' || g.error === 'NOT_FOUND' ? t('tassbi7.join.invalid') : t(`tassbi7.friends.errors.${g.error}`)}
        </p>
      )}

      <label className="tx7-field">
        <span>{t('tassbi7.join.name')}</span>
        <input
          className="tx7-input"
          value={name}
          maxLength={24}
          onChange={(e) => setName(e.target.value)}
          placeholder={t('tassbi7.home.namePlaceholder')}
          autoComplete="nickname"
          data-testid="tassbi7-join-name"
        />
      </label>

      <label className="tx7-switch">
        <input type="checkbox" checked={share} onChange={(e) => setShare(e.target.checked)} data-testid="tassbi7-join-share" />
        <span>
          <strong>{t('tassbi7.join.share')}</strong>
          <small>{t('tassbi7.join.shareHint')}</small>
        </span>
      </label>

      <button type="submit" className="tx7-primary tx7-primary--wide" disabled={g.busy} data-testid="tassbi7-join-submit">
        {g.busy ? t('tassbi7.join.joining') : t('tassbi7.join.submit')}
      </button>
    </form>
  );
}
