// BASE_URL : compatible avec un déploiement sous sous-chemin (démo GitHub Pages) ; import.meta.env absent sous Node.
export const TASSBI7_LOGO_SRC = `${import.meta.env?.BASE_URL ?? '/'}images/tassbi7-logo.svg`;

export default function Tassbi7Logo({ size = 64, className = '' }) {
  return (
    <img
      src={TASSBI7_LOGO_SRC}
      width={size}
      height={size}
      alt="TASSBI7"
      className={`tx7-logo ${className}`.trim()}
      decoding="async"
    />
  );
}
