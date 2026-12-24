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
