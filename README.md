# Mijn AI-leerroute

[Lees mijn voortgang en technische aantekeningen](https://robbertvdzon.github.io/my-ai-engineering-journey/) · [Volg de cursus](https://robbertvdzon.github.io/ai-engineering-course/)

Ik leg per opdracht de ontwerpkeuze, test, uitkomst en beperkingen vast zodra ik deze zelf heb onderzocht. Duinlijn is fictief.

[Voortgang per module en les](https://robbertvdzon.github.io/my-ai-engineering-journey/voortgang.html) · [Projecten en opdrachten](https://robbertvdzon.github.io/my-ai-engineering-journey/projecten.html) · [Technische aantekeningen](https://robbertvdzon.github.io/my-ai-engineering-journey/aantekeningen.html)

## Module 1 · Tik-Tak in Kotlin

Het raamwerk voor K1p staat in [Main.kt](module-1/tik-tak/src/main/kotlin/nl/robbertvdzon/llm/Main.kt). Bouw vanaf de root met Maven en JDK 21 of hoger.

```sh
mvn verify
```

Voer de oefening na het invullen van de drie TODO's uit vanaf de root.

```sh
mvn -pl module-1/tik-tak compile exec:java
```

## Module 3 · HKH-zoekproeftuin

Module 3 is afgerond. [Architectuur en eindresultaten](module-3/hkh-zoekproeftuin/ARCHITECTUUR.md) · [Overdracht voor de zelfstandige vervolg-POC](module-3/hkh-zoekproeftuin/POC-OVERDRACHT.md).

Een zelfstandige Kotlin-proeftuin om zoektechnieken op dezelfde vragen en bronnen te vergelijken. Start eerst de lokale database (Docker, alleen bereikbaar vanaf deze computer).

```sh
sh module-3/hkh-zoekproeftuin/start-database.sh
```

Vergelijk de zoekmachines op de vijf referentievragen (Recall@3 en Precision@3).

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java
```

Draai de grensgevallen van R2p (stemming, 12 tegenover 12A, afgebroken woorden, Oostrum/Oostrom).

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.ExperimentMainKt
```

Vectorzoeken (R3p) gebruikt een lokale Ollama met `bge-m3` (`ollama pull bge-m3`); het model staat in `zoekproeftuin.properties` en is te wisselen met `ZOEK_EMBEDDING_MODEL`. De vergelijking op fictieve data (Main, hierboven) bevat nu ook `pgvector`.

Vergelijk op de echte data: 100 vaste records per collectie (700) uit `module-3/hkh-zoekproeftuin/bronmateriaal/` (bestanden en `referentievragen.tsv` staan alleen lokaal, niet in git).

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.EchteDataMainKt
```

Zelf vragen stellen: de tien beste resultaten van alle drie de zoekmachines, met titel, beschrijving, bronnummer en score. Eigen zoektermen voor trefwoorden en PostgreSQL kan met `vraag | term een; term twee`.

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.ZoekenMainKt
```

Chunking vergelijken (R4p): vectorzoeken op hele documenten (A) en op fragmenten van 100 en 400 woorden. De varianten staan in `zoekproeftuin.properties`. Voor het volledige archief: zet `ZOEK_SELECTIE_PER_COLLECTIE=alle` en `ZOEK_BRON_SCHEMA=volledig` ervoor.

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.ChunkingMainKt
```

Hybrid search en reranking vergelijken (R5p): FTS, fuzzy en vectorzoeken apart, vier RRF-varianten (gewichten en RRF-constante in `zoekproeftuin.properties`) en een reranker op de beste variant. Recall@3/10/50/alle, Precision@3/10/50 en zoektijd. Voor de reranker eerst `module-3/hkh-zoekproeftuin/start-reranker.sh` starten (lokale llama-server met bge-reranker-v2-m3; het modelbestand staat buiten de repository, zie het script). De interactieve CLI (`ZoekenMainKt`) toont daarna ook de hybride lijst met de positie per zoekmachine, de lijst na reranking en met `#<nummer>` de brontekst. Voor het volledige archief: `ZOEK_SELECTIE_PER_COLLECTIE=alle` en `ZOEK_BRON_SCHEMA=volledig`.

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.HybridMainKt
```

RAG (R6p): een taalmodel beantwoordt een vraag op de beste 10 bronnen van hybrid search (variant B), als JSON met status (`ANSWERED`, `CONFLICTING`, `INSUFFICIENT_EVIDENCE`) en beweringen met bron en letterlijk bewijs. Kotlin controleert de JSON, de bron-ID's en of het bewijs letterlijk in de bron staat; afgekeurde antwoorden worden apart gemeld. Model, aantal bronnen en afkapping staan in `zoekproeftuin.properties` (`llm.*`, `rag.*`; model te wisselen met `ZOEK_LLM_MODEL`). De API-sleutel zet je zelf in `OPENROUTER_TOKEN` (of `OPENROUTER_API_KEY`) en staat nergens in een bestand. **De brontekst gaat dan naar OpenRouter.**

```sh
# Controle van de validatie zonder netwerk (nep-model)
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.RagSelfCheckMainKt
# Vijf fictieve en tien HKH-vragen met een echt model (vraagt eerst bevestiging voor de echte data)
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.RagMainKt
```

In de interactieve CLI (`ZoekenMainKt`) beantwoordt `/rag <vraag>` een vraag met RAG.

Samenvattingen en feitextractie (R7p): een taalmodel maakt van een artikel een samenvatting, samenvattingen per onderwerp en feiten met letterlijk bewijs (`DocumentAnalysisService`, prompts in het Nederlands, promptversie in `zoekproeftuin.properties`). Kotlin keurt een feit af als het bewijs niet letterlijk in het artikel staat, als het jaar niet in het bewijs staat of als onderwerp of relatie ontbreekt. Een analyse wordt per document, model, promptversie en modus (één aanroep of drie afzonderlijke) bewaard met inhoudshash, tokens en kosten en daarna hergebruikt. De proefset (100 artikelen van vijf soorten plus de vier fictieve controleartikelen) staat in `bronmateriaal/proefset.txt`; de vragen en handgemaakte gouden feiten staan in dezelfde (niet ingecheckte) map. De vier modelvarianten (`analyse.variant.A..D`: klein lokaal model via Ollama en drie OpenRouter-modellen) en de embedding-aanbieder (`embedding.provider`: `ollama` of `openrouter`) staan in `zoekproeftuin.properties`. **Bij de OpenRouter-varianten gaat de brontekst naar OpenRouter.**

```sh
# 1. De proefset samenstellen
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.ProefsetMainKt
# 2. Modellen vergelijken (ZOEK_ANALYSE_VARIANTEN=A,B,C,D  ZOEK_ANALYSE_AANTAL=20|alle  ZOEK_ANALYSE_MODUS=COMBINED|SEPARATE)
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.AnalyseBenchmarkMainKt
# 3. Recall van de feiten op handgemaakte gouden feiten
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.GoudenFeitenMainKt
# 4. Vier representaties embedden en vergelijken met exacte en brede vragen
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.RepresentatieMainKt
# 5. Kostenraming voor alle records
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.KostenramingMainKt
```

Gemeten op de proefset (104 artikelen, gemiddeld 82 woorden; het hele archief heeft mediaan 32 woorden):

| Model | Geldig aandeel feiten | Recall gouden feiten (25) | Tijd/artikel | Kosten/1.000 | Raming alle 19.985 records |
|---|---:|---:|---:|---:|---:|
| A qwen3.5 9B lokaal | 94% (20 art.) | 88% | 25,7 s | lokaal | $0, circa 106 uur |
| B gemma-3-12b | 75% (20 art.), 5 van 20 mislukt | 90% (7 van 9 art.) | 5,3 s | $0,19 | $2,2 |
| C mistral-small-3.2 | 92% | 88% | 17,4 s | $0,24 | $3,8 |
| D claude-sonnet-5.6 | 100% | 100% | 7,1 s | $14,6 | $230 |

Een aparte aanroep per onderdeel (drie in plaats van één) gaf bij C 96% geldig en 19% hogere kosten ($0,29 per 1.000), bij D 100% en $17,9 per 1.000: niet de moeite waard. Zoeken op de proefset (104 artikelen, 27 exacte en 9 brede vragen, vectorzoeken met bge-m3 behalve de eerste regel): voor exacte vragen halen samenvatting en feiten Recall@10 0,87–0,94, gelijk aan of net onder de originele tekst (0,94); voor brede vragen blijft de originele tekst (0,59) of de samenvatting (0,56–0,64) het best en zijn feiten duidelijk slechter (0,31–0,39). De extra AI-verwerking levert in deze proef dus geen betere vindbaarheid op voor het vectorzoeken; de waarde zit vooral in de gestructureerde feiten met bewijs. Beperkingen: kleine pool (104 artikelen, dus Recall@10 is makkelijk), 25 gouden feiten in 9 artikelen en 36 vragen, en geen handmatige precision-steekproef over alle modellen.

Knowledge graph (R8p): uit de 104 analyses van R7p (variant D) bouwt `GraphBuilder` zonder modelaanroepen een graph in PostgreSQL (schema `graaf`): `entity_types`, `relation_types`, `entities`, `entity_aliases`, `relations`, `relation_evidence`, `entity_mentions` en `entity_candidate_links`. De ontologie staat in resourcebestanden (`ontologie/*.tsv`: entiteittypen en relatietypen met hiërarchie, patronen, domein/bereik, functioneel, toestand, bevestigend; plus bekende locaties) en is uit te breiden zonder code. Entity resolution (`RuleBasedEntityResolver`): bekende locaties en eigennamen van plaatsen, straten en gebouwen worden samengevoegd; personen met dezelfde naam in verschillende artikelen blijven aparte entiteiten, tenzij een bevestigend kenmerk (bijvoorbeeld beroep of geboortedatum) overeenkomt en niets tegenspreekt; twijfelgevallen en afwijkende spellingen (pg_trgm) worden als kandidaatkoppeling bewaard voor beoordeling. Tegenstrijdige jaren blijven beide bewaard met hun bron. `KnowledgeGraphService` heeft `findEntities`, `findRelations`, `findEvidence`, `findRelatedEntities` (niveau-voor-niveau, hubs worden getoond maar niet verder gevolgd), `findPath` en `findContradictions`.

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.OntologieMainKt      # 1. ontologie-inventaris
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.GraafBouwenMainKt    # 2-3. graph bouwen
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.GraafTestMainKt      # 6. testcases en zoektijden (schema graaftest)
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.GraafZoekMainKt      # 5. graph + hybrid search vergelijken
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.GraafKostenMainKt    # 7. kostenraming voor het hele archief
```

Gebouwd uit de 104 analyses: 888 entiteiten, 669 relaties met 676 bewijsstukken, 13 entiteiten die in meer dan één artikel voorkomen, 21 open en 7 fuzzy kandidaatkoppelingen. Bouwen duurt 0,1 s, opslaan 0,2 s. De zes testcases (meerdere bronnen voor één feit, twee personen met dezelfde naam, alternatieve namen, tegenstrijdige jaren, relaties volgen over meerdere entiteiten, feiten met bronverwijzing) slagen op een synthetische fixture; op de echte data is er maar één geval van elk haalbaar en zijn er geen tegenstrijdige jaren. Zoektijden (mediaan van 30): entiteit zoeken 5 ms, relaties of bewijs 0,5 ms, buren op niveau 1–3 2 ms, pad 1,4 ms, tegenstrijdigheden 3 ms.

Graph en hybrid search (proefset van 104 artikelen, 16 graph-vragen met gouden bronnen uit de ruwe tekst; controle op 36 bestaande vragen):

| Zoekmachine | Graph-vragen R@1 | R@3 | R@5 | P@1 | Controle R@1 | R@3 | P@1 | Zoektijd |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| Hybrid C (R5p) | 0,36 | 0,80 | 0,94 | 0,88 | 0,77 | 0,88 | 0,89 | 45–53 ms |
| + alternatieve namen | 0,36 | 0,80 | 0,94 | 0,88 | 0,77 | 0,87 | 0,89 | 68–73 ms |
| + graph | 0,45 | 0,84 | 0,94 | 1,00 | 0,70 | 0,85 | 0,83 | 43–50 ms |
| Alleen graph (2 resultaten gemiddeld) | 0,45 | 0,78 | 0,78 | 1,00 | 0,30 | 0,34 | 0,31 | 13–21 ms |

De graph helpt bij vragen met een persoon of object dat in meerdere artikelen voorkomt (Izaak Jan Kranendonk: bronnen op plaats 1 en 2 in plaats van 3 en 2) en is precies (P@3 0,98 alleen graph), maar vindt weinig (R@10 0,78). Bij algemene vragen schaadt hij: op de controlevragen zakt R@1 van 0,77 naar 0,70, doordat een gekoppelde entiteit het juiste artikel naar plaats 2 schuift. Het zoeken met alternatieve namen voegde in deze pool niets toe. Een eerste, ruimere herkenning van namen in vragen deed duidelijk meer kwaad (R@1 0,52 op de controlevragen); de huidige herkenning is bewust streng (hoofdletter, geen plaatsnamen, achternaam alleen bij personen). De graph is zo goed als de extractie: 27% van de entiteiten is `ONBEKEND`, 21% van de relaties `OVERIG`, en met 104 artikelen is de graph dun verbonden. Of de graph in het hele archief meer oplevert, is hier niet te meten.

Kostenraming voor 19.985 records (`GraafKostenMain`): het hergebruiken van de analyses uit R7p is de enige post met echte kosten ($3,75 met C, $230 met D, lokaal A $0 maar circa 106 uur). De graph bouwen met regels kost geen modelaanroepen: bouwen circa 37 s, opslaan circa 38 minuten (de fuzzy naamvergelijking groeit met macht 2,2, dus begrenzen per type en beginletters), 0,2 GB. Optionele modelstappen, niet uitgevoerd: open kandidaatkoppelingen beoordelen circa $0,12 (C) tot $3,82 (D), onbekende namen indelen $0,42 tot $13,76 en overige relatieteksten indelen $0,15 tot $4,97. Aanbevolen ontwerp: een gesloten lijst relatietypen in de extractieprompt, per analyse een kandidaatlimiet bij veelvoorkomende achternamen, en herbouwen per bronverzameling.

Snelheid en zoekroutes (R9p), op het hele archief (schema `volledig`, 19.985 records) met de 53 vragen uit R5p–R8p waarvan alle gouden bronnen in het archief staan (de vier fictieve controleartikelen zijn weggelaten). Geen modelaanroepen; alle tijden zijn zonder taalmodel.

```sh
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.HnswMainKt              # 1. HNSW bouwen en vergelijken met exact
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.FuzzyMainKt             # 2. fuzzy search met EXPLAIN ANALYZE
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.RouterMainKt            # 3. QueryRouter en pad zoeken
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.ParallelMainKt          # 4. parallel zoeken en de vier tijden
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.CacheMainKt             # 5. caching en de test op verouderde resultaten
mvn -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.SnelheidBenchmarkMainKt # 6. vergelijkingstabel
```

**HNSW** (index op `embedding::vector(1024)`, m=16, ef_construction=64): bouwen duurt 11,5 s, de index is 151 MB naast 108 MB aan vectoren. PostgreSQL gebruikt hem alleen als de query dezelfde uitdrukking bevat (`EXPLAIN ANALYZE`: Seq Scan 63 ms tegen Index Scan 7,5 ms). Overlap met exact is gemeten over 341 vraagvectoren (53 vragen plus 300 documentvectoren), Recall op de 53 vragen:

| Zoekmethode | Zoektijd (database) | Overlap@10 | Overlap@50 | Recall@10 | Recall@50 |
|---|---:|---:|---:|---:|---:|
| Exact | 124,6 ms | 100% | 100% | 0,623 | 0,694 |
| HNSW ef_search=10 | 2,3 ms | 90,9% | 21,2% | 0,412 | 0,412 |
| HNSW ef_search=50 | 3,8 ms | 95,5% | 94,1% | 0,591 | 0,659 |
| HNSW ef_search=100 | 4,5 ms | 97,0% | 96,8% | 0,610 | 0,678 |
| HNSW ef_search=200 | 5,5 ms | 98,4% | 98,5% | 0,623 | 0,697 |

ef_search moet minstens zo groot zijn als het aantal gevraagde resultaten (50), anders geeft de index er minder terug. Gekozen: 100, voor een kleine kwaliteitsverlies (Recall@10 0,610 tegen 0,623) en 28 keer zo snel. Het embedden van de vraag (Ollama) komt er circa 20–27 ms bij.

**Fuzzy search**: het origineel zet `term <% search_text` in een `CASE` in de SELECT-lijst, waardoor PostgreSQL de gelijkenis voor elk document uitrekent (Seq Scan, 922 ms voor één term). In `IndexedTrigramSearchEngine` staat de voorwaarde in een `WHERE` binnen een lateral join, en kapt de top 50 af vóór de brontekst wordt opgehaald: dan gebruikt PostgreSQL de GIN-trigramindex (Bitmap Index Scan, 14,7 ms voor dezelfde term). Termen die in meer dan 1.000 documenten voorkomen ("Heemskerk", "kerk") worden overgeslagen, want daar scant PostgreSQL terecht alles (1,5 s per term) en full-text search vindt ze al.

| Fuzzy search (53 vragen) | Gem. tijd | p95 | Recall@10 | Recall@50 | Zelfde top 50 als origineel |
|---|---:|---:|---:|---:|---:|
| Origineel | 2.386 ms | 3.808 ms | 0,667 | 0,773 | – |
| Met trigramindex | 292 ms | 853 ms | 0,667 | 0,773 | 53 van 53 |
| Idem, zonder niet-selectieve termen | 239 ms | 650 ms | 0,671 | 0,770 | 46 van 53 |

De overgebleven trage vragen bevatten algemene woorden onder de grens ("kerk", "kapel", "pastoor": 1,5 s); fuzzy blijft daardoor de langzaamste bron.

**QueryRouter** (`RuleBasedQueryRouter`, regels in `router.*` in de properties): twee namen plus "verbonden" of "tussen … en" geeft `GRAPH_PATH`; foto's, documenten of een adres geeft `HYBRID`; een feitvraag (wanneer, wie, waar, …) over een benoemde entiteit geeft `GRAPH_FACT`; een brede vraag zonder eigennaam geeft `HYBRID_RAG`; anders `HYBRID`. Een graph-route zonder feiten valt terug op hybrid. Van de 53 vragen gingen 21 naar `GRAPH_FACT` (4 vielen terug), 23 naar `HYBRID`, 9 naar `HYBRID_RAG`.

| Route (53 vragen) | Vragen | Recall@10 router | Recall@10 altijd hybrid | Eerste goed router | Eerste goed hybrid | Tijd router | Tijd hybrid |
|---|---:|---:|---:|---:|---:|---:|---:|
| GRAPH_FACT | 21 | 0,76 | 0,81 | 0,76 | 0,62 | 119 ms | 243 ms |
| HYBRID | 23 | 0,73 | 0,73 | 0,48 | 0,48 | 177 ms | 178 ms |
| HYBRID_RAG | 9 | 0,31 | 0,31 | 0,33 | 0,33 | 415 ms | 416 ms |

Pad zoeken werkt (J. Veld → Bakkerij De Molen → Kade 12, 67 ms), maar de graph bevat 104 artikelen en de naamherkenning is streng: bij drie van vier verbindingsvragen werd maar één van de twee namen gekoppeld ("familie Koedijk" en "advocatenkantoor Mellema" beginnen met een kleine letter) en bij twee bestaat geen pad. Die vallen terug op hybrid. De route `HYBRID_RAG` levert alleen de bronnen; het antwoord schrijven (1,2–18 s) valt buiten deze meting.

**Parallel zoeken** (`ParallelProgressiveSearch`, zelfde bronnen na elkaar tegenover tegelijk, 53 vragen × 3):

| Uitvoering | Eerste zoekresultaat | Eerste onderbouwd feit | Alle zoekresultaten | Totale responstijd | p95 |
|---|---:|---:|---:|---:|---:|
| Na elkaar | 7,6 ms | 224 ms (bij 57% van de vragen) | 316 ms | 316 ms | 736 ms |
| Tegelijk | 6,4 ms | 25 ms (bij 57% van de vragen) | 245 ms | 245 ms | 653 ms |

Per bron (tegelijk): full-text 8,7 ms, graph 23 ms, vector 41 ms, fuzzy 242 ms. Het eerste resultaat komt bijna altijd van full-text (52 van 53 vragen). Parallel scheelt 70 ms omdat fuzzy alles domineert; het eerste onderbouwde feit staat na na elkaar pas na 224 ms omdat de graph als laatste aan de beurt is, tegelijk na 25 ms.

**Caching** (`CachingEmbeddingService`, `CachingSearchEngine`, `PostgresIndexVersionProvider`): een nieuwe vraag kost 27 ms voor de embedding en 246 ms voor het zoeken; dezelfde vraag opnieuw 0,04 ms en 0,008 ms. De cachesleutel van zoekresultaten bevat zoekmachine, vraag, zoektermen en een vingerafdruk van de index (aantal documenten plus hashes van tekst en vectoren; 21 ms te berekenen op het hele archief, daarom hooguit elke seconde). Test in een tijdelijk schema: een woord dat in een document wordt toegevoegd, wordt na het herbouwen van de index direct gevonden (1 resultaat), terwijl een cache zonder vingerafdruk nog het oude, lege resultaat geeft. Een wijziging wordt hooguit `cache.index.ttl.ms` later opgemerkt.

**Vergelijking op het hele archief** (53 vragen):

| Variant | Recall@10 | Precision@10 | Eerste is goed | Gem. tijd | p95 |
|---|---:|---:|---:|---:|---:|
| Exact vectorzoeken | 0,623 | 0,083 | 0,51 | 165 ms | 176 ms |
| HNSW vectorzoeken | 0,610 | 0,083 | 0,49 | 38 ms | 55 ms |
| Hybrid origineel (exact vector, fuzzy zonder index) | 0,689 | 0,094 | 0,51 | 2.410 ms | 3.860 ms |
| Hybrid geoptimaliseerd (HNSW, fuzzy met index) | 0,689 | 0,094 | 0,51 | 245 ms | 661 ms |
| Hybrid geoptimaliseerd + graph | 0,732 | 0,106 | 0,68 | 244 ms | 647 ms |
| Hybrid geoptimaliseerd + router | 0,668 | 0,100 | 0,57 | 195 ms | 660 ms |
| Hybrid geoptimaliseerd met cache | 0,689 | 0,094 | 0,51 | 73 ms* | 360 ms* |

\* Gemiddelde van drie rondes, de eerste koud; een treffer kost 0,008 ms.

Op de pool van 104 artikelen (47 vragen) is hybrid al zo goed als verzadigd (Recall@10 0,996); graph erbij verandert daar niets, de router is met 40 ms iets sneller maar met Recall@10 0,909 minder volledig, en alleen graph haalt 0,501.

**Onderzoeksvraag**: hybrid search is 10× sneller geworden (2,4 s naar 245 ms gemiddeld, bronnen en eerste feiten na enkele tot tientallen milliseconden), maar de kwaliteit wordt er niet door beter of slechter: Recall@10 0,69 en bij de helft van de vragen staat de eerste bron goed. Gemiddeld ligt het binnen enkele honderden milliseconden, het p95 (650 ms) niet, door de fuzzy search op algemene woorden. De graph helpt waar een vraag over een bekende entiteit gaat (eerste goed 0,51 naar 0,68 op het hele archief), maar dekt maar 104 artikelen. De router is sneller bij feitvragen (119 tegenover 243 ms) maar geeft een lagere recall (0,67 tegenover 0,69): hij hoort feiten te tonen met bronnen, niet de zoekresultaten te vervangen. Een volgende stap: fuzzy alleen als full-text en vector weinig opleveren, en de graph voor het hele archief bouwen.

### R10p · Eindopdracht: onafhankelijke eindtest en architectuur

Het ontwerp met onderbouwing staat in [ARCHITECTUUR.md](module-3/hkh-zoekproeftuin/ARCHITECTUUR.md). De 50 testvragen (`bronmateriaal/eindtest-*.tsv`, niet in git) hebben vooraf vastgelegde bronnen en referentieantwoorden; het kasboek met modelaanroepen (`eindtest-kasboek.jsonl`) staat ook in de genegeerde map, zodat een herhaalde run niets opnieuw betaalt.

```sh
mvn -o -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.EindtestZoekMainKt      # stap 2: zoekstrategieën
mvn -o -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.EindtestAntwoordMainKt  # stap 3: drie modellen (betaald, budget eindtest.budget.usd)
mvn -o -pl module-3/hkh-zoekproeftuin compile exec:java -Dmain.class=nl.robbertvdzon.hkh.zoek.EindtestControleMainKt  # stap 4: broncontrole
```

Belangrijkste uitkomsten (45 vragen met bronnen, 19.985 records): vector HNSW Recall@10 0,61 in 46 ms; hybrid met fuzzy 0,60 in 1,3 s; selectieve hybrid 0,55; graph voegt niets toe (dekking 104 artikelen); full-text 0,34. Antwoorden: Haiku 1,33, Gemini Flash 1,38, Opus 1,49 van 2 (kosten $0,0007 / $0,0016 / $0,0215 per vraag); alle drie weigeren onbeantwoordbare vragen 5/5. Broncontrole: 42/42 foute beweringen gevonden, maar 30–37 % van de juiste afgekeurd. Totale kosten $2,51 van het budget van $10. De eerdere proefsetcijfers (hybrid beter dan vector) waren optimistisch omdat ik erop had afgesteld.
