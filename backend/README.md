# backend — API Spring Boot

Responsable : Harold.

Maven, Java 21, Spring Boot 3.5. Dépendances : Web, Security, Validation, Actuator.
Data JPA, PostgreSQL et Testcontainers arrivent en semaine 2 avec la base de données.

Packages : `api` (endpoints), `analysis.url` (règles sur les liens), `analysis.reputation` (URLhaus, Safe Browsing), `domain` (verdict, raisons), `security`.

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
curl -s -X POST localhost:8080/api/v1/analyses/email \
  -H 'Content-Type: message/rfc822' \
  --data-binary @../samples/emails/03-phishing-paypal-compte-limite.eml
```

## Ce qui est en place (semaine 1)

- `POST /api/v1/analyses/url` : analyse d'un lien (règles locales, puis réputation si les clés sont configurées).
- `GET /api/v1/analyses/{id}` : relire un résultat (stockage en mémoire, 24 h, remplacé par PostgreSQL en semaine 2).
- Règles : http non chiffré, adresse IP, « @ » dans le lien, lien raccourci, lettres d'autres alphabets, sous-domaines en cascade, imitation de marque (`paypa1.com`, `amaz0n-livraison.fr`).
- Imitation de marque (`BRAND_IMPERSONATION`), trois formes reconnues :
  - le nom écrit tel quel hors du site officiel : `paypal-securite.com` ;
  - des caractères sosies : `paypa1.com`, `rnicrosoft.com`, « pаypal.com » avec un « а » cyrillique ;
  - une faute de frappe d'une lettre : `microsfot.com`. Signal fort à partir de 7 lettres, « Douteux » pour 6 lettres (`amazom.fr`), ignorée en dessous.
- Les marques, leurs domaines officiels et les mots à ne pas confondre (`lacoste`, `orangerie`...) sont dans `BrandCatalog`. Les accents français ne sont pas signalés.
- Un seul signal de gravité DANGER suffit pour le verdict « Dangereux ».

## Analyse d'un e-mail complet (semaine 5)

`POST /api/v1/analyses/email` reçoit le fichier `.eml` brut (Gmail : « Télécharger le message » ; Outlook : « Enregistrer sous »). Le contenu est lu en mémoire puis oublié : seul le verdict est gardé (RGPD).

| Signal | Code | Gravité |
|---|---|---|
| DMARC en échec : le domaine affiché n'a pas autorisé l'envoi | `DMARC_FAIL` | DANGER |
| SPF en échec ou softfail | `SPF_FAIL` | WARNING |
| Signature DKIM invalide | `DKIM_FAIL` | WARNING |
| Aucune authentification valide | `NOT_AUTHENTICATED` | WARNING |
| Nom affiché d'une marque (« Service PayPal ») avec une autre adresse | `DISPLAY_NAME_BRAND_MISMATCH` | DANGER |
| Nom affiché contenant une autre adresse e-mail | `DISPLAY_NAME_OTHER_ADDRESS` | DANGER |
| Domaine de l'expéditeur imitant une marque (`paypa1.com`) | `SENDER_DOMAIN_IMPERSONATION` | DANGER |
| Réponses envoyées à un autre domaine (Reply-To) | `REPLY_TO_MISMATCH` | WARNING |
| Domaine sosie de celui du destinataire (arnaque au président) | `LOOKALIKE_RECIPIENT_DOMAIN` | DANGER |
| Lien dont le texte affiche un autre site que sa destination | `LINK_TEXT_MISMATCH` | DANGER |
| Liens de l'e-mail (10 max) analysés comme `POST /url` | préfixe « Lien vers … » | selon le lien |

Les SPF/DKIM/DMARC sont lus dans l'en-tête `Authentication-Results` ajouté par la messagerie du destinataire. Les 10 e-mails de `samples/emails` sont rejoués en test (`EmailSamplesTest`).

## Réputation des liens (semaine 2)

En plus des règles locales, l'API demande à deux services si le lien est déjà connu comme malveillant :

| Service | Ce qu'il détecte | Clé | Variable d'environnement |
| --- | --- | --- | --- |
| [URLhaus](https://urlhaus.abuse.ch/) (abuse.ch) | Liens qui distribuent des logiciels malveillants | Gratuite, sur [auth.abuse.ch](https://auth.abuse.ch/) | `URLHAUS_AUTH_KEY` |
| [Google Safe Browsing](https://developers.google.com/safe-browsing) v5 | Hameçonnage, logiciels malveillants ou indésirables | Clé d'API Google Cloud, API « Safe Browsing » activée (usage non commercial) | `SAFE_BROWSING_API_KEY` |
| RDAP (registres des noms de domaine, via la liste [IANA](https://data.iana.org/rdap/dns.json)) | Âge du domaine : créé il y a moins de 7 jours (30 points) ou de 30 jours (15 points) | Aucune | `RDAP_ENABLED=false` pour couper |

- Sans clé, URLhaus et Safe Browsing sont ignorés : ils ne comptent pas dans le statut. La ligne « Services de réputation actifs » au démarrage montre ceux qui sont pris en compte.
- Les deux services sont interrogés en parallèle, 1,5 s au maximum chacun. Un service lent ou en panne n'empêche pas le verdict (statut `PARTIAL`), et une ligne `WARN` du journal dit lequel. Un lien dont les redirections n'ont pas pu être suivies est aussi `PARTIAL`.
- Quand tous les services actifs ont répondu, le statut passe à `COMPLETE`.
- Les réponses sont gardées 6 h en mémoire, indexées par l'empreinte SHA-256 du lien (le lien n'est pas stocké).
- Un lien signalé par un service est classé « Dangereux », avec la raison `URLHAUS_LISTED` ou `SAFE_BROWSING_LISTED`.

Lancer avec les clés (PowerShell) :

```powershell
$env:URLHAUS_AUTH_KEY = "votre-cle"
$env:SAFE_BROWSING_API_KEY = "votre-cle"
.\mvnw.cmd spring-boot:run
```

Les clés ne doivent jamais être commitées.

## Suivi des redirections (semaine 4)

Avant d'analyser un lien, l'API suit ses redirections (301, 302, 303, 307, 308) pour connaître sa vraie destination. Un `bit.ly` qui mène à `paypa1.com` est donc classé « Dangereux ».

- Requêtes `HEAD` (la page n'est pas téléchargée), `GET` seulement si le site refuse `HEAD`.
- 5 redirections au maximum, 1,2 s au total.
- Les règles locales s'appliquent au lien d'origine **et** à la destination finale ; la réputation porte sur la destination finale.
- Raisons ajoutées : `REDIRECTS_TO` (information), `LONG_REDIRECT_CHAIN` (3 redirections ou plus), `REDIRECT_TO_INTERNAL`.
- **Protection SSRF** : avant chaque requête, l'adresse IP du site est vérifiée. Les adresses internes (127.0.0.1, 10.x, 192.168.x, 169.254.169.254...) sont refusées, pour qu'un lien piégé ne puisse pas faire interroger notre propre réseau par le serveur (`AddressPolicy`).
- `REDIRECTS_ENABLED=false` pour couper le suivi.
