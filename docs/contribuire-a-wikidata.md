# Contribuire a Wikidata

chifinanzi **non tiene una copia corretta** della proprietà delle aziende: la fonte è Wikidata.
Se un dato è sbagliato o vecchio lo si corregge **su Wikidata**: la correzione serve a tutti
e il nostro snapshot la riceve al giro successivo (`importer wikidata-snapshot --refresh`).

Le **regole di interpretazione** invece (quando una quota vuol dire controllo, quando P176
"produttore" conta come proprietà, ...) sono scelte nostre e stanno nel codice:
`importer/src/main/kotlin/org/chifinanzi/importer/ownership/ControlRules.kt`.

E le **posizioni politiche** (boicottaggi, valutazioni) non vanno mai su Wikidata: stanno nel
nostro repository dei claim. Su Wikidata vanno solo fatti verificabili.

## Proprietà che usiamo

| Proprietà | Significato | Dove sta lo statement |
|---|---|---|
| [P127](https://www.wikidata.org/wiki/Property:P127) | posseduto da | sull'entità posseduta |
| [P749](https://www.wikidata.org/wiki/Property:P749) | organizzazione madre | sull'entità controllata |
| [P355](https://www.wikidata.org/wiki/Property:P355) | ha come controllata | sulla **madre** |
| [P1716](https://www.wikidata.org/wiki/Property:P1716) | marchio | sull'**azienda** che possiede il marchio |
| [P176](https://www.wikidata.org/wiki/Property:P176) | produttore | sul prodotto/marchio |
| [P1107](https://www.wikidata.org/wiki/Property:P1107) | proporzione (qualificatore) | quota, **da 0 a 1** (0.287, non 28.7) |

## Le regole d'oro

1. **Non cancellare la storia.** Un proprietario passato non si elimina: si aggiunge il
   qualificatore **data di fine** ([P582](https://www.wikidata.org/wiki/Property:P582)).
   Per un proprietario nuovo si aggiunge la **data di inizio** ([P580](https://www.wikidata.org/wiki/Property:P580)).
   Se ci sono più valori e uno solo è attuale, quello attuale si può marcare con rango *preferito*.
2. **Ogni modifica ha una fonte**, come riferimento dello statement:
   - [P854](https://www.wikidata.org/wiki/Property:P854) URL della fonte
   - [P813](https://www.wikidata.org/wiki/Property:P813) data di consultazione
   - [P1065](https://www.wikidata.org/wiki/Property:P1065) URL d'archivio (Wayback Machine)
3. **Fonti primarie, non Wikipedia.** Comunicati stampa, documenti societari, articoli di
   testate. Wikipedia è utile per *trovare* la fonte (guarda le sue note), non come riferimento.
4. **Nel dubbio, si discute prima.** Se la correzione non è ovvia, si scrive nella pagina di
   discussione dell'elemento (tab "Discussione") prima di modificare.
5. **Modifiche a mano, poche alla volta.** Correzioni singole: dal proprio account, con un
   oggetto della modifica chiaro (es. "Peroni: SABMiller owner until 2016, ref Asahi deal").
   Modifiche in massa (centinaia di elementi) richiedono una discussione nel
   [Project chat](https://www.wikidata.org/wiki/Wikidata:Project_chat) e, se automatizzate,
   un [account bot approvato](https://www.wikidata.org/wiki/Wikidata:Requests_for_permissions/Bot).

## Flusso di lavoro

1. Il report di copertura (`importer wikidata-coverage`) mostra una catena sospetta.
2. Si verifica il fatto su fonti (almeno una primaria) e si salva il link d'archivio.
3. Si annota la proposta (elemento, statement, modifica esatta, fonti) e la si fa rivedere da
   un'altra persona: un secondo paio d'occhi prima di toccare un bene comune.
4. Dopo l'applicazione si conserva il link alla revisione su Wikidata (cronologia dell'elemento).
5. Al prossimo snapshot, il report deve mostrare la catena corretta.

## QuickStatements

Per applicare più correzioni già approvate si può usare
[QuickStatements](https://quickstatements.toolforge.org/) (login con l'account Wikidata).
Ogni proposta pronta riporta le righe da incollare. Formato: `elemento|proprietà|valore|qualificatore|valore|S854|"url"|...`.
Le proposte usano `|` come separatore (formato accettato da QuickStatements nelle URL); se il
riquadro di testo non lo accetta, sostituire ogni `|` con un TAB.
Una riga con un valore già esistente **aggiunge** qualificatori e riferimenti a quello statement,
non ne crea uno nuovo. Controllare sempre l'anteprima prima di eseguire.
