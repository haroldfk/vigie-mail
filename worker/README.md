# worker — analyse asynchrone

Responsables : Harold (règles) et Bryan (exécution, bac à sable).

- Consomme les tâches RabbitMQ envoyées par l'API.
- Vérifie la réputation des liens, suit les redirections, complète le verdict.
- Mars 2027 : ouvre les liens dans un conteneur Playwright jetable, sans accès au réseau interne.
