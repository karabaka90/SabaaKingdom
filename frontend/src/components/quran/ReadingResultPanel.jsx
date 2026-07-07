import Box from '@mui/material/Box';
import Typography from '@mui/material/Typography';
import Button from '@mui/material/Button';
import CircularProgress from '@mui/material/CircularProgress';
import { useUiLanguage } from '../../i18n/index.js';
import VerseHighlighter from './VerseHighlighter.jsx';

function ScoreRing({ value }) {
  const color = value >= 90 ? '#0F6B5A' : value >= 70 ? '#C89B3C' : '#C0392B';
  const bg = value >= 90 ? '#E8F5F1' : value >= 70 ? '#FFF8EB' : '#FDEEEE';

  return (
    <Box sx={{ position: 'relative', display: 'inline-flex' }}>
      <CircularProgress
        variant="determinate"
        value={100}
        size={88}
        thickness={3}
        sx={{ color: bg }}
      />
      <CircularProgress
        variant="determinate"
        value={value}
        size={88}
        thickness={3}
        sx={{ color, position: 'absolute', left: 0 }}
      />
      <Box
        sx={{
          top: 0,
          left: 0,
          bottom: 0,
          right: 0,
          position: 'absolute',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
        }}
      >
        <Typography variant="h5" component="span" sx={{ fontWeight: 700, color }}>
          {value}%
        </Typography>
      </Box>
    </Box>
  );
}

export default function ReadingResultPanel({ result, onRetry, showWhisperText = false }) {
  const { t } = useUiLanguage();
  if (!result) return null;

  const pct = Math.round(
    result.similarityPercent
      ?? (result.recognitionScore != null ? result.recognitionScore * 100 : 0)
  );

  const charPct = Math.round((result.characterSimilarity ?? 0) * 100);
  const wordPct = Math.round((result.wordSimilarity ?? 0) * 100);
  const missing = result.missingWords?.length ?? 0;
  const incorrect = result.incorrectWords?.length ?? 0;

  return (
    <Box className="yomna-result-panel quran-result yomna-result-panel--centered" data-testid="quran-result">
      <Box className="yomna-result-panel__head">
        <Typography variant="h6" component="h2" color="primary.main" align="center">
          {t('hifz.resultTitle')}
        </Typography>
        <ScoreRing value={pct} />
      </Box>

      <Box className="yomna-result-panel__metrics">
        <Box className="yomna-metric-card yomna-metric-card--success">
          <Typography variant="caption" color="text.secondary">{t('hifz.charSimilarity')}</Typography>
          <Typography variant="h6" color="primary.main">{charPct}%</Typography>
        </Box>
        <Box className="yomna-metric-card yomna-metric-card--success">
          <Typography variant="caption" color="text.secondary">{t('hifz.wordSimilarity')}</Typography>
          <Typography variant="h6" color="primary.main">{wordPct}%</Typography>
        </Box>
        <Box className="yomna-metric-card yomna-metric-card--warning">
          <Typography variant="caption" color="text.secondary">{t('hifz.missing')}</Typography>
          <Typography variant="h6" color="secondary.dark">{missing}</Typography>
        </Box>
        <Box className="yomna-metric-card yomna-metric-card--error">
          <Typography variant="caption" color="text.secondary">{t('hifz.incorrect')}</Typography>
          <Typography variant="h6" color="error.main">{incorrect}</Typography>
        </Box>
      </Box>

      {showWhisperText && result.recognizedText && (
        <Box
          sx={{
            mb: 3,
            p: 2,
            borderRadius: 3,
            bgcolor: 'background.default',
            border: '1px solid',
            borderColor: 'divider',
          }}
          data-testid="quran-whisper-text"
        >
          <Typography variant="caption" color="text.secondary" display="block" gutterBottom>
            {t('hifz.whisperHeardTitle')}
          </Typography>
          <Typography
            component="p"
            dir="rtl"
            lang="ar"
            sx={{ fontFamily: '"Amiri", serif', fontSize: '1.25rem', lineHeight: 1.9, m: 0 }}
          >
            {result.recognizedText}
          </Typography>
          <Typography variant="caption" color="text.secondary" display="block" sx={{ mt: 1 }}>
            {t('hifz.whisperHeardHint')}
          </Typography>
        </Box>
      )}

      <VerseHighlighter referenceText={result.referenceText} highlights={result.highlights} />

      <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 2, mt: 2, justifyContent: 'center' }}>
        <Typography variant="caption" color="text.secondary">
          <Box component="span" className="quran-word quran-word--correct" sx={{ px: 0.5, mr: 0.5 }}>·</Box>
          {t('hifz.legendCorrect')}
        </Typography>
        <Typography variant="caption" color="text.secondary">
          <Box component="span" className="quran-word quran-word--minor" sx={{ px: 0.5, mr: 0.5 }}>·</Box>
          {t('hifz.legendMinor')}
        </Typography>
        <Typography variant="caption" color="text.secondary">
          <Box component="span" className="quran-word quran-word--incorrect" sx={{ px: 0.5, mr: 0.5 }}>·</Box>
          {t('hifz.legendIncorrect')}
        </Typography>
      </Box>

      <Button
        variant="outlined"
        color="primary"
        onClick={onRetry}
        sx={{ mt: 2.5, borderRadius: 3, display: 'block', mx: 'auto' }}
        data-testid="quran-result-retry"
      >
        {t('hifz.retry')}
      </Button>
    </Box>
  );
}
