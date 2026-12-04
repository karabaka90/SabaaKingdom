import { useUiLanguage } from '../../../i18n/index.js';
import { getDhikr } from '../data/dhikrCatalog.js';
import ShareGroupButton from './ShareGroupButton.jsx';

/**
 * Un groupe privé : total collectif du jour, membres (ordre d'arrivée, SANS classement), bascule de partage,
 * lien d'invitation, sortie du groupe. Les membres qui ne partagent pas sont simplement indiqués comme tels.
 */
export default function FriendsGroup({ group, data, busy, onSharing, onLeave }) {
  const { t } = useUiLanguage();

  function confirmLeave() {
    if (window.confirm(t('tassbi7.friends.leaveConfirm'))) onLeave();
  }

  return (
    <section className="tx7-group" data-testid={`tassbi7-group-${group.id}`} aria-label={group.name}>
      <header className="tx7-group__head">
        <h3>{group.name}</h3>
        {data && <p className="tx7-group__reset">{t('tassbi7.friends.resets', { tz: data.timezone })}</p>}
      </header>

      <div className="tx7-collective" data-testid="tassbi7-collective">
        <span>{t('tassbi7.friends.collective')}</span>
        <strong data-testid="tassbi7-collective-total">{data ? data.collectiveTotal : '—'}</strong>
        {data && data.collective.length > 0 && (
          <ul className="tx7-collective__list">
            {data.collective.map((c) => (
              <li key={c.dhikrId}>
                <span lang="ar" dir="rtl">
                  {getDhikr(c.dhikrId)?.ar}
                </span>
                <b>{c.count}</b>
              </li>
            ))}
          </ul>
        )}
      </div>

      <label className="tx7-switch">
        <input
          type="checkbox"
          checked={Boolean(group.sharing)}
          disabled={busy}
          onChange={(e) => onSharing(e.target.checked)}
          data-testid="tassbi7-sharing-toggle"
        />
        <span>
          <strong>{t('tassbi7.friends.sharing')}</strong>
          <small>{group.sharing ? t('tassbi7.friends.sharingOn') : t('tassbi7.friends.sharingOff')}</small>
        </span>
      </label>

      {data && (
        <div className="tx7-members">
          <h4>{t('tassbi7.friends.members')} ({data.members.length})</h4>
          <ul>
            {data.members.map((m, i) => (
              <li key={`${i}-${m.displayName}`} className={m.me ? 'is-me' : ''}>
                <span className="tx7-members__name">
                  {m.displayName}
                  {m.me && <em> ({t('tassbi7.friends.you')})</em>}
                </span>
                {m.sharingEnabled ? (
                  <span className="tx7-members__total">{m.total > 0 ? m.total : t('tassbi7.friends.noCounts')}</span>
                ) : (
                  <span className="tx7-members__off">{t('tassbi7.friends.notSharing')}</span>
                )}
              </li>
            ))}
          </ul>
        </div>
      )}

      <ShareGroupButton inviteToken={group.inviteToken} groupName={group.name} />

      <button type="button" className="tx7-danger" onClick={confirmLeave} disabled={busy} data-testid="tassbi7-leave">
        {t('tassbi7.friends.leave')}
      </button>
    </section>
  );
}
