import Box from '@mui/material/Box';
import Typography from '@mui/material/Typography';
import { useUiLanguage } from '../../i18n/index.js';

export default function YomnaVerseDisplay({ verses, hiddenCount, expanded, onToggle }) {
  const { t } = useUiLanguage();

  return (
    <Box sx={{ mt: 3, textAlign: 'center' }}>
      <Typography variant="subtitle2" color="text.secondary" gutterBottom>
        {t('hifz.ayah')}
      </Typography>

      <Box className="yomna-verse-card" data-testid="hifz-verse-text" dir="rtl" lang="ar">
        {verses.map((v, idx) => (
          <Typography
            key={v.ayahNumber}
            component="p"
            className={`yomna-verse-card__text${idx < verses.length - 1 ? ' quran-verse-text--spaced' : ''}`}
            sx={{ mb: idx < verses.length - 1 ? 2 : 0, textAlign: 'center' }}
          >
            <Box
              component="span"
              sx={{
                fontFamily: 'Inter, sans-serif',
                fontSize: '0.75em',
                fontWeight: 600,
                color: 'secondary.main',
                me: 1,
              }}
              aria-label={t('hifz.ayahN', { n: v.ayahNumber })}
            >
              {v.ayahNumber}
            </Box>
            {v.textUthmani}
          </Typography>
        ))}
        {hiddenCount > 0 && !expanded && (
          <Box className="quran-verse-fade" aria-hidden="true" sx={{ position: 'absolute', left: 0, right: 0, bottom: 0, height: '4rem' }} />
        )}
      </Box>

      {hiddenCount > 0 && (
        <Box sx={{ textAlign: 'center', mt: 2 }}>
          <Typography
            component="button"
            type="button"
            variant="body2"
            onClick={onToggle}
            data-testid="hifz-toggle-verses"
            sx={{
              border: '1px solid',
              borderColor: 'secondary.main',
              borderRadius: '999px',
              px: 2,
              py: 0.75,
              bgcolor: 'transparent',
              color: 'primary.main',
              cursor: 'pointer',
              '&:hover': { bgcolor: 'rgba(200,155,60,0.08)' },
            }}
          >
            {expanded
              ? t('hifz.showLessVerses')
              : t('hifz.showMoreVerses', { count: hiddenCount })}
          </Typography>
        </Box>
      )}
    </Box>
  );
}
