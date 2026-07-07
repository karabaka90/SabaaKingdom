import Box from '@mui/material/Box';
import Fab from '@mui/material/Fab';
import Button from '@mui/material/Button';
import Typography from '@mui/material/Typography';
import LinearProgress from '@mui/material/LinearProgress';
import Alert from '@mui/material/Alert';
import Chip from '@mui/material/Chip';
import { Mic, Square, Headphones, Play } from 'lucide-react';
import { useUiLanguage } from '../../i18n/index.js';
import useQuranRecording from '../../hooks/useQuranRecording.js';

export default function AudioRecorder({
  onSubmit,
  uploadProgress,
  maxRecordingSeconds = 0,
  verseText = '',
}) {
  const { t } = useUiLanguage();
  const {
    status,
    error,
    limitReached,
    audioUrl,
    audioBlob,
    durationSec,
    start,
    stop,
    reset,
    isRecording,
    hasRecording,
  } = useQuranRecording(maxRecordingSeconds);

  const busy = uploadProgress === 'uploading' || uploadProgress === 'analyzing';
  const limitLabel = maxRecordingSeconds > 0
    ? t('hifz.maxRecording', { seconds: maxRecordingSeconds })
    : '';

  async function handleSubmit() {
    if (!audioBlob || busy) return;
    try {
      await onSubmit(audioBlob, durationSec);
    } catch {
      // parent handles error
    }
  }

  function handleListen() {
    if (!verseText || typeof window === 'undefined') return;
    window.speechSynthesis?.cancel();
    const utterance = new SpeechSynthesisUtterance(verseText);
    utterance.lang = 'ar-SA';
    utterance.rate = 0.85;
    window.speechSynthesis?.speak(utterance);
  }

  const phaseLabel = uploadProgress === 'uploading'
    ? t('hifz.uploading')
    : uploadProgress === 'analyzing'
      ? t('hifz.analyzing')
      : isRecording
        ? t('hifz.recording')
        : hasRecording
          ? t('hifz.recorded')
          : '';

  function handleMicClick() {
    if (busy) return;
    if (isRecording) {
      stop();
      return;
    }
    if (hasRecording) return;
    start();
  }

  return (
    <Box className="yomna-mic-section" data-testid="quran-recorder">
      <Box className="yomna-mic-controls">
        <Typography
          component="p"
          className="yomna-ready-label yomna-mic-controls__label"
        >
          {t('yomnaLuxury.readyToRecite')}
        </Typography>

        <Box className="yomna-mic-controls__fab">
          <Fab
            color="primary"
            className={`yomna-mic-fab${isRecording ? ' yomna-mic-fab--recording' : ''}`}
            onClick={handleMicClick}
            disabled={busy || hasRecording}
            aria-label={t('hifz.startReading')}
            data-testid={isRecording ? 'quran-stop-recording' : 'quran-start-recording'}
          >
            {isRecording ? <Square size={28} fill="currentColor" /> : <Mic size={32} strokeWidth={1.75} />}
          </Fab>
        </Box>

        <Button
          className="yomna-listen-btn yomna-mic-controls__listen"
          startIcon={<Headphones size={18} strokeWidth={1.5} />}
          endIcon={<Play size={16} strokeWidth={1.5} />}
          onClick={handleListen}
          disabled={!verseText || isRecording}
          data-testid="yomna-listen-verse"
        >
          {t('yomnaLuxury.listenVerse')}
        </Button>
      </Box>

      <Typography variant="body2" color="text.secondary" align="center" sx={{ mb: 1.5 }}>
        {phaseLabel || t('yomnaLuxury.reciteAction')}
      </Typography>

      {isRecording && (
        <Box sx={{ display: 'flex', justifyContent: 'center', mb: 1.5 }}>
          <Chip
            size="small"
            label={`${durationSec}s${maxRecordingSeconds > 0 ? ` / ${maxRecordingSeconds}s` : ''}`}
            color="primary"
            variant="outlined"
            data-testid="quran-recording-duration"
          />
        </Box>
      )}

      {hasRecording && !isRecording && (
        <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1, justifyContent: 'center', mb: 2 }}>
          <Button
            variant="contained"
            color="primary"
            onClick={handleSubmit}
            disabled={busy}
            data-testid="quran-submit-recording"
          >
            {t('hifz.analyze')}
          </Button>
          <Button
            variant="outlined"
            color="secondary"
            onClick={reset}
            disabled={busy}
            data-testid="quran-retry-recording"
          >
            {t('hifz.retry')}
          </Button>
        </Box>
      )}

      {limitLabel && (
        <Typography variant="caption" color="text.secondary" display="block" align="center" sx={{ mb: 1 }}>
          {limitLabel}
        </Typography>
      )}

      {limitReached && (
        <Alert severity="info" sx={{ mb: 1.5, borderRadius: 3 }} data-testid="quran-recording-limit">
          {t('hifz.recordingLimitReached', { seconds: maxRecordingSeconds })}
        </Alert>
      )}

      {error && (
        <Alert severity="warning" sx={{ mb: 1.5, borderRadius: 3 }}>
          {error}
        </Alert>
      )}

      {audioUrl && (
        <Box component="audio" controls src={audioUrl} sx={{ width: '100%', mb: 1 }} data-testid="quran-audio-preview">
          <track kind="captions" />
        </Box>
      )}

      {(uploadProgress === 'uploading' || uploadProgress === 'analyzing') && (
        <LinearProgress
          variant="determinate"
          value={uploadProgress === 'uploading' ? 45 : 85}
          sx={{ borderRadius: 2, height: 6, mb: 1 }}
        />
      )}
    </Box>
  );
}
