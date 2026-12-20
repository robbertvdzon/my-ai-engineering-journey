# Set ontwikkel

| Maatstaf | qwen3.5:9b-q4_K_M | qwen3.5:9b-q8_0 |
|---|---:|---:|
| Geldige uitvoer | 100/100 | 100/100 |
| Alle velden juist | 84/100 | 86/100 |
| waarvan gewoon | 43/50 | 45/50 |
| waarvan correctie | 16/20 | 16/20 |
| waarvan datum | 14/15 | 14/15 |
| waarvan onduidelijk | 11/15 | 11/15 |
| Fout in categorie | 13 | 11 |
| Fout in datum | 1 | 2 |
| Fout in object | 2 | 1 |
| Fout in bedrag | 0 | 0 |
| Gemiste bedragcorrecties | 0/20 | 0/20 |
| Verzonnen of verkeerd jaartal | 0 | 0 |
| Mediaan totale tijd | 2725 ms | 2921 ms |
| p95 totale tijd | 2961 ms | 3179 ms |
| Doorvoer (een voor een) | 22.2 per minuut | 20.7 per minuut |
| Verwerkingstijd 1000 meldingen | 45 minuten | 48 minuten |

## Dossiers met een fout

- G06: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 2, "maand": 6, "jaar": null}, "object": "matras", "bedrag": 299}; 9b-q8_0 juist
- G07: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 11, "maand": 7, "jaar": null}, "object": "boekenkast", "bedrag": null}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 11, "maand": 7, "jaar": null}, "object": "boekenkast", "bedrag": null}
- G08: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 30, "maand": 8, "jaar": 2026}, "object": "laptop", "bedrag": 950}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 30, "maand": 8, "jaar": 2026}, "object": "laptop", "bedrag": 950}
- G18: 9b-q4_K_M fout [object] {"categorie": "diefstal", "datum": {"dag": 15, "maand": 8, "jaar": null}, "object": "buitenboordmotor van mijn boot", "bedrag": 2250}; 9b-q8_0 juist
- G23: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 21, "maand": 3, "jaar": null}, "object": "buitenspiegel", "bedrag": 185}; 9b-q8_0 fout [categorie] {"categorie": "diefstal", "datum": {"dag": 21, "maand": 3, "jaar": null}, "object": "buitenspiegel", "bedrag": 185}
- G24: 9b-q4_K_M fout [object] {"categorie": "aanrijding", "datum": {"dag": 10, "maand": 4, "jaar": null}, "object": "bumper van mijn auto", "bedrag": 620}; 9b-q8_0 fout [object] {"categorie": "aanrijding", "datum": {"dag": 10, "maand": 4, "jaar": null}, "object": "bumper van mijn auto", "bedrag": 620}
- G26: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 17, "maand": 6, "jaar": null}, "object": "scooter", "bedrag": null}; 9b-q8_0 juist
- G48: 9b-q4_K_M juist; 9b-q8_0 fout [datum] {"categorie": "overig", "datum": {"dag": null, "maand": 9, "jaar": null}, "object": "kozijn", "bedrag": 430}
- C08: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 9, "maand": 9, "jaar": null}, "object": "plafond", "bedrag": 620}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 9, "maand": 9, "jaar": null}, "object": "plafond", "bedrag": 620}
- C09: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 28, "maand": 4, "jaar": null}, "object": "schutting", "bedrag": 310}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 28, "maand": 4, "jaar": null}, "object": "schutting", "bedrag": 310}
- C14: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 17, "maand": 8, "jaar": null}, "object": "buitenspiegel", "bedrag": 230}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 17, "maand": 8, "jaar": null}, "object": "buitenspiegel", "bedrag": 230}
- C15: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 23, "maand": 2, "jaar": null}, "object": "behang", "bedrag": 410}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 23, "maand": 2, "jaar": null}, "object": "behang", "bedrag": 410}
- D05: 9b-q4_K_M juist; 9b-q8_0 fout [datum] {"categorie": "aanrijding", "datum": {"dag": null, "maand": null, "jaar": null}, "object": "auto", "bedrag": null}
- D15: 9b-q4_K_M fout [datum] {"categorie": "brand", "datum": {"dag": 1, "maand": 12, "jaar": 2025}, "object": "eettafel", "bedrag": null}; 9b-q8_0 juist
- O01: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 4, "maand": 5, "jaar": null}, "object": "vloer", "bedrag": null}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 4, "maand": 5, "jaar": null}, "object": "vloer", "bedrag": null}
- O05: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 18, "maand": 2, "jaar": null}, "object": "bank", "bedrag": null}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 18, "maand": 2, "jaar": null}, "object": "bank", "bedrag": null}
- O09: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": null, "maand": null, "jaar": null}, "object": "horloge", "bedrag": 320}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": null, "maand": null, "jaar": null}, "object": "horloge", "bedrag": 320}
- O11: 9b-q4_K_M fout [categorie] {"categorie": "overig", "datum": {"dag": 29, "maand": 4, "jaar": null}, "object": "raam", "bedrag": null}; 9b-q8_0 fout [categorie] {"categorie": "overig", "datum": {"dag": 29, "maand": 4, "jaar": null}, "object": "raam", "bedrag": null}
