import { useUiLanguage } from '../../../i18n/index.js';

function MicIcon() {
  return (
    <svg width="28" height="28" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <rect x="9" y="3" width="6" height="11" rx="3" stroke="currentColor" strokeWidth="1.8" />
      <path d="M5.5 11.5a6.5 6.5 0 0013 0M12 18v3" stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" />
    </svg>
  );
}

function StopIcon() {
  return (
    <svg width="26" height="26" viewBox="0 0 24 24" aria-hidden="true">
      <rect x="6" y="6" width="12" height="12" rx="2.5" fill="currentColor" />
    </svg>
  );
}

/** Bouton micro : actif uniquement après un clic explicite ; indicateur visuel quand le micro est ouvert. */
export default function VoiceRecognitionButton({ listening, onStart, onStop, disabled = false }) {
  const { t } = useUiLanguage();
  return (
    <button
      type="button"
      className={`tx7-mic${listening ? ' is-listening' : ''}`}
      onClick={listening ? onStop : onStart}
      disabled={disabled}
      aria-pressed={listening}
      aria-label={listening ? t('tassbi7.home.micStop') : t('tassbi7.home.mic')}
      title={listening ? t('tassbi7.home.micStop') : t('tassbi7.home.mic')}
      data-testid="tassbi7-mic"
    >
      {listening && <span className="tx7-mic__pulse" aria-hidden="true" />}
      {listening ? <StopIcon /> : <MicIcon />}
    </button>
  );
}
