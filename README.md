# chifinanzi

Scansiona un prodotto, scopri chi finanzi davvero: guerre, occupazioni, test sugli animali, devastazione ambientale.

App FOSS per Android e iOS (Kotlin Multiplatform) più un database aperto e comunitario di fatti documentati sulle aziende.

## Struttura

- `importer/`: CLI Kotlin che importa dati da fonti aperte (Wikidata, SIPRI, B Corp, ...)
- `data/`: dati curati dalla comunità: `seed/` (marchi di test), `criteria/` (criteri etici, uno per file YAML), `claims/` (fatti con fonte non presenti su Wikidata)
- `docs/`: guide, tra cui [come contribuire a Wikidata](docs/contribuire-a-wikidata.md)

La proprietà dei marchi viene da Wikidata; il collegamento barcode → marchio da Open Food Facts,
Open Beauty Facts e Open Products Facts (ODbL). I dati sbagliati si correggono **alla fonte**, non qui.

## Sviluppo

Requisiti: JDK 21.

```sh
./gradlew :importer:run --args="wikidata-snapshot"   # scarica il grafo di proprietà da QLever (~2-3 min, ~850 MB in ~/tmp/chifinanzi-cache)
./gradlew :importer:run --args="wikidata-coverage"   # copertura sui marchi in data/seed, offline (~1 s)
./gradlew :importer:run --args="verdict Nutella"     # chi controlla un marchio e quali criteri scattano, con il perché
./gradlew :importer:run --args="verdict --barcode 3017620422003"  # lo stesso partendo dal codice a barre (Open Food/Beauty/Products Facts)
./gradlew :importer:run --args="ohchr-import"        # rigenera data/claims/occupazione/ dal database ONU (via Wikipedia)
./gradlew :importer:test                              # test
./gradlew ktlintCheck detekt                          # lint
./gradlew ktlintFormat                                # formattazione automatica
```

## Licenze

Tutto è copyleft forte.

- **Codice**: [GNU AGPL-3.0](LICENSE). Anche chi usa il codice per offrire un servizio in rete deve pubblicarne i sorgenti.
- **Dati** (`data/`): [CC BY-SA 4.0](data/LICENSE). Attribuzione e condivisione allo stesso modo.

Fonti a monte:
- Wikidata: CC0, confluisce liberamente nei nostri dati;
- Wikipedia: CC BY-SA 4.0, stessa licenza, con attribuzione alla revisione usata;
- Open Food Facts / Open Beauty Facts / Open Products Facts: ODbL. Oggi vengono solo interrogati; una loro copia
  inclusa nell'app resterà sotto ODbL.

