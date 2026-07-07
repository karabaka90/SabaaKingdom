import { Link } from 'react-router-dom';
import { ThemeProvider } from '@mui/material/styles';
import CssBaseline from '@mui/material/CssBaseline';
import Box from '@mui/material/Box';
import Container from '@mui/material/Container';
import Paper from '@mui/material/Paper';
import Typography from '@mui/material/Typography';
import Button from '@mui/material/Button';
import { useUiLanguage } from '../i18n/index.js';
import YomnaHeroCard from '../components/yomna/YomnaHeroCard.jsx';
import yomnaTheme from '../theme/yomnaTheme.js';
import '../styles/yomna-luxury.css';

export default function HifzReglesPage() {
  const { t } = useUiLanguage();

  const steps = [
    { title: t('hifzRegles.step1Title'), body: t('hifzRegles.step1Body') },
    { title: t('hifzRegles.step2Title'), body: t('hifzRegles.step2Body') },
    { title: t('hifzRegles.step3Title'), body: t('hifzRegles.step3Body') },
    { title: t('hifzRegles.step4Title'), body: t('hifzRegles.step4Body') },
  ];

  const colors = [
    { className: 'quran-word--correct', label: t('hifzRegles.colorCorrect'), desc: t('hifzRegles.colorCorrectDesc') },
    { className: 'quran-word--minor', label: t('hifzRegles.colorMinor'), desc: t('hifzRegles.colorMinorDesc') },
    { className: 'quran-word--incorrect', label: t('hifzRegles.colorIncorrect'), desc: t('hifzRegles.colorIncorrectDesc') },
    { className: 'quran-word--missing', label: t('hifzRegles.colorMissing'), desc: t('hifzRegles.colorMissingDesc') },
  ];

  return (
    <ThemeProvider theme={yomnaTheme}>
      <CssBaseline enableColorScheme />
      <Box className="yomna-luxury-page" data-testid="yomna-regles-page">
        <Container
          maxWidth="md"
          className="yomna-luxury-container"
          sx={{ px: { xs: 1.5, sm: 2.5, md: 3 }, py: { xs: 1.5, sm: 2 } }}
        >
          <YomnaHeroCard />

          <Paper className="yomna-main-panel" elevation={0}>
            <Box className="yomna-main-panel__body" sx={{ p: { xs: 2, sm: 2.5, md: 4 } }}>
            <Typography variant="h5" component="h1" color="primary.main" gutterBottom>
              {t('hifzRegles.title')}
            </Typography>
            <Typography variant="body1" color="text.secondary" sx={{ mb: 4 }}>
              {t('hifzRegles.intro')}
            </Typography>

            <Box component="section" sx={{ mb: 4 }}>
              <Typography variant="h6" gutterBottom>{t('hifzRegles.referenceTitle')}</Typography>
              <Typography>{t('hifzRegles.referenceBody')}</Typography>
            </Box>

            <Box component="section" sx={{ mb: 4 }}>
              <Typography variant="h6" gutterBottom>{t('hifzRegles.pipelineTitle')}</Typography>
              <Box component="ol" sx={{ pl: 3, m: 0 }}>
                {steps.map((s) => (
                  <Box component="li" key={s.title} sx={{ mb: 2 }}>
                    <Typography component="strong">{s.title}</Typography>
                    <Typography color="text.secondary" sx={{ mt: 0.5 }}>{s.body}</Typography>
                  </Box>
                ))}
              </Box>
            </Box>

            <Box component="section" sx={{ mb: 4 }}>
              <Typography variant="h6" gutterBottom>{t('hifzRegles.normalizeTitle')}</Typography>
              <Box component="ul" sx={{ pl: 3, m: 0 }}>
                <li>{t('hifzRegles.normHarakat')}</li>
                <li>{t('hifzRegles.normAlef')}</li>
                <li>{t('hifzRegles.normUnicode')}</li>
                <li>{t('hifzRegles.normPunct')}</li>
              </Box>
            </Box>

            <Box component="section" sx={{ mb: 4 }}>
              <Typography variant="h6" gutterBottom>{t('hifzRegles.colorsTitle')}</Typography>
              <Box sx={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
                {colors.map((c) => (
                  <Box key={c.label} sx={{ display: 'flex', flexWrap: 'wrap', alignItems: 'flex-start', gap: 1.5 }}>
                    <span className={`quran-word ${c.className}`} dir="rtl" style={{ padding: '4px 8px' }}>
                      {t('hifzRegles.sampleWord')}
                    </span>
                    <Box>
                      <Typography component="strong">{c.label}</Typography>
                      <Typography variant="body2" color="text.secondary">{c.desc}</Typography>
                    </Box>
                  </Box>
                ))}
              </Box>
            </Box>

            <Box component="section" sx={{ mb: 4 }}>
              <Typography variant="h6" gutterBottom>{t('hifzRegles.scoreTitle')}</Typography>
              <Typography sx={{ mb: 1 }}>{t('hifzRegles.scoreBody')}</Typography>
              <Box component="ul" sx={{ pl: 3, m: 0 }}>
                <li>{t('hifzRegles.scoreChar')}</li>
                <li>{t('hifzRegles.scoreWord')}</li>
                <li>{t('hifzRegles.scoreFinal')}</li>
              </Box>
            </Box>

            <Box component="section" sx={{ mb: 4 }}>
              <Typography variant="h6" gutterBottom>{t('hifzRegles.limitsTitle')}</Typography>
              <Typography color="text.secondary">{t('hifzRegles.limitsBody')}</Typography>
            </Box>

            <Button
              component={Link}
              to="/yomna"
              variant="outlined"
              color="primary"
              data-testid="yomna-regles-back"
              sx={{ borderRadius: 3, display: { xs: 'block', sm: 'inline-flex' }, mx: { xs: 'auto', sm: 0 }, width: { xs: 'fit-content', sm: 'auto' } }}
            >
              ← {t('hifzRegles.backToHifz')}
            </Button>
            </Box>
          </Paper>
        </Container>
      </Box>
    </ThemeProvider>
  );
}
