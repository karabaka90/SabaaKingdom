const STATUS_CLASS = {
  CORRECT: 'quran-word--correct',
  MINOR: 'quran-word--minor',
  INCORRECT: 'quran-word--incorrect',
  MISSING: 'quran-word--missing',
  EXTRA: 'quran-word--extra',
};

export default function VerseHighlighter({ referenceText, highlights }) {
  if (!highlights?.length) {
    return (
      <p className="quran-verse-text" dir="rtl" lang="ar" data-testid="quran-verse-plain">
        {referenceText}
      </p>
    );
  }

  const refHighlights = highlights.filter((h) => h.status !== 'EXTRA');

  return (
    <p className="quran-verse-text" dir="rtl" lang="ar" data-testid="quran-verse-highlighted">
      {refHighlights.map((h, idx) => (
        <span
          key={`${h.word}-${idx}`}
          className={`quran-word ${STATUS_CLASS[h.status] || ''}`}
          title={h.status}
        >
          {h.word}{' '}
        </span>
      ))}
    </p>
  );
}
