/**
 * Texte d’aide masqué derrière un « ? » : visible au survol ou au focus (clic / tabulation).
 */
export default function SessionPrefHint({ text }) {
  return (
    <span className="session-pref-hint ms-1">
      <button
        type="button"
        className="session-pref-hint__btn"
        aria-label="Indication"
      >
        ?
      </button>
      <span className="session-pref-hint__pop" role="tooltip">
        {text}
      </span>
    </span>
  );
}
