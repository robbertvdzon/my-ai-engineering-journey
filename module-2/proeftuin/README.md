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
