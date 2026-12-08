# Ethic Ally

*Read it as "ethically".* (Former codename: `chifinanzi`, Italian for "who are you funding?".)

*Scan a product, find out who you are really funding*: wars, occupations, animal testing, environmental destruction.

A FOSS app for Android and iOS (Kotlin Multiplatform), plus an open, community-maintained database of documented
facts about companies.

## How it works

1. **Barcode → brand**: Open Food Facts, Open Beauty Facts, Open Products Facts.
2. **Brand → control chain**: Wikidata (brand → company → group → ultimate owner), with explicit rules on what
   counts as control (shares, territory, licensees vs owners).
3. **Chain → traffic light**: ethical criteria in `data/criteria/`, each a YAML file stating what makes it fire,
   evaluated on every company in the chain. Every verdict comes with the facts behind it and their sources.

Facts that are wrong are fixed **at the source** (Wikidata, Wikipedia, Open Food Facts), not here.

## Layout

- `shared/`: the app's shared code (Kotlin Multiplatform + Compose Multiplatform): model, UI, strings
  (`composeResources/values/` English, `values-it/` Italian, ...)
- `androidApp/`: the Android app (a thin shell around `shared`, plus the camera scanner)
- `core/`: pure Kotlin shared by importer and app: name matching and the app database schema
- `importer/`: Kotlin CLI that builds the data from open sources, explains verdicts and builds the app database
- `data/`: community data
  - `criteria/`: ethical criteria, English with translations. On the group controlling the brand: `weapons`,
    `fossil-fuels`, `tobacco`, `occupation`, `human-rights`, `boycott-calls`; on the scanned product
    (`criteria/product/`, from Open Food Facts): environmental impact (Green-Score), palm oil, certifications
  - `claims/`: sourced facts not on Wikidata: the UN database of companies in settlements, references to NBIM
    exclusions, and a sample of the BDS boycott targets
  - `seed/`: test brands
- `docs/`: guides, e.g. [contributing to Wikidata](docs/contributing-to-wikidata.md)

## Development

Requirements: JDK 21 (Gradle's daemon is pinned to it in `gradle/gradle-daemon-jvm.properties`). For the app:
the Android SDK (`ANDROID_HOME`), easiest through Android Studio with the Kotlin Multiplatform plugin. iOS builds
need macOS with Xcode.

App:

```sh
./gradlew :importer:run --args="app-db"              # build the app database (needs the snapshot, see below; ~20 s, ~20 MB)
./gradlew :androidApp:installDebug                    # build and install on a running emulator/device
./gradlew :shared:jvmTest :core:jvmTest :androidApp:testDebugUnitTest  # app and core tests (no device needed)
```

The app works **offline**: it ships a SQLite database (`ethically.db`, gitignored) built by `importer app-db`
with the same control rules and criteria as `verdict`, applied once in bulk. Built without it (a fresh clone),
the app falls back to a few **example results**, clearly marked as such. Barcodes (scanned with the camera, or
typed) are looked up online on Open Food Facts / Beauty / Products Facts, sending only the barcode; the brand found
is then checked offline. The scanner uses CameraX and ZXing (both Apache 2.0): no Google Play services. UI texts live in `composeResources`: to add a language, add a
`values-<lang>/strings.xml` and list it in `androidApp/src/main/res/xml/locales_config.xml`.

Importer and data:

```sh
./gradlew :importer:run --args="wikidata-snapshot"   # download the ownership graph from QLever (~2-3 min, ~850 MB in ~/tmp/ethically-cache)
./gradlew :importer:run --args="wikidata-coverage"   # coverage of the brands in data/seed, offline (~1 s)
./gradlew :importer:run --args="verdict <brand>"     # who controls a brand and which criteria fire, with the why
./gradlew :importer:run --args="verdict --barcode <barcode> --lang it"  # same from a barcode, texts in Italian
./gradlew :importer:run --args="ohchr-import"        # regenerate data/claims/occupation/ from the UN database (via Wikipedia)
./gradlew :importer:run --args="app-db"              # the database the app ships with
./gradlew :importer:test                              # importer tests
./gradlew ktlintCheck detekt                          # lint
./gradlew ktlintFormat                                # auto-format
```

## Releases

CI (`.github/workflows/ci.yml`) runs lint, tests and a debug build on every pull request. A tag `vX.Y.Z` on `main`
runs `.github/workflows/release.yml`: it builds a fresh database (Wikidata snapshot + `data/`), signs the APK with the
release key kept in the repository secrets (`ETHICALLY_KEYSTORE_BASE64`, `ETHICALLY_KEYSTORE_PASSWORD`,
`ETHICALLY_KEY_ALIAS`, `ETHICALLY_KEY_PASSWORD`) and publishes it on GitHub Releases. A tag with a suffix
(`v0.2.0-beta.1`) is published as a pre-release.

## Licenses

Strong copyleft everywhere.

- **Code**: [GNU AGPL-3.0 or later](LICENSE) (`SPDX-License-Identifier: AGPL-3.0-or-later` in every source file). Whoever uses the code to provide a network service must publish its source too.
- **Data** (`data/`): [CC BY-SA 4.0](data/LICENSE). Attribution and share-alike. One exception:
  `data/claims/exclusions/nbim-*.yaml`, references to exclusions published by Norges Bank Investment Management,
  which are not licensed by NBIM (see [its README](data/claims/exclusions/README.md)), and
  `data/claims/forced-labour/aspi-*.yaml`, references to ASPI's report *Uyghurs for sale*, which is not openly
  licensed (see [its README](data/claims/forced-labour/README.md)).
- **Font**: [Bricolage Grotesque](https://github.com/ateliertriay/bricolage), SIL Open Font License 1.1
  ([licence](shared/src/commonMain/composeResources/files/licenses/OFL-BricolageGrotesque.txt)), bundled as static
  instances cut from the variable font.

Upstream sources:
- Wikidata: CC0, flows freely into our data;
- Wikipedia: CC BY-SA 4.0, same license, attributed to the revision used;
- Open Food Facts / Open Beauty Facts / Open Products Facts: ODbL. Today they are only queried; a copy bundled in the
  app will stay under ODbL.
- Norges Bank Investment Management: individual exclusions referred to (criterion, date, link to the decision) with
  attribution, as NBIM allowed by email; no copy of its list, no automated copying.
- BDS movement: a small sample of its boycott targets, while we ask about reuse.
- Fur Free Retailer: a small hand-picked sample of its list, each brand with its page.
- ASPI, *Uyghurs for sale* (2020): single companies referred to with the report as source; no copy of the report.
