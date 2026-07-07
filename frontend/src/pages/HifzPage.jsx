import { useCallback, useEffect, useMemo, useState } from 'react';
import { ThemeProvider } from '@mui/material/styles';
import CssBaseline from '@mui/material/CssBaseline';
import Box from '@mui/material/Box';
import Container from '@mui/material/Container';
import Paper from '@mui/material/Paper';
import Grid from '@mui/material/Grid';
import FormControl from '@mui/material/FormControl';
import InputLabel from '@mui/material/InputLabel';
import Select from '@mui/material/Select';
import MenuItem from '@mui/material/MenuItem';
import FormControlLabel from '@mui/material/FormControlLabel';
import Checkbox from '@mui/material/Checkbox';
import Alert from '@mui/material/Alert';
import Typography from '@mui/material/Typography';
import CircularProgress from '@mui/material/CircularProgress';
import { useUiLanguage } from '../i18n/index.js';
import { resolveApiError } from '../apiError.js';
import {
  analyzeQuranSession,
  getQuranConfig,
  getQuranSurahs,
  getQuranVerses,
  startQuranSession,
  QURAN_RIWAYA_KEY,
} from '../api.js';
import AudioRecorder from '../components/quran/AudioRecorder.jsx';
import ReadingResultPanel from '../components/quran/ReadingResultPanel.jsx';
import YomnaHeroCard from '../components/yomna/YomnaHeroCard.jsx';
import YomnaVerseDisplay from '../components/yomna/YomnaVerseDisplay.jsx';
import { verseSelectLabel } from '../utils/quranText.js';
import yomnaTheme from '../theme/yomnaTheme.js';
import '../styles/yomna-luxury.css';

const INITIAL_VERSE_DISPLAY = 5;
const SHOW_WHISPER_KEY = 'hifzShowWhisperText';

function readShowWhisperPref() {
  try {
    const v = localStorage.getItem(SHOW_WHISPER_KEY);
    if (v === null) return true;
    return v === 'true';
  } catch {
    return true;
  }
}

function readRiwayaPref(defaultRiwaya = 'QALUN') {
  try {
    const v = localStorage.getItem(QURAN_RIWAYA_KEY);
    return v || defaultRiwaya;
  } catch {
    return defaultRiwaya;
  }
}

const RIWAYA_OPTIONS = [
  { value: 'HAFS', labelKey: 'hifz.riwayaHafs' },
  { value: 'QALUN', labelKey: 'hifz.riwayaQalun' },
  { value: 'WARSH', labelKey: 'hifz.riwayaWarsh' },
];

export default function HifzPage() {
  const { t } = useUiLanguage();
  const [surahs, setSurahs] = useState([]);
  const [verses, setVerses] = useState([]);
  const [surahNumber, setSurahNumber] = useState(1);
  const [fromAyah, setFromAyah] = useState(1);
  const [toAyah, setToAyah] = useState(1);
  const [sessionId, setSessionId] = useState(null);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [uploadPhase, setUploadPhase] = useState('');
  const [versesExpanded, setVersesExpanded] = useState(false);
  const [maxRecordingSeconds, setMaxRecordingSeconds] = useState(180);
  const [showWhisperText, setShowWhisperText] = useState(readShowWhisperPref);
  const [riwaya, setRiwaya] = useState(() => readRiwayaPref());
  const [availableRiwayas, setAvailableRiwayas] = useState(['HAFS', 'QALUN', 'WARSH']);

  const selectedVerses = useMemo(
    () => verses.filter((v) => v.ayahNumber >= fromAyah && v.ayahNumber <= toAyah),
    [verses, fromAyah, toAyah]
  );

  const hiddenVerseCount = Math.max(0, selectedVerses.length - INITIAL_VERSE_DISPLAY);
  const visibleVerses = versesExpanded || hiddenVerseCount === 0
    ? selectedVerses
    : selectedVerses.slice(0, INITIAL_VERSE_DISPLAY);

  const verseTextForListen = useMemo(
    () => selectedVerses.map((v) => v.textUthmani).join(' '),
    [selectedVerses]
  );

  useEffect(() => {
    setVersesExpanded(false);
  }, [surahNumber, fromAyah, toAyah, riwaya]);

  useEffect(() => {
    getQuranConfig()
      .then((cfg) => {
        if (cfg?.maxRecordingSeconds > 0) {
          setMaxRecordingSeconds(cfg.maxRecordingSeconds);
        }
        if (cfg?.riwayas?.length) {
          setAvailableRiwayas(cfg.riwayas);
          const preferred = readRiwayaPref(cfg.defaultRiwaya || 'QALUN');
          setRiwaya(cfg.riwayas.includes(preferred) ? preferred : cfg.riwayas[0]);
        }
      })
      .catch(() => {
        // garde les valeurs par défaut
      });
  }, []);

  useEffect(() => {
    setLoading(true);
    setError('');
    getQuranSurahs(riwaya)
      .then((data) => {
        setSurahs(data);
        if (data.length > 0) {
          setSurahNumber(data[0].number);
        }
      })
      .catch((e) => setError(resolveApiError(e, t, 'hifz.errorDefault').message))
      .finally(() => setLoading(false));
  }, [riwaya, t]);

  useEffect(() => {
    if (!surahNumber) return;
    getQuranVerses(surahNumber, riwaya)
      .then((data) => {
        setVerses(data);
        if (data.length > 0) {
          setFromAyah(data[0].ayahNumber);
          setToAyah(data[0].ayahNumber);
        }
      })
      .catch((e) => setError(resolveApiError(e, t, 'hifz.errorDefault').message));
  }, [surahNumber, riwaya, t]);

  function resetSession() {
    setSessionId(null);
    setResult(null);
  }

  function handleRiwayaChange(value) {
    setRiwaya(value);
    resetSession();
    try {
      localStorage.setItem(QURAN_RIWAYA_KEY, value);
    } catch {
      // ignore
    }
  }

  function handleFromAyahChange(value) {
    const n = Number(value);
    setFromAyah(n);
    if (n > toAyah) setToAyah(n);
    resetSession();
  }

  function handleToAyahChange(value) {
    const n = Number(value);
    setToAyah(n);
    if (n < fromAyah) setFromAyah(n);
    resetSession();
  }

  const beginSession = useCallback(async () => {
    setError('');
    const started = await startQuranSession({
      surahNumber,
      fromAyah,
      toAyah,
      removeHarakat: true,
      riwaya,
    });
    setSessionId(started.sessionId);
    return started.sessionId;
  }, [surahNumber, fromAyah, toAyah, riwaya]);

  async function ensureSession() {
    if (sessionId) return sessionId;
    return beginSession();
  }

  function handleShowWhisperChange(checked) {
    setShowWhisperText(checked);
    try {
      localStorage.setItem(SHOW_WHISPER_KEY, String(checked));
    } catch {
      // ignore
    }
  }

  async function handleAnalyze(blob, durationSeconds) {
    const sid = await ensureSession();
    setUploadPhase('uploading');
    setError('');
    try {
      setUploadPhase('analyzing');
      const analysis = await analyzeQuranSession(sid, blob, durationSeconds);
      setResult(analysis);
      setUploadPhase('');
    } catch (e) {
      setUploadPhase('');
      setError(resolveApiError(e, t, 'hifz.errorDefault').message);
      throw e;
    }
  }

  function handleRetry() {
    setResult(null);
    setSessionId(null);
    setUploadPhase('');
    setError('');
  }

  if (loading) {
    return (
      <ThemeProvider theme={yomnaTheme}>
        <CssBaseline enableColorScheme />
        <Box className="yomna-luxury-page" data-testid="yomna-page">
          <Container maxWidth="md" className="yomna-luxury-container" sx={{ py: 8, textAlign: 'center' }}>
            <CircularProgress color="primary" />
            <Typography sx={{ mt: 2 }}>{t('common.loading')}…</Typography>
          </Container>
        </Box>
      </ThemeProvider>
    );
  }

  return (
    <ThemeProvider theme={yomnaTheme}>
      <CssBaseline enableColorScheme />
      <Box className="yomna-luxury-page" data-testid="yomna-page">
        <Container
          maxWidth="md"
          className="yomna-luxury-container"
          sx={{ px: { xs: 1.5, sm: 2.5, md: 3 }, py: { xs: 1.5, sm: 2 } }}
        >
          <YomnaHeroCard />

          <Paper className="yomna-main-panel" elevation={0}>
            <Box className="yomna-main-panel__body" sx={{ p: { xs: 2, sm: 2.5, md: 3.5 } }}>
              <Grid container spacing={2.5} className="yomna-form-grid">
                <Grid item xs={12} sm={4}>
                  <FormControl fullWidth size="medium">
                        <InputLabel id="hifz-riwaya-label">{t('hifz.riwaya')}</InputLabel>
                        <Select
                          labelId="hifz-riwaya-label"
                          id="hifz-riwaya"
                          value={riwaya}
                          label={t('hifz.riwaya')}
                          onChange={(e) => handleRiwayaChange(e.target.value)}
                          inputProps={{ 'data-testid': 'hifz-riwaya-select' }}
                        >
                          {RIWAYA_OPTIONS.filter((o) => availableRiwayas.includes(o.value)).map((o) => (
                            <MenuItem key={o.value} value={o.value}>
                              {t(o.labelKey)}
                            </MenuItem>
                          ))}
                        </Select>
                      </FormControl>
                    </Grid>
                <Grid item xs={12} sm={8}>
                  <FormControl fullWidth size="medium">
                        <InputLabel id="hifz-surah-label">{t('hifz.surah')}</InputLabel>
                        <Select
                          labelId="hifz-surah-label"
                          id="hifz-surah"
                          value={surahNumber}
                          label={t('hifz.surah')}
                          onChange={(e) => {
                            setSurahNumber(Number(e.target.value));
                            resetSession();
                          }}
                          inputProps={{ 'data-testid': 'hifz-surah-select' }}
                        >
                          {surahs.map((s) => (
                            <MenuItem key={s.number} value={s.number}>
                              {s.number}. {s.nameAr} — {s.nameFr || s.nameEn}
                            </MenuItem>
                          ))}
                        </Select>
                      </FormControl>
                    </Grid>
                <Grid item xs={12} sm={6}>
                  <FormControl fullWidth size="medium">
                        <InputLabel id="hifz-from-label">{t('hifz.fromAyah')}</InputLabel>
                        <Select
                          labelId="hifz-from-label"
                          id="hifz-from"
                          value={fromAyah}
                          label={t('hifz.fromAyah')}
                          onChange={(e) => handleFromAyahChange(e.target.value)}
                          inputProps={{ 'data-testid': 'hifz-from-ayah' }}
                          sx={{ '& .MuiSelect-select': { fontFamily: '"Amiri", serif', textAlign: 'right' } }}
                        >
                          {verses.map((v) => (
                            <MenuItem key={v.ayahNumber} value={v.ayahNumber} dir="rtl">
                              {verseSelectLabel(v.ayahNumber, v.textUthmani)}
                            </MenuItem>
                          ))}
                        </Select>
                      </FormControl>
                    </Grid>
                <Grid item xs={12} sm={6}>
                  <FormControl fullWidth size="medium">
                        <InputLabel id="hifz-to-label">{t('hifz.toAyah')}</InputLabel>
                        <Select
                          labelId="hifz-to-label"
                          id="hifz-to"
                          value={toAyah}
                          label={t('hifz.toAyah')}
                          onChange={(e) => handleToAyahChange(e.target.value)}
                          inputProps={{ 'data-testid': 'hifz-to-ayah' }}
                          sx={{ '& .MuiSelect-select': { fontFamily: '"Amiri", serif', textAlign: 'right' } }}
                        >
                          {verses.map((v) => (
                            <MenuItem key={v.ayahNumber} value={v.ayahNumber} disabled={v.ayahNumber < fromAyah} dir="rtl">
                              {verseSelectLabel(v.ayahNumber, v.textUthmani)}
                            </MenuItem>
                          ))}
                        </Select>
                      </FormControl>
                    </Grid>
              </Grid>

              <YomnaVerseDisplay
                verses={visibleVerses}
                hiddenCount={hiddenVerseCount}
                expanded={versesExpanded}
                onToggle={() => setVersesExpanded((v) => !v)}
              />

              <Box className="yomna-whisper-option" data-testid="hifz-show-whisper-option">
                <FormControlLabel
                  sx={{ m: 0, width: { xs: '100%', sm: 'auto' }, justifyContent: { xs: 'center', sm: 'flex-start' } }}
                  control={(
                    <Checkbox
                      id="hifz-show-whisper"
                      checked={showWhisperText}
                      onChange={(e) => handleShowWhisperChange(e.target.checked)}
                    />
                  )}
                  label={(
                    <Typography variant="body2" color="text.secondary">
                      {t('hifz.showWhisperText')}
                    </Typography>
                  )}
                />
              </Box>

              <AudioRecorder
                onSubmit={handleAnalyze}
                uploadProgress={uploadPhase}
                maxRecordingSeconds={maxRecordingSeconds}
                verseText={verseTextForListen}
              />

              {error && (
                <Alert severity="error" sx={{ mx: { xs: 0, md: 1 }, mt: 2, borderRadius: 3 }}>
                  {error}
                </Alert>
              )}

              <Box sx={{ px: { xs: 0, md: 1 } }}>
                <ReadingResultPanel
                  result={result}
                  onRetry={handleRetry}
                  showWhisperText={showWhisperText}
                />
              </Box>
            </Box>
          </Paper>
        </Container>
      </Box>
    </ThemeProvider>
  );
}
