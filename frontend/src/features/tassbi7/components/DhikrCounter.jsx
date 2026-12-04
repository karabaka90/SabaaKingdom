import { useState } from 'react';
import { useUiLanguage } from '../../../i18n/index.js';
import { dhikrTranslation } from '../data/dhikrCatalog.js';

const RADIUS = 118;
const CIRCUMFERENCE = 2 * Math.PI * RADIUS;

/**
 * Grand compteur circulaire, au centre de l'écran : chaque pression incrémente le dhikr sélectionné.
 * Anneau doré = progression vers l'objectif (ou tour de 100 en l'absence d'objectif).
 */
export default function DhikrCounter({ dhikr, count, goal, onPress, disabled = false }) {
  const { t, language } = useUiLanguage();
  const [pulse, setPulse] = useState(0);

  const progress = goal ? Math.min(count / goal, 1) : (count % 100) / 100;
  const reached = Boolean(goal) && count >= goal;

  function press() {
    if (disabled) return;
    setPulse((p) => p + 1);
    onPress();
  }

  return (
    <div className="tx7-counter-wrap">
      <button
        type="button"
        className={`tx7-counter${reached ? ' is-reached' : ''}`}
        onClick={press}
        aria-label={t('tassbi7.home.counterAria', { dhikr: dhikr.ar, count })}
        data-testid="tassbi7-counter"
      >
        <svg className="tx7-counter__ring" viewBox="0 0 260 260" aria-hidden="true">
          <circle className="tx7-counter__track" cx="130" cy="130" r={RADIUS} />
          <circle
            className="tx7-counter__progress"
            cx="130"
            cy="130"
            r={RADIUS}
            strokeDasharray={CIRCUMFERENCE}
            strokeDashoffset={CIRCUMFERENCE * (1 - progress)}
            transform="rotate(-90 130 130)"
          />
        </svg>
        <span key={pulse} className={`tx7-counter__ripple${pulse ? ' is-active' : ''}`} aria-hidden="true" />
        <span className="tx7-counter__inner">
          <span className="tx7-counter__value" data-testid="tassbi7-counter-value">
            {count}
          </span>
          <span className="tx7-counter__dhikr" lang="ar" dir="rtl">
            {dhikr.ar}
          </span>
          <span className="tx7-counter__sub">{dhikrTranslation(dhikr, language)}</span>
        </span>
      </button>
      <p className="tx7-counter__hint" aria-live="polite">
        {reached
          ? t('tassbi7.home.goalReached')
          : goal
            ? t('tassbi7.home.goal', { goal })
            : t('tassbi7.home.tapHint')}
      </p>
    </div>
  );
}
