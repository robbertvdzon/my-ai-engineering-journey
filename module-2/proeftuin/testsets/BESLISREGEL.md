# Vastgelegd vóór de eerste run (B5p, 20 december 2026)

Keuze: **Q8_0** alleen als die op de 100 ontwikkelgevallen aan alle drie voldoet, anders **Q4_K_M**.

1. Minstens 2 procentpunt meer volledig juiste dossiers dan Q4_K_M.
2. Niet meer dossiers met een foutief bedrag.
3. Capaciteit volstaat: p95 totale aanroeptijd hoogstens 10 s en doorvoer minstens 10 dossiers per minuut, één voor één.
   Deze twee grenzen zijn een aanname, niet door Noordzee opgegeven.

## Vergelijkregels

- categorie: exact; `null` alleen als de oorzaak niet uit de melding blijkt. Bekende oorzaak buiten de lijst is `overig`.
- datum: dag, maand en jaar elk exact. Een relatieve datum ("gisteren", "vorige week") geeft drie keer `null`.
- object: zonder hoofdletters, lidwoord en bezittelijk voornaamwoord; vooraf toegestane varianten staan met `/` in de set.
- bedrag: als getal vergeleken (`750` = `750.00`); `null` is iets anders dan `0`.
- Ongeldige of onvolledige uitvoer telt als fout dossier.
- Prompt, schema en instellingen zijn die van B3p en worden tijdens B5p niet aangepast.

## Formaat

`id|categorie|dag.maand.jaar|object|bedrag|melding`, `-` is null. Soort volgt uit de letter:
G gewoon, C bedragcorrectie, D lastige datum, O onduidelijk of ontbrekend. De eindset begint met E.
