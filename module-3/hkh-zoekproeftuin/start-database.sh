#!/bin/sh
# Start (of hervat) de lokale PostgreSQL voor de zoekproeftuin. Alleen bereikbaar vanaf deze computer.
# De image bevat ook pgvector, die we in de volgende les nodig hebben. Er wordt niets gedownload.
# Stoppen:   docker stop hkh-zoekproeftuin-db
# Weggooien: docker rm -f hkh-zoekproeftuin-db
name=hkh-zoekproeftuin-db
if docker ps -a --format '{{.Names}}' | grep -qx "$name"; then
  docker start "$name"
else
  docker run -d --pull=never --name "$name" \
    -p 127.0.0.1:54329:5432 \
    -e POSTGRES_USER=zoekproeftuin \
    -e POSTGRES_PASSWORD=zoekproeftuin \
    -e POSTGRES_DB=hkh_zoekproeftuin \
    pgvector/pgvector:pg17
fi
# Wacht tot de database antwoordt.
until docker exec "$name" pg_isready -U zoekproeftuin -d hkh_zoekproeftuin -q; do sleep 1; done
echo "Database klaar op 127.0.0.1:54329"
