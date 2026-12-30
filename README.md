# Vigie

**Vigie dit en quelques secondes si un e-mail est une arnaque, directement dans Gmail et Outlook, et explique pourquoi.**

> Projet open source en binôme · décembre 2026 – mars 2027 · V1 publique visée le 29 mars 2027

🚧 En construction : voir le [tableau de projet](../../projects) et les [jalons](#jalons).

## Le problème

L'hameçonnage est la première menace pour les particuliers en France (Cybermalveillance.gouv.fr). Les filtres anti-spam laissent passer des e-mails bien imités, et les outils existants (VirusTotal, urlscan.io, PhishTool) sont faits pour des experts.

Ce qui manque : un verdict clair et expliqué, affiché là où l'on lit ses e-mails.

## Ce que fait Vigie

| Verdict | Signification |
| --- | --- |
| ✅ Fiable | Expéditeur authentifié, liens connus, rien d'anormal |
| ⚠️ Douteux | Signaux faibles : domaine récent, ton d'urgence, lien raccourci |
| ⛔ Dangereux | Usurpation, lien malveillant connu, page de connexion imitée |

![Maquette du panneau de verdict dans Gmail](docs/design/panneau-verdict.png)

*Maquette v0 du panneau ([source HTML](docs/design/panneau-verdict.html)).*

Analyses :

- **Expéditeur** : SPF, DKIM, DMARC ; nom affiché contre adresse réelle ; domaines qui imitent une marque (`paypa1.com`, lettres cyrilliques) ; âge du domaine (RDAP).
- **Liens** : réputation (URLhaus, Google Safe Browsing, PhishTank), redirections et liens raccourcis, ouverture dans un navigateur isolé.
- **Contenu** : formulations typiques d'arnaque (urgence, menace, gain).

## Architecture

```
Module Gmail ─┐
Complément    ├──► API Spring Boot ──► RabbitMQ ──► Workers ──► Bac à sable (Playwright isolé)
Outlook       │         │                              └──────► URLhaus, Safe Browsing, RDAP
Site web ─────┘         ▼
                 PostgreSQL + Redis

k3s sur un VPS européen · Docker · Helm · Terraform · GitHub Actions · Prometheus / Grafana
```

Détails : [docs/architecture.md](docs/architecture.md).

## Stack

| Couche | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 3, Spring Security, JUnit 5, Testcontainers |
| Front | Next.js (React, TypeScript) |
| Intégrations | Google Workspace Add-on (Apps Script), Office.js |
| Données | PostgreSQL, Redis, RabbitMQ |
| Infra | Docker, k3s, Helm, Terraform, GitHub Actions, Prometheus, Grafana |

## Structure du dépôt

| Dossier | Contenu |
| --- | --- |
| `backend/` | API Spring Boot : comptes, endpoints d'analyse, moteur de règles |
| `worker/` | Analyse asynchrone des liens, bac à sable |
| `frontend/` | Site web : page de test et résultats |
| `integrations/` | Module Gmail et complément Outlook |
| `infra/` | Docker, Helm, Terraform, supervision |
| `samples/` | E-mails et liens de test anonymisés |
| `docs/` | Architecture, contrat d'API, décisions techniques (ADR) |

## Démarrer en local

**Sous Windows, tout d'un coup** : double-cliquer sur `demarrer-vigie.cmd`. Le script trouve Java 21, demande les clés URLhaus et Safe Browsing la première fois (chiffrées par Windows, hors du dépôt), lance l'API et le site, puis ouvre le navigateur. Pour changer les clés : `.\demarrer-vigie.cmd -NouvellesCles`.

```bash
docker compose -f infra/docker/docker-compose.yml up -d   # PostgreSQL, Redis, RabbitMQ
```

## Contribuer

Après le clone, activez les hooks Git (`sh scripts/install-hooks.sh`, ou `.\scripts\install-hooks.ps1` sous Windows). Les messages de commit suivent la convention `type(scope): description` : voir [CONTRIBUTING.md](CONTRIBUTING.md).

## Jalons

| Date | Ce qu'on peut montrer |
| --- | --- |
| 4 janvier 2027 | Coller un lien, obtenir un verdict en ligne |
| 1er février 2027 | Importer un e-mail, obtenir un verdict expliqué |
| 1er mars 2027 | Panneau de verdict dans Gmail (mode test) |
| 29 mars 2027 | Lancement public de la V1 |

## Données personnelles

Vigie ne stocke jamais le contenu des e-mails : seulement les verdicts et les empreintes des liens, hébergés dans l'UE. Voir [PRIVACY.md](PRIVACY.md).

## Équipe

- **Harold Fokam** : développement et cybersécurité (API, moteur d'analyse, front, intégrations)
- **Bryan** : DevOps et infrastructure (k3s, CI/CD, bac à sable, supervision)

## Licence

[MIT](LICENSE)
