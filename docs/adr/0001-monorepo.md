# ADR 0001 : un seul dépôt pour tout le projet

- Date : 2026-12-07
- Statut : accepté

## Contexte

Deux personnes, plusieurs composants (API, worker, front, intégrations, infra) qui évoluent ensemble.

## Décision

Un seul dépôt GitHub (monorepo), un dossier par composant, une seule CI qui ne lance que les jobs des composants présents.

## Conséquences

- Une pull request peut changer l'API et son déploiement en même temps.
- Un recruteur voit tout le projet au même endroit.
- Il faudra filtrer les jobs de CI par dossier quand le projet grandira.
