# Contribuer à Vigie

## Après le clone : activer les hooks Git

```bash
sh scripts/install-hooks.sh        # Linux, macOS, Git Bash
```

```powershell
.\scripts\install-hooks.ps1        # Windows PowerShell
```

À faire une seule fois par clone. Ensuite, Git refuse tout commit dont le message ne suit pas la convention ci-dessous, et ajoute la clé Jira de la branche à chaque message.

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

## Branches, pull requests et Jira

Le suivi se fait dans Jira (projet **VIG**). L'app GitHub for Jira relie automatiquement à un ticket toute branche, tout commit et toute pull request qui contient sa clé, en majuscules (`VIG-12`).

- **Une branche par ticket**, nommée `type/CLÉ-description-courte` :
  `feat/VIG-12-imitation-marque`, `fix/VIG-31-port-rabbitmq`, `ci/VIG-24-deploiement-continu`.
  Le type est le même que dans les messages de commit.
- **Commits** : le hook `prepare-commit-msg` lit la clé dans le nom de la branche et ajoute la ligne `Refs: VIG-12` à la fin du message. Rien à taper ; si la clé est déjà dans le message, il ne l'ajoute pas.
- **Titre de la pull request** : le format des commits, clé entre crochets à la fin :
  `feat(backend): détecte l'imitation de marque [VIG-12]`.
- Une pull request relue par l'autre membre et une CI verte avant chaque fusion dans `main`.

Dans Jira, le ticket passe en **En cours** à la création de la branche et en **Terminé** à la fusion de la pull request (règles d'automatisation du projet).
