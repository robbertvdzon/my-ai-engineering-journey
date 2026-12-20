# Set eind

| Maatstaf | qwen3.5:9b-q8_0 |
|---|---:|
| Geldige uitvoer | 50/50 |
| Alle velden juist | 42/50 |
| waarvan gewoon | 24/25 |
| waarvan correctie | 7/10 |
| waarvan datum | 8/8 |
| waarvan onduidelijk | 3/7 |
| Fout in categorie | 5 |
| Fout in datum | 0 |
| Fout in object | 3 |
| Fout in bedrag | 0 |
| Gemiste bedragcorrecties | 0/10 |
| Verzonnen of verkeerd jaartal | 0 |
| Mediaan totale tijd | 2870 ms |
| p95 totale tijd | 3096 ms |
| Doorvoer (een voor een) | 20.9 per minuut |
| Verwerkingstijd 1000 meldingen | 48 minuten |

## Dossiers met een fout

- EG11: 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 4, "maand": 11, "jaar": null}, "object": "spelcomputer", "bedrag": 399}
- EC01: 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 6, "maand": 3, "jaar": null}, "object": "parket", "bedrag": 1480}
- EC05: 9b-q8_0 fout [object] {"categorie": "overig", "datum": {"dag": 8, "maand": 10, "jaar": null}, "object": "ruit van het raam", "bedrag": 185}
- EC10: 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 30, "maand": 7, "jaar": null}, "object": "laminaat", "bedrag": 660}
- EO01: 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": null, "maand": null, "jaar": null}, "object": "tafel", "bedrag": null}
- EO02: 9b-q8_0 fout [object] {"categorie": "diefstal", "datum": {"dag": 21, "maand": 5, "jaar": null}, "object": "spullen", "bedrag": null}
- EO04: 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 9, "maand": 9, "jaar": null}, "object": "televisie", "bedrag": null}
- EO05: 9b-q8_0 fout [object] {"categorie": "brand", "datum": {"dag": null, "maand": null, "jaar": null}, "object": "bergings", "bedrag": null}
