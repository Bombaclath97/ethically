# Contributing to Wikidata

Ethic Ally **does not keep a corrected copy** of who owns which company: the source is Wikidata.
If a fact is wrong or outdated, fix it **on Wikidata**: the fix helps everyone, and our snapshot picks
it up on the next run (`importer wikidata-snapshot --refresh`).

The **interpretation rules** instead (when a share means control, when P176 "manufacturer" counts as
ownership, ...) are this project's choices and live in the code:
`importer/src/main/kotlin/io/github/bombaclath97/ethically/importer/ownership/ControlRules.kt`.

And **political positions** (boycotts, assessments) never go to Wikidata: they live in our criteria and
claims. Wikidata only gets verifiable facts.

## Properties we use

| Property | Meaning | Where the statement lives |
|---|---|---|
| [P127](https://www.wikidata.org/wiki/Property:P127) | owned by | on the owned item |
| [P749](https://www.wikidata.org/wiki/Property:P749) | parent organization | on the controlled item |
| [P355](https://www.wikidata.org/wiki/Property:P355) | has subsidiary | on the **parent** |
| [P1716](https://www.wikidata.org/wiki/Property:P1716) | brand | on the **company** owning the brand |
| [P176](https://www.wikidata.org/wiki/Property:P176) | manufacturer | on the product/brand |
| [P452](https://www.wikidata.org/wiki/Property:P452) | industry | on the company (used by the `weapons` criterion) |
| [P1107](https://www.wikidata.org/wiki/Property:P1107) | proportion (qualifier) | share, **from 0 to 1** (0.287, not 28.7) |
| [P518](https://www.wikidata.org/wiki/Property:P518) | applies to part (qualifier) | territory a statement is limited to (e.g. United States) |

## Golden rules

1. **Don't erase history.** A former owner is not deleted: add the **end time** qualifier
   ([P582](https://www.wikidata.org/wiki/Property:P582)). A new owner gets a **start time**
   ([P580](https://www.wikidata.org/wiki/Property:P580)). If several values exist and only one is current,
   mark the current one with *preferred* rank.
2. **Every edit has a source**, as a reference on the statement:
   - [P854](https://www.wikidata.org/wiki/Property:P854) reference URL
   - [P813](https://www.wikidata.org/wiki/Property:P813) retrieved
   - [P1065](https://www.wikidata.org/wiki/Property:P1065) archive URL (Wayback Machine)
3. **Primary sources, not Wikipedia.** Press releases, company filings, newspaper articles. Wikipedia helps to
   *find* the source (look at its footnotes), not as a reference.
4. **When in doubt, discuss first.** If the fix is not obvious, write on the item's talk page before editing.
5. **By hand, a few at a time.** Single fixes: from your own account, with a clear edit summary
   (e.g. "Brand X: owner Y until 2016, ref. sale announcement"). Mass edits (hundreds of items) need a
   discussion in the [Project chat](https://www.wikidata.org/wiki/Wikidata:Project_chat) and, if automated, an
   [approved bot account](https://www.wikidata.org/wiki/Wikidata:Requests_for_permissions/Bot).

## Pitfalls we hit

- **Use QIDs, not labels**, in instructions: in the Italian interface "marchio" is
  [Q1668431](https://www.wikidata.org/wiki/Q1668431) *unregistered trademark*, while the brand class is
  [Q431289](https://www.wikidata.org/wiki/Q431289) ("marca").
- **Allowed qualifiers differ by property**: P1001 *applies to jurisdiction* is not allowed on P127; use P518.
- **Successor companies are often separate items** (e.g. a company renamed after a split): check that the statement
  goes on the right one.
- **Semi-protected items** can only be edited by autoconfirmed accounts (a few days old, some edits): otherwise
  ask on the item's talk page.

## Workflow

1. The coverage report (`importer wikidata-coverage`) or `importer verdict` shows a suspicious chain.
2. Check the fact against sources (at least one primary) and save an archive link.
3. Write down the proposal (item, statement, exact change, sources) and have someone else review it:
   a second pair of eyes before touching a common good.
4. After applying it, keep the link to the revision on Wikidata (item history).
5. On the next snapshot, the report must show the corrected chain.

## QuickStatements

To apply several approved fixes you can use [QuickStatements](https://quickstatements.toolforge.org/)
(log in with your Wikidata account). Format: `item|property|value|qualifier|value|S854|"url"|...`.
The URL form accepts `|` as separator; if the text box does not, replace each `|` with a TAB.
A line whose value already exists **adds** qualifiers and references to that statement instead of creating a
new one. Always check the preview before running.
