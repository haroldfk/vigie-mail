# Architecture

1. Un client (module Gmail, complément Outlook, site web) envoie un e-mail ou un lien à l'**API Spring Boot**.
2. L'API répond en moins de 2 secondes avec l'analyse des en-têtes et des domaines (SPF, DKIM, DMARC, âge du domaine, imitation de marque).
3. Les analyses plus longues (réputation des liens, redirections, bac à sable) partent dans **RabbitMQ**.
4. Les **workers** complètent le verdict et l'enregistrent dans **PostgreSQL** ; **Redis** garde en cache les domaines et liens déjà vus.
5. Le **bac à sable** ouvre les liens dans un conteneur Playwright jetable, sans accès au reste du réseau (NetworkPolicies k3s).

Tout tourne sur **k3s** dans un VPS européen, déployé par **Helm** et **GitHub Actions**, supervisé par **Prometheus** et **Grafana**.

## Données personnelles

Aucun contenu d'e-mail n'est stocké : seulement les verdicts et les empreintes des liens. Voir [PRIVACY.md](../PRIVACY.md).
