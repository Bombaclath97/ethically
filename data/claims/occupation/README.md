# Claims: occupation

Facts for the [`occupation`](../../criteria/occupation.yaml) criterion: the business enterprises listed in the
**UN (OHCHR) database of business enterprises involved in the listed activities in Israeli settlements** in the
Occupied Palestinian Territory, including East Jerusalem (Human Rights Council resolution 31/36).

| File | Edition | UN document | Enterprises |
|---|---|---|---|
| `ohchr-2025.yaml` | 2025 | [A/HRC/60/19](https://www.un.org/unispal/wp-content/uploads/2025/09/a-hrc-60-19-aev.pdf), 2025-09-26 | 158 |

## How they are made

The files are **generated** by `importer ohchr-import --edition <year>`: do not edit them by hand.

1. The list comes from the Wikipedia transcription
   ["List of companies operating in West Bank settlements"](https://en.wikipedia.org/wiki/List_of_companies_operating_in_West_Bank_settlements),
   at the revision given in the file header. The 2025 transcription was checked against annex I of the UN report.
2. Each enterprise is linked to Wikidata. The `subject_match` field says how:
   - `qid-in-source`, `enwiki-link`, `hewiki-link`: from the link in the source, reliable;
   - `enwiki-link-uncertain`: the linked article has a different name (e.g. "Amot Investments" → Energix), **to review**;
   - `name`: by name, single candidate, **to review**;
   - `none`: not identified (mostly small enterprises without a Wikidata item).
3. The criterion applies to the enterprise and, by propagation, to every brand it controls.

To fix a link: fix the link on Wikipedia or the item on Wikidata, then regenerate.

## What this data does *not* say

According to the UN, the listing *"does not purport to constitute a judicial or quasi-judicial process of any
kind, nor does it provide any legal characterization of the listed activities or business enterprises'
involvement therein"* (A/HRC/60/19). We report the fact ("it is on the UN list, for these activities"), with
its source.

## 2026 edition

Report [A/HRC/63/20](https://www.ohchr.org/en/documents/thematic-reports/ahrc6320-database-all-business-enterprises-involved-activities-detailed)
(214 enterprises according to OHCHR) is not yet fully transcribed on Wikipedia: completing it there is how it
gets here.

## License

[CC BY-SA 4.0](../../LICENSE), like all the project's data and like the Wikipedia transcription it derives from.
Attribution: Wikipedia contributors, "List of companies operating in West Bank settlements" (revision given in the
file); original source: Office of the United Nations High Commissioner for Human Rights (OHCHR).
