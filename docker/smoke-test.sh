#!/bin/sh
# Usage (from the project root): docker/smoke-test.sh <image>
set -eu

IMAGE=$1
NAME=whois-smoke-${CI_JOB_ID:-$$}
LOCAL=docker/local

compose_image() { sed -n "s/^ *image: \($1:.*\)/\1/p" $LOCAL/compose.yml; }

cleanup() {
    status=$?
    [ $status -ne 0 ] && docker logs --tail 100 $NAME-whois 2>&1
    docker rm -f $NAME-db $NAME-oidc $NAME-whois >/dev/null 2>&1 || true
    docker network rm $NAME >/dev/null 2>&1 || true
    exit $status
}
trap cleanup EXIT

wait_for() {
    i=0
    until "$@" >/dev/null 2>&1; do
        [ "$(docker inspect -f '{{.State.Status}}' $NAME-whois 2>/dev/null)" = exited ] && { echo "whois container stopped"; return 1; }
        i=$((i + 1)); [ $i -ge 90 ] && { echo "Timed out: $*"; return 1; }
        sleep 2
    done
}
db_ready() { docker exec $NAME-db healthcheck.sh --connect --innodb_initialized; }
load_dump() {
    docker exec $NAME-whois /app/whois-jmx 'run -b net.ripe.db.whois:name=Bootstrap loadDump comment /app/var/TEST.db' \
        | grep -q '0 failed in pass 2'
}
healthy() { docker exec $NAME-whois wget -q -O /dev/null http://localhost:1080/whois/healthcheck; }

docker network create $NAME >/dev/null

docker run -d --name $NAME-db --network $NAME --network-alias mariadb \
    -e MARIADB_ALLOW_EMPTY_ROOT_PASSWORD=yes "$(compose_image mariadb)" >/dev/null

docker create --name $NAME-oidc --network $NAME --network-alias oidc "$(compose_image nginx)" >/dev/null
docker cp $LOCAL/oidc/. $NAME-oidc:/usr/share/nginx/html/
docker cp $LOCAL/oidc.conf $NAME-oidc:/etc/nginx/conf.d/default.conf
docker start $NAME-oidc >/dev/null

docker create --name $NAME-whois --network $NAME \
    -e DB_HOST=mariadb -e OPENID_METADATA_URL=http://oidc -e ELASTIC_HOST=http://localhost:9200 \
    -e PORT_QUERY=1043 -e PORT_API=1080 -e PORT_NRTM=1044 \
    -e MAIL_SMTP_ENABLED=false -e ROA_VALIDATOR_AVAILABLE=false \
    "$IMAGE" >/dev/null
docker cp whois-commons/src/test/resources/whois.properties $NAME-whois:/app/config/properties
docker cp whois-scheduler/src/test/resources/TEST.db $NAME-whois:/app/var/TEST.db

echo "Creating database"
wait_for db_ready
docker cp whois-commons/src/main/resources/. $NAME-db:/sql-scripts/
docker exec -i $NAME-db mariadb < $LOCAL/00-init.sql

echo "Starting whois and loading TEST.db"
docker start $NAME-whois >/dev/null
wait_for load_dump
wait_for healthy
docker exec $NAME-whois wget -q -O - http://localhost:1080/whois/test/person/AA1-TEST | grep -q AA1-TEST

echo "Smoke test passed"
