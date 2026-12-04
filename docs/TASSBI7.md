# TASSBI7 — تسبيح

Module gratuit d'adhkar et de tasbih intégré à Sabaa Kingdom : compteur individuel, reconnaissance vocale arabe
gratuite (dans le navigateur), adhkar du matin et du soir, et groupes privés d'amis (total collectif du jour).

Aucun compte n'est requis. Aucun service payant, aucune IA : le comptage vocal est un moteur local déterministe.

## Routes

| Route | Contenu |
|---|---|
| `/tassbi7` | Onglet **Tasbih** : compteur, sélecteur de dhikr, micro, annulation, partage |
| `/tassbi7/adhkar` (`?c=morning\|evening\|…`) | Catégories d'adhkar et lecteur |
| `/tassbi7/friends` | Groupes privés |
| `/tassbi7/g/:inviteToken` | Rejoindre un groupe par lien d'invitation |

Accès : carte sur la page d'accueil, entrée « TASSBI7 — تسبيح » dans le menu.

## Architecture

**Frontend** (`frontend/src/features/tassbi7/`, chargé en `React.lazy` : ~68 kB / 21 kB gzip, hors bundle principal)

- `services/DhikrRecognitionEngine.js` : moteur pur (horloge injectable). Normalisation arabe, plus long motif d'abord,
  mémoire tampon pour les phrases coupées, anti-double-comptage, modes **ciblé** (ne compte que le dhikr choisi) et
  **intelligent** (reconnaît tout le catalogue).
- `services/SpeechRecognitionProvider.js` : interface de fournisseur + implémentation Web Speech API (`ar-SA`).
  Un autre fournisseur (local, serveur…) pourra être branché sans toucher au moteur.
- `services/DailyCounterService.js` : compteurs du jour en `localStorage`, remise à zéro à minuit (heure locale), annulation.
- `services/GroupSyncService.js` : synchronisation groupée (4 s de debounce, 10 s max), idempotente, hors-ligne tolérée.
- `services/GroupRealtime.js` : signal temps réel STOMP, chargé seulement sur l'onglet Amis (aucun polling).
- `data/dhikrCatalog.js` (11 dhikrs) et `data/adhkarCollection.js` (8 catégories) : catalogues **statiques**.

**Backend** (`com.sabaa.quiz.tassbi7`, tout sous `/api/tassbi7/**`)

- Chaîne Spring Security **dédiée** (`@Order(-1)`, `securityMatcher("/api/tassbi7/**")`) : la chaîne existante est inchangée.
- `POST /session`, `POST /groups`, `POST /groups/join`, `GET /groups/{id}/members`, `GET /groups/{id}/counts`,
  `PUT|DELETE /groups/{id}/membership`, `POST /counts/sync`, `DELETE /me/counts`, WebSocket `/api/tassbi7/ws`.
- Tables : `tassbi7_group`, `tassbi7_group_member`, `tassbi7_daily_count` (script : `db/tassbi7-schema.sql`).

## Sécurité

- **Session anonyme** : cookie `tassbi7_sid` = `v1.<id>.<expiration>.<HMAC-SHA256>`, `HttpOnly`, `Secure`, `Path=/api/tassbi7`,
  `SameSite` configurable, 90 jours glissants. Sans état serveur ; clé dérivée avec un libellé dédié.
- Le client n'envoie **jamais** de `memberId`/`sessionId` : tout est déduit du cookie signé. Un identifiant
  falsifié ou injecté dans un corps de requête est ignoré (testé).
- **CSRF** : en-tête obligatoire `X-Tassbi7-Client: web` + contrôle `Origin`/`Referer` (liste blanche) sur les méthodes
  d'écriture. Le CSRF « classique » par jeton n'est pas utilisable ici (front et API sur deux domaines).
- **Autorisation** : `permitAll` uniquement pour `OPTIONS` et `POST /api/tassbi7/session` ; tout le reste exige une
  session valide. Non-membre ⇒ `404` neutre (pas de fuite d'existence). WebSocket : handshake avec session + origine
  autorisée, abonnement limité aux groupes dont on est membre, envoi client vers les topics refusé.
- **Jeton d'invitation** : 32 octets aléatoires (base64url), stocké uniquement haché (SHA-256), jamais journalisé.
- **Limites** : rate limiting en mémoire par IP et par session, corps ≤ 8 Ko, pseudonymes assainis (NFKC + liste
  blanche), identifiants de dhikr en liste blanche, compteurs bornés.
- **En-têtes** (chaîne TASSBI7) : CSP `default-src 'none'`, HSTS, `Referrer-Policy: no-referrer`, `X-Frame-Options: DENY`,
  `Permissions-Policy`. Front (nginx, `/tassbi7`) : CSP, `Referrer-Policy: no-referrer`, `Permissions-Policy: microphone=(self)`.
- Aucun log d'adhkar, de transcription ou de jeton d'invitation.

## Données et vie privée

- **Aucun audio, aucune transcription** n'est envoyé au backend ni stocké. Le navigateur peut toutefois envoyer l'audio
  à son propre service de reconnaissance (ex. Google pour Chrome) : l'utilisateur en est informé avant la première
  activation du micro (avis obligatoire, consentement mémorisé localement).
- **Compteurs journaliers uniquement**, pas d'historique : les compteurs d'un jour révolu sont supprimés (planificateur horaire).
- Le partage est **optionnel, explicite (désactivé par défaut) et révocable** ; le masquer supprime les compteurs partagés.
  « Supprimer mes compteurs partagés » et « Quitter le groupe » effacent côté serveur.
- Groupes et liens d'invitation persistent ; un groupe **inactif depuis 30 jours** est supprimé (membres et compteurs inclus).
- Jour collectif : fuseau du groupe (`Europe/Paris` par défaut). Compteur individuel : fuseau local de l'appareil.
- Aucun suivi publicitaire, aucune statistique marketing, aucun entraînement d'IA. Aucun classement.
- La suppression est strictement limitée aux tables `tassbi7_*` (jamais de `TRUNCATE`).

## Configuration

| Variable | Défaut | Rôle |
|---|---|---|
| `TASSBI7_SESSION_SECRET` | dérivé de la clé JWT | **À définir en production** (Render : `generateValue`) |
| `TASSBI7_COOKIE_SECURE` | `true` | Cookie `Secure` |
| `TASSBI7_COOKIE_SAMESITE` | `Lax` | **`None` si front et API sont sur deux domaines** |
| `TASSBI7_ALLOWED_ORIGINS` | localhost, sabaakingdom.com, onrender | CORS, WebSocket, contrôle d'origine |
| `TASSBI7_TRUST_FORWARDED_FOR` | `false` | `true` derrière le proxy Render (IP réelle pour le rate limiting) |
| `TASSBI7_DEFAULT_TIMEZONE` | `Europe/Paris` | Fuseau par défaut des groupes |
| `TASSBI7_GROUP_INACTIVITY_DAYS` | `30` | Expiration des groupes inactifs |
| `TASSBI7_CLEANUP_CRON` | `0 5 * * * *` | Nettoyage (UTC) |
| `VITE_PUBLIC_BASE_URL` (front, build) | origine courante | Base des liens d'invitation (`https://sabaakingdom.com`) |
| `VITE_WS_BASE_URL` (front, build) | origine courante | Origine du WebSocket (existant) |

## Lancer en local

```powershell
# Backend (H2 en local, port 8080)
cd backend
mvn spring-boot:run "-Dspring-boot.run.profiles=local"

# Frontend (port 5173, proxy /api et /api/tassbi7/ws vers 8080)
cd frontend
npm ci
npm run dev
```

Puis ouvrir <http://localhost:5173/tassbi7>. En local le cookie `Secure` fonctionne sur `localhost`.
Le comptage manuel fonctionne **sans backend** ; seul l'onglet Amis en a besoin.

## Tests

```powershell
cd frontend
npm run test:tassbi7                                   # 54 tests unitaires (node --test, aucune dépendance ajoutée)
npm run build
$env:E2E_WITH_API='1'; npx playwright test e2e/tassbi7.spec.js   # 8 parcours navigateur (backend lancé)

cd ../backend
mvn -o test "-Dtest=*IT"                               # Tassbi7ApiIT (20), Tassbi7WebSocketIT (2), DashboardSecurityIT (3)
```

Les tests `*IT` ne sont pas exécutés par `mvn test` par défaut (convention de nommage Surefire) : utiliser `-Dtest=*IT`.

## Validation religieuse des adhkar (obligatoire avant publication)

Le catalogue ne donne un nombre de répétitions que lorsqu'il est établi ; les références sont citées de bonne foi mais
**n'ont pas été vérifiées par un relecteur qualifié**. Lorsque le nombre n'est pas établi, il est `null` et l'interface écrit « Nombre non précisé ». Tout le contenu est marqué
`reviewed: false` dans `data/adhkarCollection.js`, ce qui affiche un bandeau « en cours de relecture » dans l'application.

Procédure : un relecteur qualifié vérifie le texte arabe, la référence et le nombre de répétitions de chaque entrée, corrige le
fichier, puis passe `reviewed` à `true` entrée par entrée. Le bandeau disparaît quand **toutes** les entrées sont validées
(test `catalog.test.js`). Les traductions françaises/anglaises doivent être relues de la même façon.

## Limites connues

- **Reconnaissance vocale** : elle dépend du navigateur (Chrome / Edge / Safari récents) et d'une connexion Internet
  probable. Firefox ne la propose pas : le comptage manuel reste disponible. Les tests automatisés du moteur utilisent du
  **texte simulé** et un faux fournisseur ; la reconnaissance vocale réelle n'a pas été validée en conditions réelles (micro,
  accents, bruit). Un test manuel sur appareils réels est nécessaire avant de communiquer sur la fonctionnalité.
- Le moteur retient environ 1,5 s une fin de phrase ambiguë (début d'un dhikr plus long) avant de la compter.
- Chrome Android renvoie des résultats finaux cumulatifs : le moteur applique une heuristique dédiée.
- **Limiteur de débit en mémoire** : correct pour une instance unique (Render gratuit) ; avec plusieurs instances, les
  compteurs de limite sont par instance.
- **Cookies tiers** : si le front et l'API restent sur deux domaines (`*.onrender.com`), certains navigateurs bloquent les
  cookies tiers (Safari, Firefox en mode strict) et les groupes ne fonctionneront pas pour eux. Solution recommandée :
  servir l'API sous le même site que le front (ex. `api.sabaakingdom.com` avec `SameSite=Lax`) ou via un proxy du même domaine.
- Membres dans des fuseaux différents : les compteurs sont rangés sous le « jour » du groupe ; un membre dont le jour local
  diffère peut voir ses compteurs rattachés au jour courant du groupe.
- Le lien Messenger ne fonctionne que sur mobile.
- Pas d'outil de migration dans le projet : les tables sont créées par Hibernate ; `db/tassbi7-schema.sql` est le
  script équivalent (non exécuté sur PostgreSQL dans cet environnement : à tester sur une base de recette).
- Un effacement des données du navigateur supprime le compteur local et la liste locale des groupes ; l'appartenance côté
  serveur est liée au cookie de session anonyme (perdu = groupes inaccessibles depuis cet appareil, jusqu'à ré-adhésion par le lien).

## Hadiths et mérites des adhkar

Sous le compteur, la carte « Le mérite de ce dhikr » (`DhikrVirtueCard`) affiche un hadith authentique : texte arabe
(extrait signalé comme tel), traduction du sens selon la langue, rapporteur, recueil et numéro, degré (`حديث صحيح`) et lien
de consultation (`sunnah.com`, ouvert uniquement au clic). Tout est **statique et embarqué** (`data/hadithCatalog.js`,
associations par `hadithIds` dans `dhikrCatalog.js`) : aucune table, aucun endpoint, aucun appel réseau, fonctionne hors ligne.

- Les identifiants des dhikrs et le moteur vocal ne sont pas modifiés.
- Un repère chiffré (`recommendedDailyCount`) n'existe que si la source cite un nombre (hadiths Muslim 2702a et Bukhari 6405 : 100).
  Il s'affiche **séparément** de l'objectif personnel, ne bloque jamais le compteur et n'est jamais converti en récompense.
  Bukhari 6307 (« plus de soixante-dix fois ») n'est volontairement pas un objectif de 70.
- Une entrée sans `sourceChecked` n'est jamais affichée. `humanReviewed` doit passer à `true` après relecture qualifiée ;
  tant que ce n'est pas fait, la carte indique « Relecture religieuse en cours ».
- Adhkar par catégories : chaque élément est typé `quran` (sourate + versets) ou `hadith`, et signalé « Source non validée »
  tant que `reviewed` vaut `false`. Aucun mérite n'est affiché pour ces éléments.