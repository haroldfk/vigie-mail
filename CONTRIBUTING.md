# Contribuer à Vigie

## Après le clone : activer les hooks Git

```bash
sh scripts/install-hooks.sh        # Linux, macOS, Git Bash
```

```powershell
.\scripts\install-hooks.ps1        # Windows PowerShell
```

À faire une seule fois par clone. Ensuite, Git refuse tout commit dont le message ne suit pas la convention ci-dessous.

## Convention des messages de commit

```
type(scope): description
```

- **description** : en français, à l'infinitif ou au présent, sans majuscule ni point final, 72 caractères au plus pour toute la première ligne.
- Détails éventuels dans le corps du message, après une ligne vide.
- `!` après le scope pour un changement qui casse la compatibilité : `feat(backend)!: change le format des verdicts`.

| Type | Quand l'utiliser |
| --- | --- |
| `feat` | Nouvelle fonctionnalité |
| `fix` | Correction de bug |
| `docs` | Documentation seulement |
| `style` | Mise en forme, sans changement de comportement |
| `refactor` | Réécriture sans changement de comportement |
| `perf` | Performance |
| `test` | Ajout ou correction de tests |
| `build` | Build, dépendances (Maven, npm, Docker) |
| `ci` | GitHub Actions, Dependabot |
| `chore` | Maintenance diverse |
| `revert` | Annulation d'un commit |

| Scope | Partie du projet |
| --- | --- |
| `backend` | API Spring Boot |
| `worker` | Analyse asynchrone, bac à sable |
| `frontend` | Site Next.js |
| `gmail`, `outlook` | Intégrations |
| `infra` | Docker, Helm, Terraform, supervision |
| `ci` | Workflows GitHub Actions |
| `docs`, `readme` | Documentation |
| `samples` | Échantillons de test |
| `deps` | Mises à jour de dépendances |
| `security` | Sécurité |
| `repo` | Configuration du dépôt (hooks, modèles, licence) |

Exemples :

```
feat(backend): ajoute la vérification URLhaus
fix(infra): corrige le port de RabbitMQ en dev
ci(ci): met en cache les dépendances Maven
docs(readme): ajoute le GIF de démo
```

Un nouveau scope ? Ajoutez-le dans `scripts/check-commit-msg.sh` et dans ce tableau.

## Double vérification en CI

Le hook local peut être contourné (`git commit --no-verify`). Le workflow **Messages de commit** vérifie donc aussi chaque commit des pull requests et de `main`. Les commits de Dependabot suivent déjà le format `build(deps): ...`.

## Branches et pull requests

- Une branche par ticket : `feat/urlhaus`, `fix/port-rabbitmq`...
- Une pull request relue par l'autre membre et une CI verte avant chaque fusion dans `main`.
