# B5p · Noordzee-benchmark, 20 december 2026

Entrypoint: [Main.kt](src/main/kotlin/nl/robbertvdzon/proeftuin/Main.kt), met de benchmark in
[Benchmark.kt](src/main/kotlin/nl/robbertvdzon/proeftuin/Benchmark.kt).

```sh
mvn -q -pl module-2/proeftuin compile exec:java -Dexec.args="bench ontwikkel qwen3.5:9b-q4_K_M qwen3.5:9b-q8_0"
mvn -q -pl module-2/proeftuin compile exec:java -Dexec.args="bench eind qwen3.5:9b-q8_0"
```

Opzet: [beslisregel en vergelijkregels](testsets/BESLISREGEL.md), vastgelegd vóór de run. Ollama 0.40.21,
`num_ctx` 4096, `num_predict` 128, temperatuur 0, `think: false`, schema aan, streaming aan.
Q4_K_M `56671c2ab938`, Q8_0 `a8ee95bc3592`. De varianten draaiden om en om in blokken van 25.
De dossiers en referentieantwoorden zijn door Claude geschreven en nog niet door een tweede persoon nagekeken.

## Ontwikkelset (100)

| Maatstaf | Q4_K_M | Q8_0 |
|---|---:|---:|
| Geldige uitvoer | 100/100 | 100/100 |
| Alle velden juist | 84/100 | 86/100 |
| Verkeerd of verzonnen bedrag | 0 | 0 |
| Gemiste bedragcorrecties | 0/20 | 0/20 |
| Verzonnen of verkeerd gekoppeld jaartal | 0 | 0 |
| Fout in categorie | 13 | 11 |
| Totale aanroeptijd, mediaan en p95 | 2,7 en 3,0 s | 2,9 en 3,2 s |
| Doorvoer, een voor een | 22,2/min | 20,7/min |
| 1000 meldingen | 45 min | 48 min |

## Eindset (50), alleen Q8_0, één keer

Geldig 50/50. Alle velden juist **42/50**. Bedragfouten 0, gemiste correcties 0/10, verkeerde jaartallen 0.
Fout in categorie 5, in object 3. Mediaan 2,9 s, p95 3,1 s, 20,9 per minuut, dus 48 minuten per 1000.

## Verschil en gedeelde fout

- D15, "Op eerste kerstdag 2025 ...": Q4 gaf 1 december, Q8 gaf 25 december.
- C08, "Op 9 september lekte het plafond": beide gaven `overig` in plaats van `water`.

## Advies

Volgens de vooraf vastgelegde regel gaat **Q8_0** door: +2 procentpunt, evenveel bedragfouten, capaciteit voldoende.

**Het bewijs is zwak.** Alleen Q8 goed: G06, G18, G26, D15. Alleen Q4 goed: G48, D05. Zo'n 4 tegen 2 kan goed
toeval zijn. G18 telt alleen door de formulering ("buitenboordmotor van mijn boot"); zonder dat dossier is de winst
1 procentpunt en zou de regel Q4 kiezen. Bij G48 ("rond 18 september") is bovendien de referentie betwistbaar.

De grootste fout zit bij beide in de categorie: meestal `overig` waar `water`, `aanrijding` of `null` hoort.
Dat vraagt een betere categorie-uitleg in de prompt. Na zo'n wijziging is een **nieuwe eindset** nodig.

## Menselijke controle (na het zien van de resultaten bedacht, dus niet bevestigd)

Alles met categorie `overig` of `null` laten nakijken raakt bij Q8 27 van 100 ontwikkeldossiers en vangt 11 van de
14 fouten; op de eindset 11 van 50 en 6 van 8. Bij aangenomen 3 minuten per controle is dat ongeveer 11 tot
13,5 uur per 1000 meldingen. De sets bevatten bewust veel moeilijke gevallen; de echte werkvoorraad is onbekend.
