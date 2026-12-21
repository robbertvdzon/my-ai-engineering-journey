# B6p · LoRA-adapter voor Noordzee, 20 december 2026

- Model: `Qwen/Qwen2.5-1.5B-Instruct`, revisie `989aa7980e4cf806f80c7fef2b1adb7bc71aa306`.
- Training: 60 dossiers, 100 stappen, 4 lagen, rank 8, batch 1, leersnelheid 1e-5, seed 42, alleen het antwoord telt mee.
- Gekozen checkpoint: **stap 75**, de laagste validatieloss (25: 0,089; 50: 0,077; 75: 0,060; 100: 0,062).
- Vergelijking: dezelfde instructie en chattemplate, temperatuur 0, maximaal 128 tokens.

Herhalen, vanuit `module-2/adapter` met `.venv` actief, en daarna vanaf de root:

```sh
python genereer.py adapters/gekozen
mvn -q -pl module-2/proeftuin compile exec:java -Dexec.args=scoor
```

## Uitkomst

| Maatstaf (20 einddossiers) | Zonder adapter | Met adapter |
|---|---:|---:|
| Geldige JSON volgens het contract | 11 | 20 |
| Categorie juist | 5 | 6 |
| Alle velden juist | 2 | 4 |
| Bedragfouten | 0 | 1 |
| Datumfouten | 2 | 0 |
| Objectfouten | 4 | 5 |

Categorie hersteld: 3, nieuw fout: 2

| Dossier | Verwacht | Zonder | Met |
|---|---|---|---|
| EW01 | water | ongeldig | overig (fout: categorie) |
| EW02 | water | water ✓ | water ✓ |
| EW03 | water | ongeldig | water ✓ |
| EW04 | water | water (fout: object) | water (fout: object) |
| EW05 | water | aanrijding (fout: categorie, object) | overig (fout: categorie, object, bedrag) |
| EW06 | water | water (fout: object) | water (fout: object) |
| EO01 | overig | ongeldig | overig ✓ |
| EO02 | overig | ongeldig | water (fout: categorie) |
| EO03 | overig | aanrijding (fout: categorie, datum) | water (fout: categorie) |
| EO04 | overig | ongeldig | water (fout: categorie) |
| EO05 | overig | aanrijding (fout: categorie) | water (fout: categorie, object) |
| EO06 | overig | aanrijding (fout: categorie, object) | water (fout: categorie, object) |
| EN01 | null | aanrijding (fout: categorie) | overig (fout: categorie) |
| EN02 | null | ongeldig | null ✓ |
| EN03 | null | aanrijding (fout: categorie) | water (fout: categorie) |
| EN04 | null | ongeldig | water (fout: categorie) |
| EN05 | null | ongeldig | water (fout: categorie) |
| EN06 | null | ongeldig | water (fout: categorie) |
| ED01 | diefstal | diefstal ✓ | water (fout: categorie) |
| ED02 | aanrijding | aanrijding (fout: datum) | overig (fout: categorie) |

## Twee dossiers

- EO01, "Op 19 juli viel een plank op de kast ...": zonder adapter ongeldig, met adapter `overig`, juist.
- EN03, "Mijn printer is stuk": zonder adapter `aanrijding`, met adapter `water`. Beide fout, want de oorzaak ontbreekt.

## Conclusie

De adapter verbetert vooral de **vorm**: 20 in plaats van 11 geldige antwoorden. Alle 9 ongeldige antwoorden zonder
adapter hadden `categorie: "brand of overig"`, overgenomen uit de opsomming in de instructie. Het onderscheid tussen `water`, `overig`
en `null` heeft hij **niet geleerd**: met adapter noemt hij 14 van de 20 dossiers `water`, terwijl dat er 6 zijn.
Categorie juist gaat van 5 naar 6 en dat verschil zegt niets. Deze adapter gaat niet door.

Waarschijnlijke verklaring (niet getest): de validatieloss wordt vooral bepaald door de vele tokens van het vaste
JSON-formaat, terwijl de categorie maar een paar tokens is. De loss daalde dus sterk zonder dat de categorie goed werd.
Een volgende proef kan meer stappen, meer lagen of een hogere leersnelheid gebruiken en het checkpoint kiezen op
categorie juist op de validatieset. Deze eindset is nu gezien; daarvoor is een nieuwe nodig.
De dossiers en referenties zijn door Claude geschreven en niet door een tweede persoon nagekeken.
