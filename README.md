# chifinanzi

*Scan a product, find out who you are really funding*: wars, occupations, animal testing, environmental destruction.

A FOSS app for Android and iOS (Kotlin Multiplatform), plus an open, community-maintained database of documented
facts about companies. (*chi finanzi?* is Italian for "who are you funding?")

## How it works

1. **Barcode → brand**: Open Food Facts, Open Beauty Facts, Open Products Facts.
2. **Brand → control chain**: Wikidata (brand → company → group → ultimate owner), with explicit rules on what
   counts as control (shares, territory, licensees vs owners).
3. **Chain → traffic light**: ethical criteria in `data/criteria/`, each a YAML file stating what makes it fire,
   evaluated on every company in the chain. Every verdict comes with the facts behind it and their sources.

Facts that are wrong are fixed **at the source** (Wikidata, Wikipedia, Open Food Facts), not here.

## Layout

- `importer/`: Kotlin CLI that builds the data from open sources and explains verdicts
- `data/`: community data
  - `criteria/`: ethical criteria (`weapons`, `occupation`, ...), English with translations
  - `claims/`: sourced facts not on Wikidata (e.g. the UN database of companies in settlements)
  - `seed/`: test brands
- `docs/`: guides, e.g. [contributing to Wikidata](docs/contributing-to-wikidata.md)

## Development

Requirements: JDK 21.

```sh
./gradlew :importer:run --args="wikidata-snapshot"   # download the ownership graph from QLever (~2-3 min, ~850 MB in ~/tmp/chifinanzi-cache)
./gradlew :importer:run --args="wikidata-coverage"   # coverage of the brands in data/seed, offline (~1 s)
./gradlew :importer:run --args="verdict Nutella"     # who controls a brand and which criteria fire, with the why
./gradlew :importer:run --args="verdict --barcode 3017620422003 --lang it"  # same from a barcode, texts in Italian
./gradlew :importer:run --args="ohchr-import"        # regenerate data/claims/occupation/ from the UN database (via Wikipedia)
./gradlew :importer:test                              # tests
./gradlew ktlintCheck detekt                          # lint
./gradlew ktlintFormat                                # auto-format
```

## Licenses

Strong copyleft everywhere.

- **Code**: [GNU AGPL-3.0](LICENSE). Whoever uses the code to provide a network service must publish its source too.
- **Data** (`data/`): [CC BY-SA 4.0](data/LICENSE). Attribution and share-alike.

Upstream sources:
- Wikidata: CC0, flows freely into our data;
- Wikipedia: CC BY-SA 4.0, same license, attributed to the revision used;
- Open Food Facts / Open Beauty Facts / Open Products Facts: ODbL. Today they are only queried; a copy bundled in the
  app will stay under ODbL.
