import { Link } from 'react-router-dom';
import Box from '@mui/material/Box';
import Paper from '@mui/material/Paper';
import Typography from '@mui/material/Typography';
import { useUiLanguage } from '../../i18n/index.js';
import YomnaQuoteDecor from './YomnaQuoteDecor.jsx';

const LOGO_SRC = '/images/yomnaLogo.png';

export default function YomnaHeroCard() {
  const { t } = useUiLanguage();

  return (
    <Paper className="yomna-hero-banner" elevation={0}>
      <Box className="yomna-hero-banner__inner">
        <Box className="yomna-hero-banner__logo-wrap">
          <img
            src={LOGO_SRC}
            alt={t('hifz.title')}
            className="yomna-hero-banner__logo"
            decoding="async"
            loading="eager"
          />
        </Box>

        <Box className="yomna-hero-banner__center">
          <Typography component="p" className="yomna-hero-banner__kicker">
            {t('hifz.brandLine').toUpperCase()}
          </Typography>
          <Typography component="h1" className="yomna-hero-banner__title">
            {t('hifz.title')}
          </Typography>
          <Typography component="p" className="yomna-hero-banner__lead">
            {t('yomnaLuxury.heroDescription')}
          </Typography>
          <Link to="/yomna/regles" className="yomna-hero-banner__rules-link" data-testid="yomna-regles-link">
            {t('hifzRegles.link')}
          </Link>
        </Box>

        <YomnaQuoteDecor variant="hero" />
      </Box>
    </Paper>
  );
}
