import { Link } from 'react-router-dom';

export default function PolitiqueConfidentialitePage() {
  return (
    <div className="container py-3 py-md-4" data-testid="politique-confidentialite-page">
      <div className="quiz-card p-4">
        <h2 className="h4 mb-3">Politique de confidentialité</h2>
        <p className="text-secondary mb-0">
          Cette page est à compléter avec la description du traitement des données personnelles,
          les finalités, la durée de conservation, les droits des personnes concernées et les
          coordonnées du responsable de traitement.
        </p>
        <p className="mt-3 mb-0">
          <Link to="/">← Retour à l’accueil</Link>
        </p>
      </div>
    </div>
  );
}
