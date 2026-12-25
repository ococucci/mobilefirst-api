# Orange Order First · API

Backend Spring Boot de la prise de commande mobile en boutique. Il expose l'API attendue par le front
Angular [`ococucci/mobilefirst`](https://github.com/ococucci/mobilefirst) et orchestre les API du SI listées dans la
cinématique (section 9). Tant que `orderfirst.integrations=stub` (valeur par défaut), ces API du SI sont
bouchonnées avec le même jeu de démonstration que le front.

## Démarrer

Prérequis : Java 21.

```bash
./mvnw spring-boot:run      # http://localhost:8080
./mvnw test                 # tests unitaires et parcours de bout en bout
./mvnw package              # jar exécutable dans target/
```

- Documentation OpenAPI : http://localhost:8080/swagger-ui.html (JSON : `/v3/api-docs`)
- Santé : http://localhost:8080/actuator/health (appelé par le front au démarrage pour vérifier que l'API répond)
- CORS : `orderfirst.cors.allowed-origins` pour `/api/**` et `management.endpoints.web.cors.allowed-origins` pour
  le health (par défaut `http://localhost:4200`, le front en développement) : ajouter l'origine du front aux deux

## Endpoints

Préfixe : `/api/v1`. Une recherche sans résultat répond **204 No Content** (corps vide) : numéro inconnu,
aucun client existant, client ou contrat inconnu en lecture. Ce n'est pas une erreur.

Les erreurs sortent au format ProblemDetail (RFC 7807) :

- **400 Saisie invalide** : la propriété `errors` liste chaque champ en erreur (`field` en chemin JSON, `message`
  identique à celui affiché par le front), pour placer le message sous le bon champ ;
- **404 Introuvable** : une action porte sur un élément inconnu (commande ou client inconnus, ligne qui
  n'appartient pas au client…) ;
- **422 Opération impossible** : règle de gestion bloquante (score rouge, client entreprise en acquisition,
  ligne avec commande en cours, ligne Card re-scorée orange ou rouge…).

| Méthode et chemin | Usage | API du SI |
| --- | --- | --- |
| `GET /customers?msisdn=` | Identification par MSISDN (204 si le numéro est inconnu) | Party |
| `GET /customers/{id}` | Client par identifiant (204 si inconnu) | Party |
| `POST /customers/existence-checks` | Recherche d'existence avant création d'un client sans numéro : le client existant, ou 204 | Party |
| `POST /customers` | Contrôle Préventel puis création (pas de création si score rouge) | api-scoring, Party |
| `PUT /customers/{id}` | Étape Client : mise à jour, Préventel relancé si nom, prénom ou date de naissance changent | api-scoring, Party |
| `GET /customers/{id}/lines` | Lignes mobiles du client (non renvoyées avec le client : demandées seulement pour un changement de forfait, d'options ou de SIM) | Party |
| `GET /customers/{id}/lines/{msisdn}` | Détail d'une ligne (offre, mensualité, type de SIM, options), demandé quand le vendeur choisit la ligne : la liste peut n'en donner qu'un résumé | Party |
| `GET /customers/{id}/pending-lines` | Lignes avec une commande en cours | api-order |
| `POST /customers/{id}/lines/{msisdn}/rescoring` | Re-scoring d'une ligne Card avant changement de forfait | api-scoring |
| `GET /catalog/offers?territoire=&segmentation=&scoring=` | Forfaits vendables sur le territoire de l'adresse du client (toutes les offres sans `territoire`), avec pour chacun son niveau, ses options (et leurs incompatibilités), ses remises et l'éligibilité Open ML ; `segmentation` (`GP` ou `BUSINESS`, segmentation du client) : seules les offres de ce segment ; `scoring` (`WHITE`, `GREEN`, `ORANGE`, `RED`, `BLACK`, scoring du client ; le front envoie `GREEN`, `ORANGE` ou `RED` selon le score vert, orange ou rouge), transmis au catalogue | Catalogue Castor, api-promo advice |
| `GET /eligibleOffers/{offerId}?territoire=&segmentation=&scoring=` | Offres compatibles avec l'offre actuelle d'une ligne, proposées pour un changement de forfait (sans l'offre actuelle), pour la segmentation (`GP` ou `BUSINESS`) et le scoring du client (`WHITE`, `GREEN`, `ORANGE`, `RED`, `BLACK`) | Service eligibleOffers, Castor, api-promo advice |
| `GET /eligibleOptions/{offerId}?territoire=&segmentation=` | Options proposées en modification d'options pour une ligne de cette offre, telles que renvoyées par le service (libellé, prix, option incluse, incompatibilités, sans services techniques) ; l'offre peut ne plus être au catalogue ; pour le territoire et la segmentation du client (`GP` ou `BUSINESS`), que le serveur déduit aussi du client pour contrôler une modification d'options | Service eligibleOptions |
| `GET /catalog/sim-reasons` | Liste de référence | — |
| `GET /catalog/donor-operators` | Opérateurs donneurs pour la portabilité : `id` (code opérateur sur 2 chiffres) et `label` | API PNM (`GET /operator`) |
| `POST /portability/eligibility-checks` | Éligibilité d'un numéro et de son RIO à la portabilité entrante (`msisdn`, `rio`, `operator`, `postalCode` facultatif) : `eligible`, `reasons` (`code`, `label`) et, seulement si le numéro est portable, `portingDays` (jours ouvrés à partir du 2e jour ouvré suivant, sur 60 jours) | API PNM (`POST /eligibility/in` puis `GET /businessDays`) |
| `GET /catalog/countries` | Pays (`id`, `label`) pour la nationalité d'origine ; `identity.nationalite` contient l'`id` du pays | Référentiel des pays (bouchon : codes ISO 3166-1 alpha-2) |
| `GET /numbers/available` | Numéros de mobile disponibles | api ressource |
| `POST /open-ml/sponsor-checks` | Recherche du sponsor Open ML par N° de mobile ou ND : nom, prénom et `tokenId` (jeton RHOC) | api RHOC |
| `GET /hardware/terminals` | Modèles de terminaux : marque, modèle, prix par niveau d'offre (absent si le terminal n'est pas proposé avec cette gamme), couleurs | Enabler si-financier |
| `POST /hardware/iccid-checks` | Contrôle de l'ICCID (`ok`, `format`, `inconnu`) | Enabler si-financier |
| `POST /hardware/sim-scans` | Lecture simulée du code-barres d'une SIM | Enabler si-financier |
| `POST /sepa-mandates` | Contrôle et stockage du mandat SEPA (signé hors outil) : renvoie l'information bancaire tokenisée (`uid`, `codeIban`, `bankIdentifier`, `bankBranchIdentifier`, `accountNumber`, `ribCheckDigits`), avec la banque (`bankName`, `bankBranchName`, `codeBic`) et l'état (`status`, TOKENIZED) ; à la commande, seuls l'identifiant et le jeton sont contrôlés, la banque est reprise d'IML | api IML |
| `GET /addresses?q=` | Complétion d'adresse | Api-ORAS |
| `POST /contracts` | Génère le contrat de la commande et le stocke (sauf modification d'options) | api EPC, Api-document |
| `GET /contracts/{documentId}` | Téléchargement du contrat (PDF), 204 si inconnu | Api-document |
| `POST /orders` | Valide et crée la commande, puis la publie dans le bus PubSub | api-order, PubSub |
| `POST /orders/{orderNumber}/cash-payments` | Enregistre le paiement effectué en caisse | Enabler managePayment |

### Commande (`POST /contracts` et `POST /orders`)

Le même corps sert à générer le contrat puis à valider la commande. Sur tous les parcours, `searchMsisdn` porte
le numéro saisi pour rechercher le client (chiffres seuls, repris tel quel ; il peut différer de `lineMsisdn`).
Les autres champs dépendent de `flow` :

| `flow` | Champs |
| --- | --- |
| `acquisition` | `holder`, `billingAddress`, `number` (`nouveau` + `msisdn`, ou `portabilite` + `rio`, `portedMsisdn`, `operator` (code de l'opérateur donneur), `portingDate` (un des `portingDays` du contrôle d'éligibilité) ; l'éligibilité PNM est revérifiée à la commande), `offer` (`{ "id": … }`, le serveur complète `bscsId` et `libelle` depuis le catalogue), `options` (liste de `{ "id": … }`, complétées de même), `promo` (`{ "id": … }` : remise api-promo advice choisie parmi les `promos` de l'offre, pas Open ML ; la première par défaut si elle n'est pas envoyée, refusée si l'offre ne la propose pas ; le serveur complète `bscsId` et `libelle`, `null` si l'offre n'a pas de remise), `openMlSponsor` (sponsor renvoyé par la recherche RHOC : `msisdn`, `lastName`, `firstName`, `tokenId`), `openMlConditionsAccepted`, `sim` (`type`, `iccid`), `terminal` (`id` du modèle, `colorId`, `imei`), `ibanToken` (tel que renvoyé par `POST /sepa-mandates`), `ibanHolder` (titulaire du compte saisi avec l'IBAN, obligatoire avec le mandat ; peut différer de `holder`) |
| `forfait` | `lineMsisdn`, `offer` (`{ "id": … }`, le serveur complète `bscsId` et `libelle` depuis le catalogue), `options` (liste de `{ "id": … }`, complétées de même), `promo` (`{ "id": … }` : remise api-promo advice choisie parmi les `promos` de l'offre, pas Open ML ; la première par défaut si elle n'est pas envoyée, refusée si l'offre ne la propose pas ; le serveur complète `bscsId` et `libelle`, `null` si l'offre n'a pas de remise), `openMlSponsor` (sponsor renvoyé par la recherche RHOC : `msisdn`, `lastName`, `firstName`, `tokenId`), `openMlConditionsAccepted` |
| `options` | `lineMsisdn`, `options` (liste complète souhaitée de `{ "id": … }` parmi les options d'eligibleOptions ; les autres options de la ligne, comme les services techniques, ne sont ni envoyées ni retirées), `changeService` (`add`, `remove`, `modify` : listes de `{ "id", "bscsId", "libelle" }`, préparé par le front ; le serveur le recalcule d'après la ligne et eligibleOptions, `modify` reste vide) |
| `sim` | `lineMsisdn`, `simReason`, `sim` ; le serveur renseigne `holder` et `billingAddress` d'après le client |

Pour valider : `contractRef` (renvoyé par `POST /contracts`) et `contractSigned: true` (sauf `options`),
`cgvAccepted: true` et `privacyAccepted: true`.

Toutes les règles de gestion sont revérifiées côté serveur (le front n'est pas une source de confiance) et le
montant à régler en caisse est recalculé : tarif unique de la Carte Prépayée (son `price`, qui n'est pas une mensualité ; aussi dû pour un passage
à la Carte Prépayée en changement de forfait), terminal au prix du niveau de l'offre, frais de 10 € pour une SIM
perdue ou volée. À la validation, la SIM sort du stock, le numéro choisi est réservé, la ligne passe en
« commande en cours » et le message `orange-order-first.mobile.order-validated` est publié.

Si un sponsor Open ML est activé (et la remise possible), le serveur renseigne `openMl` dans la commande : la remise
Open ML de l'offre telle que dans le catalogue (`id`, `label`, `monthlyDiscount`, `bscsId`) ; `null` sinon.

### Offres

Chaque offre de `GET /catalog/offers` porte ce qui dépend d'elle :

- `bscsId` : identifiant de l'offre dans BSCS (chaque option porte aussi le sien) ;

- `level` : niveau de l'offre (`nonsub`, `card`, `silver`, `gold`, `elite`, `platine`), qui fixe le tarif
  (niveau de subvention) du terminal vendu avec elle ;
- `openMl` : éligibilité, code (`id`), identifiant BSCS (`bscsId`) et libellé (`label`, affiché sur l'offre comme une promo) et montant de la
  remise Open ML (`monthlyDiscount` : 5 € pour une offre d'entrée de
  gamme, 10 € sinon ; non éligible pour la Carte Prépayée) ;
- `options` : options proposées avec cette offre, à un prix propre à l'offre ; une option `included` est gratuite
  et toujours active ; `incompatibleOptions` liste les identifiants des options qui ne peuvent pas être actives en
  même temps qu'elle (l'incompatibilité vaut dans les deux sens, même déclarée d'un seul côté) ;
  ; une option peut porter des `parameters` (`id`, `description`, `value` par défaut, `possibleValues` : identifiant →
  libellé, vide pour une saisie libre). Dans la commande, chaque option envoie les valeurs de ses paramètres
  (`parameters: [{ "id", "value" }]`, l'identifiant pour une liste) ; une valeur non envoyée reprend celle de la ligne
  (`Line.optionParameters`), sinon la valeur par défaut. Le serveur refuse une valeur vide ou non proposée et renvoie
  les valeurs retenues ; en modification d'options, une option gardée dont un paramètre change va dans
  `changeService.modify`
- `promos` : remises api-promo advice proposées avec l'offre (`id`, `bscsId`, `label`, `monthlyDiscount`,
  `durationMonths`), dans l'ordre du service, liste vide si l'offre n'en a pas. Une seule est appliquée (les remises
  ne se cumulent pas) : celle choisie dans la commande (`promo`), la première par défaut.

Une commande ne peut porter que des options proposées avec l'offre choisie (ou, pour une modification d'options,
avec l'offre actuelle de la ligne), sans deux options incompatibles, une option incluse comprise
(erreur « Options incompatibles : … et … » sur le champ `options`).

### Terminaux

`GET /hardware/terminals` renvoie un modèle par entrée, avec son prix pour chaque niveau d'offre et ses couleurs :

```json
{ "id": "ip16-128", "brand": "APPLE", "model": "iPhone 16 5G 128Go",
  "prices": { "nonsub": 969.0, "card": 969.0, "silver": 829.0, "gold": 689.0, "elite": 619.0, "platine": 549.0 },
  "colors": [ { "id": "ip16-128-bleu", "label": "bleu" } ] }
```

La commande désigne le modèle et la couleur (`"terminal": { "id": "ip16-128", "colorId": "ip16-128-bleu", "imei": "…" }`) ;
la couleur doit être proposée pour ce modèle. Le serveur applique le prix du niveau de l'offre choisie.

### Message publié à la validation

En plus de l'en-tête (`orderNumber`, `createdAt`, `flow`, `customerId`, `msisdn`, `cashDue`) et de la commande
saisie (`order`), le message recopie ce qui a été vendu, avec libellés et prix du jour de la vente :

- acquisition et changement de forfait : `offer` (offre, options actives dont les incluses, remise, Open ML
  appliqué, `monthlyPrice` et `monthlyPriceDuringPromo`, mensualité pendant la durée de la remise) ;
- modification d'options : `optionsChange` (options ajoutées et retirées, `monthlyDelta`) ;
- acquisition avec terminal : `terminal` (modèle, couleur, `level` de l'offre, `price` appliqué, `imei`).

```json
"offer": {
  "id": "bl-60", "label": "Forfait bloqué 60 Go", "price": 22.99,
  "options": [ { "id": "europe", "label": "Option Europe 10 Go", "price": 5.0, "included": false } ],
  "promo": { "id": "promo-10e-6m", "label": "−10 € / 6 mois", "monthlyDiscount": 10.0, "durationMonths": 6 },
  "openMl": { "id": "OPENML_10E", "label": "Open ML −10 €/mois", "sponsor": "0690654321", "sponsorLastName": "MARTIN",
              "sponsorFirstName": "JULIEN", "tokenId": "RHOC-5f0c…", "monthlyDiscount": 10.0 },
  "monthlyPrice": 17.99,
  "monthlyPriceDuringPromo": 7.99
}
```

## Organisation du code

```
src/main/java/com/orderfirst/api/
  model/     objets métier, une classe par type (getters, setters, equals, hashCode, toString) :
             client, ligne, offre, option, remise, commande, message publié…
  domain/    règles de gestion, messages de validation (alignés sur le front), listes de référence
  port/      une interface par API du SI (Party, api-scoring, Castor, api-order, PubSub…)
  stub/      implémentations bouchonnées de ces interfaces (orderfirst.integrations=stub)
  service/   identification du client, contrat et commande (contrôles et orchestration)
  web/       contrôleurs REST
  config/    CORS, OpenAPI, format des erreurs, horloge
```

Pour brancher le SI réel : implémenter les interfaces de `port/` (clients HTTP, publication PubSub…) dans des
beans activés par une autre valeur de `orderfirst.integrations`. Les services et contrôleurs ne changent pas.

## Jeu de démonstration

Identique au front : `06 90 12 34 56` (Mme Marie Dupont, score vert, 4 lignes dont une Card et une avec
commande en cours), `06 96 77 88 99` (score orange, ligne Card), `06 94 99 90 00` (score rouge),
`06 90 40 05 00` (client entreprise). Préventel renvoie rouge ou orange si le nom contient ce mot. Sponsors Open ML
`0690654321` (MARTIN JULIEN), `0696112233` et le ND `0590240254`, aussi au format international (590…), ICCID en stock `8933010000000000001` à `…043`, IBAN `FR76 3000 6000 0112 3456 7890 189`,
IMEI `490154203237518`.
