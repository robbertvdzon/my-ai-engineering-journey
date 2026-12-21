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
