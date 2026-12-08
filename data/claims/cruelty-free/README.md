# Claims: cruelty-free and animal testing

Who certifies or lists a brand as not testing on animals, and who lists a company as testing on animals. Used by
the [`cruelty-free`](../../criteria/cruelty-free.yaml) criterion (the brand alone) and the
[`animal-testing`](../../criteria/animal-testing.yaml) criterion (the companies controlling the brand).

| File | Source | Entries |
|---|---|---|
| `leaping-bunny-2026-sample.yaml` | [Cruelty Free International, approved brands](https://www.crueltyfreeinternational.org/approved-brands/) (Leaping Bunny programme), checked 2026-12-08 | 3 (sample) |
| `peta-2026-sample.yaml` | [PETA's cruelty-free list](https://crueltyfree.peta.org/) (formerly "Beauty Without Bunnies"), checked 2026-12-08 | 21 (sample) |

## A sample, written by hand

Neither list is openly licensed (see below). So these files are **small samples picked and written by hand**,
within fair use: brands people meet in Italian shops, and the big groups behind them, each entry a fact ("PETA
lists X as a company that does test on animals") with the page that says it. The lists are **never imported in
bulk or scraped**. These files are distributed under the CC BY-SA 4.0 licence of `data/` only as far as our own
work goes (the selection and the transcription of facts); the lists themselves remain their owners'.

**Absence means nothing.** A brand that is not in a sample may well be certified, or may test on animals: the app
says "nothing found" and names what was checked, never "not cruelty-free".

## How the facts are used

- **Leaping Bunny approval and PETA's "cruelty-free" category are about a brand**, so they count for that brand
  only (`cruelty-free` criterion, scope `brand`): a certified parent says nothing about its other brands, and a
  certified brand stays certified whoever owns it.
- **A company that tests on animals finances tests with the money of every brand it controls**, so PETA's "does
  test" and "working for regulatory change" categories also count, separately, for the brands it controls
  (`animal-testing` criterion, scope `owners`). Example: Garnier is Leaping Bunny approved (green on
  `cruelty-free`) and is owned by L'Oréal, which PETA lists as testing on animals where required by law (red on
  `animal-testing`). Both facts are shown; neither hides the other.
- PETA's three categories are kept apart (`activities` codes `cruelty-free`, `regulatory-change`, `tests`), and the
  app says which one applies: "tests only where required by law, works to replace them" is not the same as "does
  test".

## Sources checked, and their terms (2026-12-08)

| Source | What it is | Terms | Used |
|---|---|---|---|
| **Wikidata** (CC0) | No item for Leaping Bunny; no statement on any brand about animal testing or cruelty-free certification. `has quality` (P1552) = "cruelty free cosmetics" (Q48999366) on 1 item (NYX Professional Makeup). `has certification` (P10611) exists (e.g. 108 B Corporations) but is not used for this. | CC0 | No: nothing to use. Proposals: see below. |
| **Cruelty Free International** – Leaping Bunny [approved brands](https://www.crueltyfreeinternational.org/approved-brands/) | ~420 approved brands, one page each (`/approved-brands/listing/<brand>/`). Certifies brands after a supply-chain audit, renewed periodically. | "Copyright 2026 Cruelty Free International"; no open licence. | Sample of 3, by hand. |
| **PETA** – [cruelty-free list](https://crueltyfree.peta.org/) | Many companies, in three categories (cruelty-free, working for regulatory change, do test), one page each (`/company/<slug>/`). Based on a signed statement of assurance. Some entries name a former owner (e.g. "Neutrogena (Johnson & Johnson)", now Kenvue; "Wella (Coty)"). | PETA allows copying site content for personal, non-commercial use; anything else needs its authorization ([website policies](https://www.peta.org/about-peta/learn-about-peta/website-policies/)). No open licence. | Sample of 21, by hand. |
| **The Vegan Society** – Vegan Trademark | Registers products, not brands. | Not openly licensed. | No: product-level, and the trademark already appears as a label on Open Beauty Facts (`en:the-vegan-society`), which the `vegan` product criterion reads. |
| **Open Beauty Facts** (ODbL) | Labels (`labels_tags`) and ingredient analysis (`ingredients_analysis_tags`) of each product. | ODbL: a database derived from it must stay ODbL. | At run time only, on the scanned product (product criteria `vegan` and `cruelty-free-label`); nothing is copied into `data/`. Aggregating labels per brand would make an ODbL derived database: not done. |
| **LAV** – Humane Cosmetics Standard (Italy) | Italian operator of the same standard as Leaping Bunny (audited by ICEA). | Not checked yet. | No. Worth asking LAV, like the other two. |

Before each release, re-check the entries (approvals are withdrawn, companies change category) and remove or
update the ones that changed. To grow these lists beyond a sample, ask Cruelty Free International and PETA
whether their lists can be reused under CC BY-SA 4.0, as was done with BDS and NBIM.

## Upstream proposals (Wikidata)

- Create an item for the **Leaping Bunny** certification (by Cruelty Free International, Q2567186) and record it on
  approved brands with `has certification` (P10611), with a reference URL to the brand's page in the directory and
  `start time` when known. Then this criterion can read it from Wikidata (CC0) instead of a sample.
