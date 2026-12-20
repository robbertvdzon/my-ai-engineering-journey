# B3p · Lokale proeftuin voor Noordzee

Stuurt fictieve schademeldingen naar `qwen3.5:9b` in een lokale Ollama en controleert de uitvoer in Kotlin.
Entrypoint: [Main.kt](src/main/kotlin/nl/robbertvdzon/proeftuin/Main.kt).

Vanaf de root, met Ollama aan:

```sh
mvn -q -pl module-2/proeftuin compile exec:java -Dexec.args=alles
```

Losse proeven: `schemacheck`, `vergelijk`, `sampling`, `stream`. Tests zonder model:

```sh
mvn -pl module-2/proeftuin -am test
```

## Uitkomsten, 20 december 2026

Ollama 0.40.21, `qwen3.5:9b` (ID `d63f830f28d5`), `think: false`, `num_ctx: 4096`.

| Melding | Zonder schema | Met schema |
|---|---|---|
| lekkage | geldig, juist | geldig, juist |
| correctie | geldig, juist | geldig, juist |
| oud parket | geldig, juist | geldig, juist |

- Sampling (temperatuur 1,0, seed 42): basis (`top_k` 40, `top_p` 0,95), `top_k` 3 en `top_p` 0,5 gaven dezelfde uitvoer.
- Streaming: 43 fragmenten, samengevoegd geldig en juist. Met `num_predict: 10` was de stopreden `length` en is het antwoord afgewezen.
- Een verbroken verbinding is getest met een lokale testserver (`VerbindingTest`), niet met Ollama zelf.
  De HTTP-client geeft dan een `UncheckedIOException`; de CLI meldt "onvolledig" en gaat door.

Beperking: het voorbeeld in de prompt bevat zelf een correctie en een aankoopjaar, net als de testmeldingen.
Drie juiste antwoorden zeggen daarom weinig over nieuwe invoer.

# B4p · 4-bit tegenover 8-bit

```sh
sh module-2/proeftuin/geheugen.sh     # apart venster, Ctrl-C om te stoppen
ollama stop qwen3.5:9b-q4_K_M         # voor een koude start
mvn -q -pl module-2/proeftuin compile exec:java -Dexec.args="meet qwen3.5:9b-q4_K_M"
```

Gemeten op 20 december 2026, M1 Max 64 GB, twee reeksen per variant (Q4, Q8, Q4, Q8). Per reeks een koude aanvraag
en negen warme, met schema, `stream: true`, `temperature: 0`, `num_ctx: 4096`, `num_predict: 128`.

| Variant (ID) | Download | Laadtijd koud | Eerste fragment warm | Totaal warm | Tokens/s warm | Piekgeheugen hele Mac, swap | `ollama ps` | Correct |
|---|---:|---:|---:|---:|---:|---|---:|---:|
| Q4_K_M (`56671c2ab938`) | 6,6 GB | 8,0 en 1,3 s | 1,23 en 1,20 s | 2,58 en 2,53 s | 30,5 en 31,0 | 34,7 en 33,6 GiB, swap 0, druk normaal | 4,8 GB | 9/9 en 9/9 |
| Q8_0 (`a8ee95bc3592`) | 10 GB | 1,8 en 1,8 s | 1,11 en 1,11 s | 2,67 en 2,69 s | 26,2 en 25,9 | 36,7 en 36,4 GiB, swap 0, druk normaal | 7,9 GB | 9/9 en 9/9 |

Keuze voor B5: **Q4_K_M**. Beide hadden alle antwoorden juist, en Q4_K_M vraagt minder geheugen en genereert sneller.

Kanttekeningen:

- Het piekgeheugen is van de hele Mac, niet alleen van het model. Het is berekend uit `vm_stat` (GiB), niet afgelezen
  in Activiteitenweergave. Uitgangswaarde ongeveer 26,4 GiB, inclusief een nog draaiende `llama-server` uit B2.
  De kolom `ollama ps` is wat Ollama zelf voor het geladen model meldt. Downloadgroottes zijn in GB.
- De 8,0 s was de eerste lading ooit na de download. "Koud" betekent: niet in het modelgeheugen; het bestand kan nog
  in de schijfcache van macOS staan.
- Alleen de eerste warme aanvraag hergebruikte de promptcache (348 van 352 tokens), de andere acht 0 tokens.
- De tokensnelheid zakte bij beide na de eerste aanvragen (Q4 van ongeveer 37 naar 31).

# B5p · Benchmark

Zie [RAPPORT.md](RAPPORT.md).

# B6p · Datasets (stap 1)

Bronnen: [train](testsets/b6-train.txt) (60), [validatie](testsets/b6-valid.txt) (15) en [eind](testsets/b6-eind.txt) (20).
Vanaf de root maakt dit `module-2/adapter/data/train.jsonl` en `valid.jsonl`:

```sh
mvn -q -pl module-2/proeftuin compile exec:java -Dexec.args=maakdata
```
