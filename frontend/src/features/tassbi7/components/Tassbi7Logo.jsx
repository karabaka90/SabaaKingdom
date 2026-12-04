export const TASSBI7_LOGO_SRC = '/images/tassbi7-logo.svg';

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
