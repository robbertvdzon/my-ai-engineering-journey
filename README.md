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
