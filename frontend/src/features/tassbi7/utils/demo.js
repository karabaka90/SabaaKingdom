/**
 * Démo statique (GitHub Pages) : aucun backend. Les fonctions locales (compteur, voix, adhkar, hadiths) marchent ;
 * les groupes d'amis, qui nécessitent l'API, sont masqués. Activée uniquement par VITE_STATIC_DEMO=1 au build.
 */
export const IS_STATIC_DEMO = import.meta.env?.VITE_STATIC_DEMO === '1';
