import { useUiLanguage } from '../../../i18n/index.js';
import { getDhikr } from '../data/dhikrCatalog.js';

/**
 * Panneau vocal : mode (ciblé / intelligent), transcription TEMPORAIRE, adhkar détectés avec correction manuelle,
 * messages d'erreur. Rien n'est stocké : tout disparaît à la fermeture de l'écran.
 */
export default function VoicePanel({ mode, onModeChange, targetName, voice }) {
  const { t } = useUiLanguage();
  const { status, errorCode, interim, lastFinal, preview, detected, correct, dismissDetected } = voice;
  const showTranscript = voice.listening || interim || lastFinal;

  const message =
    status === 'unsupported'
      ? t('tassbi7.voice.unsupported')
      : status === 'denied'
        ? t('tassbi7.voice.denied')
        : errorCode === 'network'
          ? t('tassbi7.voice.network')
          : errorCode === 'audio-capture'
            ? t('tassbi7.voice.noMic')
            : errorCode === 'interrupted'
              ? t('tassbi7.voice.interrupted')
              : status === 'error'
                ? t('tassbi7.voice.error')
                : null;

  return (
    <section className="tx7-voice" aria-label={t('tassbi7.home.mic')}>
      <div className="tx7-mode" role="group" aria-label={t('tassbi7.home.mic')}>
        <button
          type="button"
          className={mode === 'targeted' ? 'is-active' : ''}
          aria-pressed={mode === 'targeted'}
          onClick={() => onModeChange('targeted')}
          data-testid="tassbi7-mode-targeted"
        >
          {t('tassbi7.home.modeTargeted')}
        </button>
        <button
          type="button"
          className={mode === 'smart' ? 'is-active' : ''}
          aria-pressed={mode === 'smart'}
          onClick={() => onModeChange('smart')}
          data-testid="tassbi7-mode-smart"
        >
          {t('tassbi7.home.modeSmart')}
        </button>
      </div>
      <p className="tx7-voice__hint">
        {mode === 'targeted'
          ? t('tassbi7.home.modeTargetedHint', { dhikr: targetName })
          : t('tassbi7.home.modeSmartHint')}
      </p>

      {message && (
        <p className="tx7-voice__alert" role="alert" data-testid="tassbi7-voice-message">
          {message}
        </p>
      )}

      {voice.listening && (
        <p className="tx7-voice__live" role="status">
          <span className="tx7-voice__dot" aria-hidden="true" /> {t('tassbi7.voice.listening')}
        </p>
      )}

      {showTranscript && (
        <div className="tx7-transcript" data-testid="tassbi7-transcript">
          <span className="tx7-transcript__label">{t('tassbi7.voice.transcript')}</span>
          <p lang="ar" dir="rtl" className="tx7-transcript__text">
            {interim || lastFinal || t('tassbi7.voice.transcriptEmpty')}
          </p>
          {preview.length > 0 && (
            <p className="tx7-transcript__preview" aria-hidden="true">
              {preview.map((p) => `${getDhikr(p.dhikrId)?.ar} ×${p.n}`).join('  ·  ')}
            </p>
          )}
        </div>
      )}

      {(detected.length > 0 || voice.listening) && (
        <div className="tx7-detected" data-testid="tassbi7-detected">
          <div className="tx7-detected__head">
            <span>{t('tassbi7.voice.detected')}</span>
            {!voice.listening && detected.length > 0 && (
              <button type="button" className="tx7-link" onClick={dismissDetected} aria-label="OK">
                ✕
              </button>
            )}
          </div>
          {detected.length === 0 ? (
            <p className="tx7-detected__empty">{t('tassbi7.voice.detectedEmpty')}</p>
          ) : (
            <ul>
              {detected.map((d) => {
                const def = getDhikr(d.dhikrId);
                return (
                  <li key={d.dhikrId}>
                    <button
                      type="button"
                      className="tx7-step"
                      onClick={() => correct(d.dhikrId, -1)}
                      disabled={d.n <= 0}
                      aria-label={t('tassbi7.voice.correctMinus', { dhikr: def?.ar })}
                    >
                      −
                    </button>
                    <span className="tx7-detected__name" lang="ar" dir="rtl">
                      {def?.ar}
                    </span>
                    <span className="tx7-detected__n">+{d.n}</span>
                    <button
                      type="button"
                      className="tx7-step"
                      onClick={() => correct(d.dhikrId, 1)}
                      aria-label={t('tassbi7.voice.correctPlus', { dhikr: def?.ar })}
                    >
                      +
                    </button>
                  </li>
                );
              })}
            </ul>
          )}
        </div>
      )}
    </section>
  );
}
