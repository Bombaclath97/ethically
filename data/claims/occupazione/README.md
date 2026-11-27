# Claim "occupazione"

Fatti per il criterio [`occupazione`](../../criteria/occupazione.yaml): le imprese che compaiono nel
**database ONU (OHCHR) delle imprese coinvolte nelle attività elencate negli insediamenti israeliani**
nel Territorio palestinese occupato, Gerusalemme Est compresa (risoluzione del Consiglio per i diritti
umani 31/36).

| File | Edizione | Documento ONU | Imprese |
|---|---|---|---|
| `ohchr-2025.yaml` | 2025 | [A/HRC/60/19](https://www.un.org/unispal/wp-content/uploads/2025/09/a-hrc-60-19-aev.pdf), 26/09/2025 | 158 |

## Come sono fatti

I file sono **generati** da `importer ohchr-import --edition <anno>`: non si modificano a mano.

1. L'elenco viene dalla trascrizione su Wikipedia ["List of companies operating in West Bank settlements"](https://en.wikipedia.org/wiki/List_of_companies_operating_in_West_Bank_settlements),
   alla revisione indicata in testa al file. La trascrizione 2025 è stata verificata contro l'allegato I del rapporto ONU.
2. Ogni impresa viene collegata a Wikidata. Il campo `subject_match` dice come:
   - `qid-in-source`, `enwiki-link`, `hewiki-link`: dal collegamento presente nella fonte, sicuro;
   - `enwiki-link-uncertain`: la voce collegata ha un nome diverso (es. "Amot Investments" → Energix), **da rivedere**;
   - `name`: per nome, unico candidato, **da rivedere**;
   - `none`: non identificata (per lo più piccole imprese senza voce su Wikidata).
3. Il criterio si applica all'impresa e, per propagazione, a tutti i marchi che controlla.

Per correggere un collegamento: correggere il link su Wikipedia o l'elemento su Wikidata, poi rigenerare.

## Cosa *non* dicono questi dati

Secondo l'ONU l'elenco *"non costituisce un processo giudiziario o quasi-giudiziario di alcun tipo, né fornisce
una qualificazione giuridica delle attività elencate o del coinvolgimento delle imprese"* (A/HRC/60/19).
Riportiamo il fatto ("è nell'elenco ONU, per queste attività"), con la fonte.

## Edizione 2026

Il rapporto [A/HRC/63/20](https://www.ohchr.org/en/documents/thematic-reports/ahrc6320-database-all-business-enterprises-involved-activities-detailed)
(214 imprese secondo l'OHCHR) non è ancora trascritto per intero su Wikipedia: completarlo lì è il modo per averlo qui.

## Licenza

[CC BY-SA 4.0](../../LICENSE), come tutti i dati del progetto e come la trascrizione Wikipedia da cui derivano.
Attribuzione: contributori di Wikipedia, "List of companies operating in West Bank settlements" (revisione indicata
nel file); fonte originale: Alto Commissariato delle Nazioni Unite per i diritti umani (OHCHR).
