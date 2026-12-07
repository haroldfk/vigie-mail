# Échantillons de test

Tous les e-mails ici sont **fictifs**, écrits pour les tests. Ils reprennent les arnaques les plus fréquentes en France (faux colis, faux remboursement ameli ou impôts, compte PayPal « limité », mot de passe Microsoft, arnaque au président) et des e-mails légitimes pour vérifier qu'on ne crie pas au loup.

| Fichier | Contenu |
| --- | --- |
| `urls/urls.csv` | 20 liens avec le verdict attendu. Rejoué par les tests du backend (`UrlSamplesTest`). |
| `emails/*.eml` | 6 hameçonnages et 4 e-mails légitimes, avec des en-têtes SPF/DKIM/DMARC. |
| `emails/expected.csv` | Verdict attendu et signaux de chaque e-mail (servira à l'analyse des e-mails en janvier). |

Domaines et adresses IP : on utilise autant que possible les noms réservés à la documentation (`example.com`, `203.0.113.0/24`, `198.51.100.0/24`). Les domaines sosies (`paypa1.com`...) ne doivent **jamais** être ouverts dans un navigateur.

**Jamais d'e-mail réel non anonymisé ici.** Le dossier `samples/private/` est ignoré par Git pour vos tests locaux.
