# ARCHITECTUUR: definitieve HKH-zoekapplicatie

Technisch onderbouwd ontwerp, afgeleid uit de proeftuin (R1–R9) en de onafhankelijke eindtest (R10p).
Alle cijfers komen uit eigen metingen; waar ze optimistisch of dun zijn, staat dat erbij.

## 1. Eindtest: opzet

- **50 nieuwe vragen**, vooraf vastgelegd met bronnen en referentieantwoord (`bronmateriaal/eindtest-*.tsv`, niet in git): 10 feitelijk, 10 personen/locaties, 10 breed, 10 relaties, 5 onbeantwoordbaar, 5 tegenstrijdig. Opgesteld door aparte opstellers die alleen met SQL zochten, niet met de zoekcode, en de proefset en eerdere vragen vermeden.
- Zoektermen worden automatisch uit de vraag afgeleid (stopwoordfilter), niet met de hand gekozen.
- **Instellingen vooraf vastgelegd** in `zoekproeftuin.properties` en na het zien van de resultaten niet aangepast.
- Beperkingen: de referentiebronnen zijn per vraag een selectie (vooral bij BREED), dus Recall@10 is streng; 45 vragen met bronnen is weinig, verschillen van enkele honderdsten zijn ruis; sommige vragen kunnen goede bronnen hebben die niet in de lijst staan (Precision@10 onderschat dan).

## 2. Zoekstrategieën (19.985 records, 45 vragen met bronnen)

| Strategie | Recall@10 | nDCG@10 | Eerste goed | Gem. tijd | p95 |
|---|---:|---:|---:|---:|---:|
| Full-text | 0,34 | 0,29 | 0,22 | 150 ms | 385 ms |
| Vector (HNSW) | **0,61** | **0,66** | **0,78** | 46 ms | 53 ms |
| Hybrid + fuzzy (termen < 1000 docs) | 0,60 | 0,62 | 0,67 | 1280 ms | 2485 ms |
| Hybrid, selectieve fuzzy | 0,55 | 0,56 | 0,60 | 326 ms | 1122 ms |
| Hybrid selectief + graph | 0,55 | 0,55 | 0,58 | 289 ms | 952 ms |

Per type (Recall@10, vector / hybrid+fuzzy / hybrid+graph): FEIT 0,67 / 0,70 / 0,57; PERSOON_LOCATIE 0,45 / 0,42 / 0,39; BREED 0,31 / 0,33 / 0,30; RELATIE 0,88 / 0,83 / 0,80; TEGENSTRIJDIG 0,93 / 0,87 / 0,87.

**Wat dit betekent**
- Op onafhankelijke vragen is **vector (bge-m3 + HNSW) de beste en snelste basis**. De hybride aanpak levert op feitvragen met zeldzame namen iets extra (fuzzy 0,70 vs 0,67) maar verlaagt de rangorde (eerste-goed 0,67 vs 0,78) en is 25× trager. Dat spreekt mijn eerdere proefsetmeting tegen (hybrid 0,689 vs vector 0,623 op 53 vragen waarop ik had afgesteld): die was optimistisch.
- **De graph voegt in deze test niets toe** (0,55 = 0,55). Dekking: 104 geanalyseerde artikelen van 19.985 (0,5 %). Bij RELATIE-vragen met een bron in de graph (5 vragen) was de graph-score gelijk aan zonder graph. Over de waarde van de graph op een volledig gebouwde graph zegt deze test dus niets.
- Full-text is alleen nuttig als aanvulling (exacte namen/nummers), niet als hoofdroute.
- Latentie (selectieve hybrid, parallel): eerste zoekresultaat 34 ms (p95 52 ms), eerste onderbouwd feit 62 ms maar bij slechts 34 % van de vragen, alles 230 ms (p95 951 ms).

**Gekozen techniek**: vector (HNSW) als primaire route, full-text en fuzzy parallel als aanvulling die later in de stream binnenkomt (niet blokkerend), RRF-samenvoeging, graph alleen voor relatie- en padvragen. Het hybride gewicht moet opnieuw worden afgesteld op een deel van de eindtest en getoetst op de rest (nu niet gedaan: de instellingen waren vooraf vastgelegd).

## 3. Antwoordmodellen (zelfde top-5 bronnen, zelfde prompt, 50 vragen)

Beoordeling door een vierde model (Sonnet 5.6) tegen het referentieantwoord; deterministische controle van bronverwijzingen en letterlijk bewijs.

| Model | Antwoord geldig | Juistheid (0–2) | Volledigheid (0–2) | Gem. tijd | p95 | Kosten/vraag |
|---|---:|---:|---:|---:|---:|---:|
| Haiku 5.5 | 94 % | 1,33 | 1,20 | 4,3 s | 7,3 s | $0,0007 |
| Gemini 3 Flash | 98 % | 1,38 | 1,18 | 2,4 s | 4,2 s | $0,0016 |
| Opus 5.6 | 98 % | **1,49** | **1,27** | 4,8 s | 10,1 s | $0,0215 |

- Alleen bij vragen waarvan een gezochte bron werd aangeboden (39): 1,49 / 1,54 / 1,67. Bij 6 van de 45 vragen met bronnen zat geen enkele gezochte bron in de aangeboden top 5 (FEIT 3, de rest 1 per type); daar kan geen model goed antwoorden. De overige 39 scoren ook maar 1,5–1,7 van 2: de gedeeltelijke bronnendekking (Recall@10 ≈ 0,6) en het strenge referentieantwoord begrenzen het resultaat.
- Onbeantwoordbaar: alle drie weigeren 5/5 (INSUFFICIENT_EVIDENCE). Tegenstrijdig: slechts 2/5 melden de tegenspraak expliciet, hoewel de inhoud vaak wel juist was (1,6–1,8).
- Opus is 13–30× duurder voor ~0,1–0,15 punt juistheid; het verschil is bij 50 vragen klein.
- Budget: alle betaalde aanroepen samen $2,51 van het maximum $10 (antwoorden en beoordeling $1,74, broncontrole $0,76).

**Modelkeuze per taak**: antwoord standaard met Gemini 3 Flash of Haiku 5.5 (goedkoop, snel); Opus alleen bij escalatie (vraag met conflicterende of weinig bronnen, of gebruiker kiest "grondig"). Beoordeling/evaluatie: sterk model, andere dan de antwoorder. Embeddings en whisper lokaal.

## 4. Broncontrole (85 beweringen: 43 juist, 42 bewust fout)

Foute beweringen zijn deterministisch gemaakt: jaartal veranderd (24) of eigennaam vervangen (18). De controleur krijgt de bewering en de gouden bronnen.

| | Haiku 5.5 | Opus 5.6 |
|---|---:|---:|
| Fouten ontdekt | 42/42 (100 %) | 42/42 (100 %) |
| Juiste beweringen onterecht afgekeurd | 16/43 (37 %) | 13/43 (30 %) |
| Correctie bij ontdekte fout goed | 29 van 38 | 29 van 37 |
| Nieuwe fout in correctie (bij foute bewering) | 9 | 8 |
| Correcties van onterecht afgekeurde juiste beweringen die een juiste waarde wijzigen | 9 van 14 | 7 van 8 |
| Kosten per 1000 beweringen | $0,40 | $8,57 |

- Het ontdekken is makkelijk (de mutaties zijn grof: één jaartal of naam); een subtielere test (bijvoorbeeld ontbrekende nuance, verkeerde relatie) is nog niet gedaan.
- Het grote probleem is het **te strenge afkeuren van juiste beweringen** (30–37 %). Een deel komt doordat een referentiezin meer feiten bevat dan de (maximaal 4) bronnen letterlijk dragen en doordat bronnen elkaar deels tegenspreken; dat is een testbeperking en geen meting van het model alleen, maar het betekent dat live automatisch corrigeren niet verantwoord is.
- **Ontwerpkeuze**: Haiku als controleur (even goed, ~20× goedkoper), alleen markeren en nooit stil corrigeren: een voorgestelde correctie wordt als suggestie met bron getoond. Een onzekere afkeuring ("niet gevonden") is een waarschuwing, geen verwijdering.

## 5. Architectuur van de interactieve zoekervaring

```mermaid
flowchart TD
  U[Bezoeker] -->|vraag| API[Zoek-API met event-stream SSE]
  API --> R[QueryRouter: regels + vraagtype]
  R --> P{parallel starten}
  P --> V[Vector HNSW ~46 ms]
  P --> F[Full-text ~150 ms]
  P --> Z[Fuzzy trigram ~300 ms+]
  P --> G[Graph: feiten en paden]
  V --> M[RRF-samenvoeging]
  F --> M
  Z --> M
  M -->|event: resultaten| U
  G -->|event: feit met bewijs| U
  M --> C[Context: top-5 bronnen met periode en aliassen]
  C --> L[Antwoordmodel streamt]
  L -->|event: antwoordtekst| U
  L --> K[Broncontrole per bewering: letterlijk bewijs + Haiku]
  K -->|event: claim OK / waarschuwing + suggestie| U
  G --> N[Interactieve kennisgraaf + padzoeker]
  N -->|event: knopen, relaties| U
  CACHE[(Cache: embedding, resultaat, indexversie)] -.-> V
  DB[(PostgreSQL: documents, FTS, pgvector, graph-tabellen)] --- V & F & Z & G
```

**Eventtypes** (volgorde = tijd tot eerste waarde): `results.first` (vector, <100 ms), `results.update` (fuzzy/FTS erbij, herordend), `fact` (graph, met `evidence`), `answer.delta`, `claim.checked` (`supported` | `warning` + `suggestion` + `sourceId`), `graph.nodes`, `graph.path`, `done`, `error`. Elk event draagt `queryId`, `sourceIds` en een `certainty` (zeker/waarschijnlijk/onzeker).

**Bewijsverwijzingen**: elke bewering, feit en relatie heeft `documentId` + letterlijk citaat + positie; de UI toont het citaat bij hover.

## 6. Datamodel en ontologie

Uit R8p (werkend in `graaf`-schema): `entities` (id, type, canonieke naam, certainty), `aliases` (naam, spellingsvariant, bron), `relations` (van, naar, type, `validFrom`, `validUntil`, certainty), `relation_evidence` (relatie, document, citaat), `entity_mentions` (entiteit, document, positie), `candidate_links` (voorgestelde koppelingen met score, wachtend op beoordeling).
- Entiteittypen: PERSOON, LOCATIE, ORGANISATIE, GEBOUW/OBJECT, GEBEURTENIS (ontologie in `src/main/resources/ontologie/*.tsv`, configuratie en geen code).
- Historische perioden als vaste intervallen (bijv. Gouden Eeuw, bezetting) voor filter en `validFrom/validUntil`; datums met onzekerheid (circa, vóór, tussen).
- Aliassen en spellingen (Veldhuis/Veldhuijs, Schoehuijs/Schoehuis) in `aliases`; koppeling aan een entiteit pas na hoge score of beoordeling.
- Meetbare toestand nu: 888 entiteiten, 669 relaties uit 104 artikelen; 27 % ONBEKEND en 21 % OVERIG als type; slechts 13 entiteiten komen in >1 document voor. Entiteitsresolutie is op echte data nog **niet gevalideerd** (geen gouden koppelingen).

## 7. Kostenraming volledig archief (19.985 records)

| Onderdeel | Raming |
|---|---|
| Embeddings (bge-m3 lokaal) | $0, reeds gedaan |
| Graph-extractie, goedkope route (variant C) | ≈ $3,75 eenmalig |
| Graph-extractie, sterke route (variant D) | ≈ $230 eenmalig |
| Graph-extractie lokaal (variant A) | $0, ≈ 106 uur rekentijd |
| Graph-opbouw/opslag | ≈ 38 minuten bij 104 docs; kwadratische groei van fuzzy-koppeling vraagt kandidaatreductie voor 20k docs |
| Antwoord per vraag | Flash $0,0016 · Haiku $0,0007 · Opus $0,0215 |
| Broncontrole per antwoord (±4 beweringen) | Haiku ≈ $0,002 · Opus ≈ $0,034 |
| 1000 vragen/maand, Flash + Haiku-controle | ≈ $4 |

## 8. Open onderzoeksvragen

1. Retrieval verbeteren (6 van 45 vragen misten alle gezochte bronnen in de top 5, en Recall@10 is maar ≈ 0,6): query-herschrijving, reranker (er is `start-reranker.sh`), meer bronnen voor BREED-vragen, hybridegewichten afstellen op een aparte ontwikkelset.
2. Waarom helpt de graph niet? Eerst een graph over (een groot deel van) het archief bouwen en dan opnieuw toetsen; de 104-artikelgraph is te klein.
3. Entiteitsresolutie valideren met een gouden set koppelingen; verlagen van 27 % ONBEKEND.
4. Tegenspraak herkennen en tonen: nu 2/5. Promptverbetering of aparte conflictstap.
5. Broncontrole: lagere valse-alarmen (30–37 %) en subtielere fouttypen; menselijke beoordeling van een steekproef.
6. Betrouwbaarheid van de referentiebronnen: onvolledig, soms tegenstrijdige records; menselijke herijking door HKH-vrijwilligers.
7. Privacy/auteursrecht: welke teksten mogen naar externe modellen (in deze test: eenmalige toestemming); bij livegang lokale modellen of overeenkomst nodig.

## 9. Gefaseerd implementatieplan voor HKH

1. **Fase 1 (zoeken)**: vector HNSW + full-text, API met streaming, cache, evaluatie op de eindtest als regressietest. Doel: Recall@10 ≥ 0,61, p95 < 100 ms eerste resultaat.
2. **Fase 2 (antwoorden)**: RAG met Flash/Haiku, validatie van bronnen en letterlijk bewijs, weigeren bij onvoldoende bewijs (5/5 gehaald), tegenspraakdetectie verbeteren.
3. **Fase 3 (broncontrole)**: Haiku-controle als waarschuwing in de UI; geen automatische correcties.
4. **Fase 4 (graph)**: extractie variant C over het archief, resolutie met beoordelingsscherm voor vrijwilligers, daarna pas interactieve graph en padzoeker.
5. **Fase 5 (afstellen)**: reranker, hybridegewichten op ontwikkelset, opnieuw meten op een nieuwe, ongebruikte testset.

Elke fase heeft een meetpunt uit deze eindtest; een fase gaat pas live als de bijbehorende cijfers gehaald zijn.
