# frontend — site web Next.js

Responsable : Harold. Page « Ce lien est-il une arnaque ? » : on colle un lien, l'API rend un verdict expliqué.

## Lancer en local

L'API doit tourner sur le port 8080 (`cd backend && ./mvnw spring-boot:run`), puis :

```bash
cd frontend
npm install
npm run dev        # http://localhost:3000
```

Le site transmet les appels `/api/*` à l'API (réécriture dans `next.config.ts`) : pas de CORS à ouvrir.
Pour une autre adresse d'API : `BACKEND_URL=https://api.exemple.fr npm run dev`.

## Structure

| Fichier | Rôle |
| --- | --- |
| `src/app/page.tsx` | La page (composant serveur) |
| `src/components/LinkChecker.tsx` | Le formulaire (composant client : état, clics) |
| `src/components/VerdictCard.tsx` | L'affichage du verdict, sur le modèle du panneau Gmail |
| `src/lib/analysis.ts` | Types de l'API et appel `POST /api/v1/analyses/url` |
