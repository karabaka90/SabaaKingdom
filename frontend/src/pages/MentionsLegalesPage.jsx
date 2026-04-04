import { Link } from 'react-router-dom';

export default function MentionsLegalesPage() {
  return (
    <div className="container py-3 py-md-4" data-testid="mentions-legales-page">
      <div className="quiz-card p-4">
        <h2 className="h4 mb-3">Mentions légales</h2>
        <p className="text-secondary mb-0">
          Cette page est à compléter avec les informations légales obligatoires (éditeur du site,
          hébergeur, contact, etc.) conformément à la réglementation applicable.
        </p>
        <p className="mt-3 mb-0">
          <Link to="/">← Retour à l’accueil</Link>
        </p>
      </div>
    </div>
  );
}
