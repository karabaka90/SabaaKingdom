import { useUiLanguage } from '../../../i18n/index.js';
import FriendsGroup from '../components/FriendsGroup.jsx';
import { useGroups } from '../hooks/useGroups.js';
import { useProfile } from '../Tassbi7Context.jsx';

/** Onglet Amis : groupes privés, lien d'invitation, partage facultatif et révocable. */
export default function FriendsPage() {
  const { t } = useUiLanguage();
  const [profile] = useProfile();
  const g = useGroups({ live: true });

  const hasSharing = g.groups.some((x) => x.sharing);

  function confirmDeleteMine() {
    if (window.confirm(t('tassbi7.friends.deleteConfirm'))) g.deleteMyCounts();
  }

  return (
    <div className="tx7-friends" data-testid="tassbi7-friends">
      <h2 className="tx7-h2">{t('tassbi7.friends.title')}</h2>
      <p className="tx7-muted">{t('tassbi7.friends.privacy')}</p>

      {g.error && (
        <p className="tx7-voice__alert" role="alert" data-testid="tassbi7-friends-error">
          {t(`tassbi7.friends.errors.${g.error}`)}
        </p>
      )}
      {g.error === 'NETWORK' && <p className="tx7-muted">{t('tassbi7.friends.offline')}</p>}

      {g.groups.length === 0 ? (
        <div className="tx7-empty">
          <p>{t('tassbi7.friends.intro')}</p>
          <button
            type="button"
            className="tx7-primary tx7-primary--wide"
            disabled={g.busy}
            onClick={() => g.createGroup({ name: t('tassbi7.friends.defaultName'), displayName: profile.name })}
            data-testid="tassbi7-create-group"
          >
            {g.busy ? t('tassbi7.friends.creating') : t('tassbi7.friends.create')}
          </button>
        </div>
      ) : (
        <>
          <div className="tx7-friends__bar">
            <span className="tx7-muted">
              {t('tassbi7.friends.yourGroups')}
              {g.realtimeOn && <small className="tx7-live"> · {t('tassbi7.friends.liveOn')}</small>}
            </span>
            <button type="button" className="tx7-link" onClick={g.refreshAll} disabled={g.loading}>
              ↻ {t('tassbi7.friends.refresh')}
            </button>
          </div>
          {g.groups.map((group) => (
            <FriendsGroup
              key={group.id}
              group={group}
              data={g.countsById[group.id]}
              busy={g.busy}
              onSharing={(enabled) => g.setSharing(group, enabled)}
              onLeave={() => g.leaveGroup(group)}
            />
          ))}
          <button
            type="button"
            className="tx7-danger tx7-danger--soft"
            onClick={confirmDeleteMine}
            disabled={g.busy || !hasSharing}
            data-testid="tassbi7-delete-mine"
          >
            {t('tassbi7.friends.deleteMine')}
          </button>
        </>
      )}
    </div>
  );
}
