## What and why

<!-- What this changes, and the issue it closes if any (Closes #123). -->

## Checklist

- [ ] `./gradlew ktlintCheck detekt :core:jvmTest :shared:jvmTest :importer:test` passes (detekt also checks the SPDX
      licence header of new files)
- [ ] New facts in `data/` have a source, and respect the source's licence (see CONTRIBUTING.md)
- [ ] New user-facing texts are translated (English and Italian at least)
