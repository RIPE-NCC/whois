ARG BUILD_IMAGE=docker-registry.ripe.net/swe-database-team/gitlab-ci/whois-build:v0.0.17

# Empty by default; CI passes its Maven cache with --build-context maven-repo=
FROM scratch AS maven-repo

FROM ${BUILD_IMAGE} AS build
COPY --from=maven-repo / /root/.m2/repository/
WORKDIR /src

COPY pom.xml ./
COPY whois-api/pom.xml whois-api/
COPY whois-client/pom.xml whois-client/
COPY whois-commons/pom.xml whois-commons/
COPY whois-db/pom.xml whois-db/
COPY whois-endtoend/pom.xml whois-endtoend/
COPY whois-nrtm/pom.xml whois-nrtm/
COPY whois-nrtm4/pom.xml whois-nrtm4/
COPY whois-nrtm4-client/pom.xml whois-nrtm4-client/
COPY whois-query/pom.xml whois-query/
COPY whois-rdap/pom.xml whois-rdap/
COPY whois-rpsl/pom.xml whois-rpsl/
COPY whois-scheduler/pom.xml whois-scheduler/
COPY whois-smtp/pom.xml whois-smtp/
COPY whois-update/pom.xml whois-update/
RUN mvn -B -Prelease dependency:go-offline

# renovate: datasource=maven depName=org.cyclopsgroup:jmxterm
ARG JMXTERM_VERSION=1.0.4
RUN mvn -B dependency:copy -DoutputDirectory=/opt/jmx -Dmdep.stripVersion=true \
      -Dartifact=org.cyclopsgroup:jmxterm:${JMXTERM_VERSION}:jar:uber

# jmx_exporter >= 1.1 is only published on GitHub
# renovate: datasource=github-releases depName=prometheus/jmx_exporter
ARG JMX_EXPORTER_VERSION=1.5.0
RUN cd /opt/jmx && \
    url=https://github.com/prometheus/jmx_exporter/releases/download/${JMX_EXPORTER_VERSION}/jmx_prometheus_javaagent-${JMX_EXPORTER_VERSION}.jar && \
    wget -q ${url} ${url}.sha256 && \
    sha256sum -c jmx_prometheus_javaagent-${JMX_EXPORTER_VERSION}.jar.sha256 && \
    mv jmx_prometheus_javaagent-${JMX_EXPORTER_VERSION}.jar jmx_prometheus_javaagent.jar

COPY . .
ARG SKIP_TESTS=false
RUN mvn -B -Prelease install -DskipTests=${SKIP_TESTS} && \
    mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:tree -DoutputType=json -DoutputFile=maven.graph.json

FROM amazoncorretto:21.0.13-alpine

ARG PUID=1000
ARG PGID=1000

RUN addgroup -g ${PGID} app && \
    adduser -D -u ${PUID} -G app app && \
    mkdir -p /app/var /app/config && \
    chown -R app:app /app

WORKDIR /app

COPY --from=build --chown=app:app /src/whois-db/target/whois-db-*-SNAPSHOT.jar /app/whois-db.jar
COPY --from=build --chown=app:app /opt/jmx/jmx_prometheus_javaagent.jar /app/jmx_prometheus_javaagent.jar
COPY --from=build --chown=app:app /opt/jmx/jmxterm-uber.jar /app/jmxterm-uber.jar
COPY --chown=app:app --chmod=0555 docker/entrypoint.sh docker/whois-jmx /app/
COPY --chown=app:app docker/jmx_config.yml docker/java.security /app/

USER app

ENV START_HEAP_SIZE=512m \
    MAX_HEAP_SIZE=2g \
    ENABLE_JMX_EXPORTER=false \
    JMX_EXPORTER_PORT=7080

EXPOSE 1043 1080 1044 7080

VOLUME /app/var

HEALTHCHECK --interval=30s --timeout=10s --start-period=2400s --retries=3 \
    CMD wget -q --spider http://localhost:1080/whois/healthcheck || exit 1

ENTRYPOINT ["/app/entrypoint.sh"]
