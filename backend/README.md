# backend — API Spring Boot

Responsable : Harold.

Maven, Java 21, Spring Boot 3.5. Dépendances : Web, Security, Validation, Actuator.
Data JPA, PostgreSQL et Testcontainers arrivent en semaine 2 avec la base de données.

Packages : `api` (endpoints), `analysis.url` (règles sur les liens), `domain` (verdict, raisons), `security`.

Contrat d'API : [docs/api/openapi.yaml](../docs/api/openapi.yaml).

## Lancer en local

```bash
cd backend
./mvnw spring-boot:run          # API sur http://localhost:8080
./mvnw verify                   # tests
```

Essayer :

```bash
curl -s localhost:8080/actuator/health
curl -s -X POST localhost:8080/api/v1/analyses/url \
  -H 'Content-Type: application/json' \
  -d '{"url":"https://paypa1.com/login"}'
```

## Ce qui est en place (semaine 1)

- `POST /api/v1/analyses/url` : analyse rapide d'un lien, sans appel externe.
- `GET /api/v1/analyses/{id}` : relire un résultat (stockage en mémoire, 24 h, remplacé par PostgreSQL en semaine 2).
- Règles : http non chiffré, adresse IP, « @ » dans le lien, lien raccourci, lettres d'autres alphabets, sous-domaines en cascade, imitation de marque (`paypa1.com`, `amaz0n-livraison.fr`).
- Un seul signal de gravité DANGER suffit pour le verdict « Dangereux ».
