# B7p · Adapter serveren en poliswijziging, 20 december 2026

Code: [MlxClient.kt](../proeftuin/src/main/kotlin/nl/robbertvdzon/proeftuin/MlxClient.kt),
[B7.kt](../proeftuin/src/main/kotlin/nl/robbertvdzon/proeftuin/B7.kt). Herhalen vanaf de root: `sh module-2/adapter/b7.sh`.
Ruwe uitvoer: `resultaten/b7-*.jsonl`.

## Versie

- `Qwen/Qwen2.5-1.5B-Instruct`, revisie `989aa7980e4cf806f80c7fef2b1adb7bc71aa306` (ook tokenizer en chattemplate)
- Adapter: checkpoint 75, sha256 `6199a3aa032f7860bc1b3ba3dd3d1f882e7e3d9ec44e1b6710de1f02c0388d22`.
  `adapters/` staat niet in git: bewaar `adapters/gekozen/` apart.
- MLX LM 0.32.2, MLX 0.33.0, `stream: false`, temperatuur 0, `max_tokens` 128.

## Herladen en terugrol (via HTTP)

Volgorde: basis, checkpoint 75, checkpoint 75 na herstart, basis. Per stap een nieuwe serverstart.
Checkpoint 75 gaf na herstart **identieke** uitvoer, en de terugrol gaf **identieke** uitvoer als de eerste basisrun.

| Melding | Basis (voor en na) | Checkpoint 75 (voor en na herstart) | Directe proef B6 met adapter |
|---|---|---|---|
| EN03 "Mijn printer is stuk" | aanrijding | **overig** | **water** |
| EW02 water onder de deur | water | water | water |
| EO01 plank op de kast | brand of overig (ongeldig) | overig | overig |

De basisuitvoer via HTTP was voor deze drie gelijk aan de directe proef. Bij EN03 met adapter niet: het model twijfelt
daar. Directe generatie: `water` 0,535 tegen `overig` 0,416. Server: beide 0,472. De invoer telt in beide 347 tokens.
De oorzaak van het verschil is niet onderzocht; een kleine numerieke afwijking tussen de twee rekenpaden is een vermoeden.

## Foutproeven

Ongeldige model-JSON, time-out, HTTP 404 en een uitgeschakelde server geven `ONGELDIGE_UITVOER`, `TIMEOUT` of
`MODEL_NIET_BESCHIKBAAR`. Getest met een lokale nepserver ([B7Test](../proeftuin/src/test/kotlin/nl/robbertvdzon/proeftuin/B7Test.kt)),
niet met de MLX-server.

## Mini-RAG

| Model | Datum | Bronconditie | Bedrag | Broncode | Ondersteunt de passage het? |
|---|---|---|---:|---|---|
| basis | 30-06 | zonder | - | - | geen antwoord |
| basis | 30-06 | W1 | 150 | W1 | ja |
| basis | 01-07 | zonder | - | - | geen antwoord |
| basis | 01-07 | W2 | 250 | W2 | ja |
| adapter | 30-06 | zonder | - | - | geen antwoord |
| adapter | 30-06 | W1 | 150 | W1 | ja |
| adapter | 01-07 | zonder | - | - | geen antwoord |
| adapter | 01-07 | W2 | 250 | - | **niet onderbouwd** |
| beide | 01-07 | W2 verwijderd | - | - | bewijs ontbreekt (code, geen modelaanroep) |

Categorie en schadedatum gaf de code mee; het model hoefde ze niet uit de vraag te halen. De instructie stond `null` toe,
dus dit zegt niet wat de modellen doen als ze moeten antwoorden.

## Advies

Werk poliswijzigingen bij als nieuwe bron met een ingangsdatum, kies de passage in code op categorie en datum en wijs
antwoorden zonder passende broncode af; opnieuw trainen is daarvoor niet nodig. Trainen is hooguit zinvol voor gedrag,
zoals het vaste formaat, altijd de broncode noemen en `null` bij ontbrekend bewijs, en checkpoint 75 blijft buiten gebruik.
