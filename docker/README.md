# Whois Docker image

## Build

From the project root:

```bash
docker build -f docker/Dockerfile -t whois .
```

The build stage runs on the shared whois-build CI image (`BUILD_IMAGE`; amd64 only, emulated on Apple Silicon).
`PUID`/`PGID` set the uid/gid of the `app` user (default 1000).

## Run

The container reads `/app/config/properties` and, if present, `/app/config/log4j2.xml`
(without it only errors are logged). Data, logs and dumps go to `/app/var`.

| Variable | Default |
|---|---|
| `START_HEAP_SIZE` | `512m` |
| `MAX_HEAP_SIZE` | `2g` |
| `ENABLE_JMX_EXPORTER` | `false` |
| `JMX_EXPORTER_PORT` | `7080` |

Extra JVM options go in `JDK_JAVA_OPTIONS`. Any whois property can be overridden with an
environment variable, e.g. `db.host` as `DB_HOST`.

Ports: 1043 query, 1080 REST/RDAP/healthcheck, 1044 NRTM, 7080 metrics.

## Local development

```bash
cd docker/local
docker compose up -d
```

Runs MariaDB, Elasticsearch and whois with the test `whois.properties` from whois-commons.
Whois also joins the shared network `db-shared` (`DB_SHARED_NETWORK`), where other local
stacks reach it as `http://whois:1080`.

Load test data and build the search index (the health check reports `DISABLED` until then):

```bash
./bin/whois-jmx 'run -b net.ripe.db.whois:name=Bootstrap loadDump comment /app/test-resources/TEST.db'
./bin/whois-jmx 'run -b net.ripe.db.whois:name=ElasticSearchRebuildIndex runRebuildIndexes local-setup'
```

`./bin/whois-jmx` without arguments opens an interactive jmxterm session.
