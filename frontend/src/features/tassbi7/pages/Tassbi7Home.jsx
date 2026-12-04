import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useUiLanguage } from '../../../i18n/index.js';
import DailySummary from '../components/DailySummary.jsx';
import DhikrCounter from '../components/DhikrCounter.jsx';
import DhikrSelector from '../components/DhikrSelector.jsx';
import DhikrVirtueCard from '../components/DhikrVirtueCard.jsx';
import VoicePanel from '../components/VoicePanel.jsx';
import VoiceRecognitionButton from '../components/VoiceRecognitionButton.jsx';
import { DEFAULT_DHIKR_ID, getDhikr } from '../data/dhikrCatalog.js';
import { useVoiceRecognition } from '../hooks/useVoiceRecognition.js';
import { pushDisplayName } from '../services/groupProfile.js';
import { useDailyState, useProfile, useTassbi7 } from '../Tassbi7Context.jsx';
import { appUrl, canNativeShare, copyText, vibrate } from '../utils/share.js';

function UndoIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M9 7L4.5 11.5 9 16M5 11.5h8.5a5 5 0 010 10H10" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  );
}

function ShareIcon() {
  return (
    <svg width="22" height="22" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <circle cx="18" cy="5.5" r="2.5" stroke="currentColor" strokeWidth="1.8" />
      <circle cx="6" cy="12" r="2.5" stroke="currentColor" strokeWidth="1.8" />
      <circle cx="18" cy="18.5" r="2.5" stroke="currentColor" strokeWidth="1.8" />
      <path d="M8.2 10.8l7.6-4M8.2 13.2l7.6 4" stroke="currentColor" strokeWidth="1.8" />
    </svg>
  );
}

/** Onglet Tasbih : prénom, total du jour, sélecteur, grand compteur, micro, annulation, partage. */
export default function Tassbi7Home() {
  const { t } = useUiLanguage();
  const { counters, api, groupsStore } = useTassbi7();
  const [profile, patchProfile] = useProfile();
  const state = useDailyState();
  const [editingName, setEditingName] = useState(false);
  const [nameDraft, setNameDraft] = useState(profile.name);
  const [showNotice, setShowNotice] = useState(false);
  const [toast, setToast] = useState('');

  const dhikr = getDhikr(profile.selectedDhikrId) ?? getDhikr(DEFAULT_DHIKR_ID);
  const count = state.counts[dhikr.id] ?? 0;
  const goal = profile.goalOverrides?.[dhikr.id] ?? dhikr.goal;
  const total = Object.values(state.counts).reduce((s, n) => s + n, 0);

  const voice = useVoiceRecognition({ counters, mode: profile.mode, targetId: dhikr.id });

  function press() {
    counters.increment(dhikr.id);
    if (profile.vibrate) vibrate(12);
  }

  function onMicStart() {
    if (voice.supported && !profile.voiceNoticeAck) {
      setShowNotice(true); // information obligatoire avant la 1re activation
      return;
    }
    voice.start();
  }

  function acknowledgeNotice() {
    patchProfile({ voiceNoticeAck: true });
    setShowNotice(false);
    voice.start();
  }

  function saveName(e) {
    e.preventDefault();
    const name = nameDraft.trim().slice(0, 24);
    patchProfile({ name });
    setEditingName(false);
    pushDisplayName({ api, groupsStore }, name); // les amis voient ce nom dans leurs groupes
  }

  async function share() {
    const text = t('tassbi7.home.shareText', { total, slogan: t('tassbi7.slogan') });
    const url = appUrl();
    if (canNativeShare()) {
      try {
        await navigator.share({ title: 'TASSBI7', text, url });
      } catch {
        /* annulé */
      }
      return;
    }
    if (await copyText(`${text} ${url}`)) {
      setToast(t('tassbi7.home.shareCopied'));
      setTimeout(() => setToast(''), 2000);
    }
  }

  return (
    <div className="tx7-home" data-testid="tassbi7-home">
      <div className="tx7-greeting">
        {editingName ? (
          <form onSubmit={saveName} className="tx7-name-form">
            <input
              className="tx7-input"
              value={nameDraft}
              maxLength={24}
              autoFocus
              placeholder={t('tassbi7.home.namePlaceholder')}
              onChange={(e) => setNameDraft(e.target.value)}
              data-testid="tassbi7-name-input"
            />
            <button type="submit" className="tx7-chip-btn">
              {t('tassbi7.home.nameSave')}
            </button>
            <small>{t('tassbi7.home.nameHint')}</small>
          </form>
        ) : (
          <button
            type="button"
            className="tx7-greeting__btn"
            onClick={() => {
              setNameDraft(profile.name);
              setEditingName(true);
            }}
            aria-label={t('tassbi7.home.nameEdit')}
            data-testid="tassbi7-greeting"
          >
            {profile.name ? t('tassbi7.home.greeting', { name: profile.name }) : t('tassbi7.home.greetingAnon')}
            <span aria-hidden="true"> ✎</span>
          </button>
        )}
        <DailySummary total={total} counts={state.counts} />
      </div>

      <DhikrSelector value={dhikr.id} onChange={(id) => patchProfile({ selectedDhikrId: id })} counts={state.counts} />

      <DhikrCounter dhikr={dhikr} count={count} goal={goal} onPress={press} />

      <div className="tx7-actions">
        <button
          type="button"
          className="tx7-round"
          onClick={() => counters.undo()}
          disabled={!counters.canUndo()}
          aria-label={counters.canUndo() ? t('tassbi7.home.undo') : t('tassbi7.home.nothingToUndo')}
          title={t('tassbi7.home.undo')}
          data-testid="tassbi7-undo"
        >
          <UndoIcon />
        </button>
        <VoiceRecognitionButton
          listening={voice.listening}
          onStart={onMicStart}
          onStop={voice.stop}
        />
        <button type="button" className="tx7-round" onClick={share} aria-label={t('tassbi7.home.share')} title={t('tassbi7.home.share')} data-testid="tassbi7-share">
          <ShareIcon />
        </button>
      </div>
      {toast && (
        <p className="tx7-toast" role="status">
          {toast}
        </p>
      )}

      <DhikrVirtueCard
        key={dhikr.id}
        dhikr={dhikr}
        count={count}
        collapsed={profile.virtueCollapsed}
        onToggle={() => patchProfile({ virtueCollapsed: !profile.virtueCollapsed })}
      />

      <VoicePanel
        mode={profile.mode}
        onModeChange={(mode) => patchProfile({ mode })}
        targetName={dhikr.ar}
        voice={voice}
      />

      <div className="tx7-quick">
        <Link to="/tassbi7/adhkar?c=morning" className="tx7-quick__link">
          ☀ {t('tassbi7.home.morning')}
        </Link>
        <Link to="/tassbi7/adhkar?c=evening" className="tx7-quick__link">
          ☾ {t('tassbi7.home.evening')}
        </Link>
      </div>

      <label className="tx7-toggle">
        <input
          type="checkbox"
          checked={profile.vibrate}
          onChange={(e) => patchProfile({ vibrate: e.target.checked })}
        />
        <span>{t('tassbi7.home.vibration')}</span>
      </label>
      <p className="tx7-footnote">{t('tassbi7.home.resetNote')}</p>

      {showNotice && (
        <div className="tx7-sheet-overlay" role="presentation">
          <div className="tx7-sheet tx7-sheet--notice" role="dialog" aria-modal="true" aria-labelledby="tx7-notice-title">
            <h2 id="tx7-notice-title" className="tx7-sheet__title">
              {t('tassbi7.voice.noticeTitle')}
            </h2>
            <p>{t('tassbi7.voice.noticeBody')}</p>
            <div className="tx7-sheet__buttons">
              <button type="button" className="tx7-chip-btn" onClick={() => setShowNotice(false)}>
                {t('tassbi7.voice.noticeCancel')}
              </button>
              <button type="button" className="tx7-primary" onClick={acknowledgeNotice} data-testid="tassbi7-notice-ack">
                {t('tassbi7.voice.noticeAck')}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
