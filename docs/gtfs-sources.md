# Sources GTFS : inventaire France, Europe, monde

Inventaire vérifié le 28/11/2026 : **282 flux GTFS statiques dans 61 pays**, dans `data/feeds/catalog.json`. Chaque URL a été testée (réponse et signature zip) ; `verified` dit si elle répondait ce jour-là. Les URL qui contenaient une clé d'éditeur sont masquées (`<CLÉ>`).

| Zone | Flux | Vérifiés | Sources principales |
|---|---|---|---|
| France | 57 | 56 | API transport.data.gouv.fr |
| Europe (hors France) | 136 | 111 | Mobility Database (`feeds_v2.csv`), portails nationaux, Transitland |
| Monde | 89 | 69 | Mobility Database, sites des réseaux, Transitland |

Modes couverts : bus 213, tram 132, métro 88, train 87, bateau 45, BHNS 20, funiculaire et câble 24.

## France

- Les 31 réseaux à métro ou tram, une vingtaine de réseaux de bus parmi les 40 premières agglomérations, et 6 flux ferroviaires (SNCF national, Transilien, Chemins de fer de Provence, Eurostar, Trenitalia, Renfe AVE). 45 flux ont aussi du temps réel (GTFS-RT).
- **Lyon** : le fichier officiel de data.grandlyon.com demande un compte (401). Terminus utilise l'export ODbL listé sur transport.data.gouv.fr, à jour au 28/11/2026 (`data/networks/fr-lyon-tcl.json`).
- **Paris (IDFM)** : 144 Mo, RER et Transilien inclus, couvre environ un mois et republié chaque jour.
- **À surveiller** : une quinzaine de flux expirent d'ici début janvier 2027 (Toulouse, Grenoble, Nîmes…) ; Marseille, Rennes, Amiens, Perpignan et Clermont publient plusieurs fichiers ; le « métro » de Rouen est en réalité un tram ; les téléphériques de Grenoble et Toulon sont dans des flux à part.

## Europe

- **Meilleure couverture pour le moins d'effort, sans clé** : gtfs.de (Allemagne entière, 350 Mo), OVapi (Pays-Bas), opentransportdata.swiss (Suisse et Liechtenstein), Entur (Norvège), Fintraffic (Finlande), Rejseplanen (Danemark), gtfs.be (Belgique), TFI (Irlande), Luxembourg, Estonie, Lituanie. BODS couvre les bus anglais.
- **Clé ou inscription** : Suède (Trafiklab, gratuit), portail national espagnol (Barcelone, Valence, Séville…), TMB, flux autrichien des Verbünde, DELFI (contourné par gtfs.de).
- **Sans flux ouvert utilisable** : Londres (TfL ne publie pas de GTFS, seuls les bus via BODS), train britannique, Newcastle, métro de Madrid (expiré en mai 2026), Moscou, Minsk, Ankara, et quelques villes moyennes.

## Monde

- **Bien couverts et vérifiés** : New York (métro, LIRR), Chicago, San Francisco (Muni), Los Angeles, Boston, Toronto, Montréal, Vancouver, São Paulo (SPTrans), Santiago, Tokyo (Toei), Hong Kong (bus, tram, ferries), Bangkok, Sydney, Melbourne, Auckland, Israël.
- **Clé gratuite** : 511 SF Bay, AC Transit, WMATA (Washington), Tokyo Metro et Kyoto (ODPT), Taïwan (TDX), bus de Buenos Aires, Dubaï (sur demande).
- **Sans GTFS ouvert officiel** : Séoul, Busan, Osaka, Nagoya, toute la Chine continentale, Lima, Riyad, Johannesburg, Le Cap, Mumbai, Singapour (communautaire seulement), MTR de Hong Kong, métro et CPTM de São Paulo.

## Licences : ce qu'on peut redistribuer

Terminus embarquera ou servira des réseaux **convertis** : ce sont des bases de données dérivées.

- **Licence Ouverte Etalab, CC BY, NLOD, OGL, dl-de/by** : attribution obligatoire, redistribution libre. Le champ `source.attribution` de chaque réseau est affiché dans les réglages.
- **ODbL** (Toulouse, Rennes, Grenoble, SNCF, Transilien, Lyon…) : partage à l'identique, le réseau converti reste sous ODbL et doit rester accessible. Compatible avec un dépôt public.
- **Licence Mobilités** (IDFM, SYTRAL) : ODbL avec des conditions en plus. **À faire lire avant de publier les applis en magasin.**
- **Non commercial** (Le Caire, CC BY-NC-SA) : à exclure tant que la question n'est pas tranchée, même pour une appli gratuite avec dons.
- **Licences maison** (MTA, CTA, WMATA, MBTA, SPTrans, ODPT…) : en général attribution et interdiction de laisser croire à un partenariat ; chacune est à lire.
- **Licence non indiquée** (OVapi, Rejseplanen, Trafiklab, plusieurs flux italiens, portugais, des Balkans) : à clarifier avant redistribution.

## Prochaine étape : le catalogue de réseaux

Les flux expirent vite (quelques semaines pour certains) : un réseau figé dans l'appli se périme. Le plan :

1. Un workflow planifié lit `catalog.json`, télécharge les flux sans clé, les convertit avec `tools/gtfs` et publie chaque réseau (`<id>.json.gz`) plus un index en assets d'une Release « données ».
2. Terminus télécharge l'index, propose les villes proches et ne récupère que le réseau choisi, puis le met à jour en arrière-plan.
3. Les flux à clé passent par des secrets GitHub, une fois les conditions d'utilisation lues.
