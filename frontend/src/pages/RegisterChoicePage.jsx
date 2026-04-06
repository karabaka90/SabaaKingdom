import { Link } from 'react-router-dom';

export default function RegisterChoicePage() {
  return (
    <div className="container py-5" style={{ maxWidth: 560 }} data-testid="register-choice-page">
      <h1 className="h4 mb-2">Inscription</h1>
      <p className="small text-muted mb-4">Choisissez le type de compte. Un code de validation vous sera envoyé par e-mail.</p>
      <div className="row g-3">
        <div className="col-12 col-md-6">
          <Link
            to="/inscription/particulier"
            className="text-decoration-none d-block h-100"
            data-testid="register-choice-simple"
          >
            <div className="card h-100 p-4 shadow-sm auth-choice-card">
              <h2 className="h6 mb-2">Utilisateur</h2>
              <p className="small text-muted mb-0">Inscription rapide : quelques champs seulement.</p>
            </div>
          </Link>
        </div>
        <div className="col-12 col-md-6">
          <Link
            to="/inscription/ecole"
            className="text-decoration-none d-block h-100"
            data-testid="register-choice-school"
          >
            <div className="card h-100 p-4 shadow-sm auth-choice-card">
              <h2 className="h6 mb-2">École</h2>
              <p className="small text-muted mb-0">Compte pour un établissement (nom de l’école demandé).</p>
            </div>
          </Link>
        </div>
      </div>
      <p className="small mt-4 mb-0">
        <Link to="/connexion">Déjà un compte ?</Link>
        {' · '}
        <Link to="/">Accueil</Link>
      </p>
    </div>
  );
}
