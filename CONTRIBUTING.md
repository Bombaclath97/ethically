# Contributing to Ethic Ally

Thank you for helping! Ethic Ally shows which group controls a brand and what that group does, with a source for
every fact. Contributions of every kind are welcome: data, code, translations, design, bug reports.

## Fix data at the source first

Most wrong results come from the open data we read, and fixing it there helps everyone, not only this app:

- **Who owns a brand** comes from **Wikidata**: correct the item (owned by, parent organization, start/end dates,
  industry), always with a reference. See [contributing to Wikidata](docs/contributing-to-wikidata.md).
- **Products and barcodes** come from **Open Food Facts / Beauty / Products Facts**: add or fix the product with the
  Open Food Facts app.
- Then open a [wrong data issue](../../issues/new/choose) if something still looks wrong in the app.

We do not keep local overrides of Wikidata facts.

## Sourced facts in `data/`

`data/criteria/` holds the criteria (what is judged, and how), `data/claims/` the sourced facts that are not on
Wikidata. Rules for claims:

- **Facts only, each with its source**: "list X names company Y", with the page or document that says it.
- **Respect the source's licence.** Openly licensed sources (CC0, CC BY-SA) can be imported. Others are
  hand-picked references to single facts, never a bulk copy or scraping, and say so in their folder's README (see
  `data/claims/exclusions/` and `data/claims/forced-labour/`). If unsure, open an issue first.
- **Absence means nothing**: a company missing from a list is "nothing found", never green or red.
- Keep the source's own wording for what a listing means, and add the company's response where the source gives
  one.

## Code

Requirements and commands are in the [README](README.md#development). Before opening a pull request:

```sh
./gradlew ktlintFormat
./gradlew ktlintCheck detekt :core:jvmTest :shared:jvmTest :importer:test
```

- Kotlin, English identifiers and comments; user-facing texts go in `composeResources/values*/strings.xml` (English
  and Italian at least) or, for criteria, in the YAML `translations`.
- Commit messages follow [Conventional Commits](https://www.conventionalcommits.org/) (`feat:`, `fix:`,
  `feat(data):`, ...).
- Every source file starts with this header (`detekt` checks it, see `config/license.template`):

  ```kotlin
  // SPDX-FileCopyrightText: 2026 The Ethic Ally contributors
  // SPDX-License-Identifier: AGPL-3.0-or-later
  ```

## Translations

Add `shared/src/commonMain/composeResources/values-<lang>/strings.xml`, list the language in
`androidApp/src/main/res/xml/locales_config.xml`, and add the `translations.<lang>` block to the criteria in
`data/criteria/`.

## Licences of contributions

By contributing you agree that your contribution is licensed like the part of the project it goes into: code under
the [GNU AGPL-3.0 or later](LICENSE), data in `data/` under [CC BY-SA 4.0](data/LICENSE) (except the references described in
the README's licence section).

## Conduct

Everyone taking part follows our [Code of Conduct](CODE_OF_CONDUCT.md).
