# GTFS sources: France, Europe, world inventory

Inventory checked on 28/11/2026: **282 static GTFS feeds in 61 countries**, in `data/feeds/catalog.json`. Each URL was tested (response and zip signature); `verified` says whether it responded that day. URLs that contained a publisher key are masked (`<CLÉ>`).

| Area | Feeds | Verified | Main sources |
|---|---|---|---|
| France | 57 | 56 | transport.data.gouv.fr API |
| Europe (excluding France) | 136 | 111 | Mobility Database (`feeds_v2.csv`), national portals, Transitland |
| World | 89 | 69 | Mobility Database, network websites, Transitland |

Modes covered: bus 213, tram 132, metro 88, train 87, ferry 45, BRT 20, funicular and cable car 24.

## France

- The 31 networks with a metro or tram, about twenty bus networks among the 40 largest urban areas, and 6 rail feeds (SNCF national, Transilien, Chemins de fer de Provence, Eurostar, Trenitalia, Renfe AVE). 45 feeds also have real-time data (GTFS-RT).
- **Lyon**: the official file on data.grandlyon.com requires an account (401). Terminus uses the ODbL export listed on transport.data.gouv.fr, up to date as of 28/11/2026 (`data/networks/fr-lyon-tcl.json`).
- **Paris (IDFM)**: 144 MB, RER and Transilien included, covers about one month and is republished every day.
- **To watch**: about fifteen feeds expire by early January 2027 (Toulouse, Grenoble, Nîmes…); Marseille, Rennes, Amiens, Perpignan and Clermont publish several files; Rouen's "metro" is actually a tram; the Grenoble and Toulon cable cars are in separate feeds.

## Europe

- **Best coverage for the least effort, no key**: gtfs.de (all of Germany, 350 MB), OVapi (Netherlands), opentransportdata.swiss (Switzerland and Liechtenstein), Entur (Norway), Fintraffic (Finland), Rejseplanen (Denmark), gtfs.be (Belgium), TFI (Ireland), Luxembourg, Estonia, Lithuania. BODS covers English buses.
- **Key or registration**: Sweden (Trafiklab, free), Spanish national portal (Barcelona, Valencia, Seville…), TMB, Austrian Verbünde feed, DELFI (bypassed through gtfs.de).
- **No usable open feed**: London (TfL does not publish GTFS, only buses through BODS), British rail, Newcastle, Madrid metro (expired in May 2026), Moscow, Minsk, Ankara, and a few mid-sized cities.

## World

- **Well covered and verified**: New York (subway, LIRR), Chicago, San Francisco (Muni), Los Angeles, Boston, Toronto, Montréal, Vancouver, São Paulo (SPTrans), Santiago, Tokyo (Toei), Hong Kong (bus, tram, ferries), Bangkok, Sydney, Melbourne, Auckland, Israel.
- **Free key**: 511 SF Bay, AC Transit, WMATA (Washington), Tokyo Metro and Kyoto (ODPT), Taiwan (TDX), Buenos Aires buses, Dubai (on request).
- **No official open GTFS**: Seoul, Busan, Osaka, Nagoya, all of mainland China, Lima, Riyadh, Johannesburg, Cape Town, Mumbai, Singapore (community only), Hong Kong MTR, São Paulo metro and CPTM.

## Licenses: what can be redistributed

Terminus will bundle or serve **converted** networks: these are derived databases.

- **Licence Ouverte Etalab, CC BY, NLOD, OGL, dl-de/by**: attribution required, free redistribution. Each network's `source.attribution` field is shown in the settings.
- **ODbL** (Toulouse, Rennes, Grenoble, SNCF, Transilien, Lyon…): share-alike, the converted network stays under ODbL and must remain accessible. Compatible with a public repository.
- **Licence Mobilités** (IDFM, SYTRAL): ODbL with extra conditions. **Have it reviewed before publishing the apps in the stores.**
- **Non-commercial** (Cairo, CC BY-NC-SA): exclude until the question is settled, even for a free app with donations.
- **Custom licenses** (MTA, CTA, WMATA, MBTA, SPTrans, ODPT…): usually attribution and a ban on implying a partnership; each one must be read.
- **No license stated** (OVapi, Rejseplanen, Trafiklab, several Italian and Portuguese feeds, Balkan feeds): clarify before redistribution.

## Next step: the network catalog

Feeds expire quickly (a few weeks for some): a network frozen in the app goes stale. The plan:

1. A scheduled workflow reads `catalog.json`, downloads the keyless feeds, converts them with `tools/gtfs` and publishes each network (`<id>.json.gz`) plus an index as assets of a "data" Release.
2. Terminus downloads the index, suggests nearby cities and only fetches the chosen network, then updates it in the background.
3. Keyed feeds go through GitHub secrets, once the terms of use have been read.
