#!/bin/sh
set -e

# Same as the systemd unit: new files are not world-readable
umask 0027

JAVA_OPTS="
  -Xms${START_HEAP_SIZE}
  -Xmx${MAX_HEAP_SIZE}
  -server
  -XX:+UseG1GC
  -XX:+PrintCommandLineFlags
  -XX:+CrashOnOutOfMemoryError
  -XX:+HeapDumpOnOutOfMemoryError
  -XX:HeapDumpPath=/app/var
  -XX:ErrorFile=/app/var/hs_err_pid%p.log
  -XX:+UnlockDiagnosticVMOptions
  -XX:-UseBASE64Intrinsics
  -Xlog:gc*=info:file=/app/var/gc-%p-%t.log:time,level,tags:filecount=10,filesize=1024m
  -Dnetworkaddress.cache.ttl=300
  -Dnetworkaddress.cache.negative.ttl=300
  -DentityExpansionLimit=5
  -Dhazelcast.phone.home.enabled=false
  -Dwhois
  -Dwhois.config=/app/config/properties
  -Dlog4j2.disableJmx=true
  -Dlog4j2.formatMsgNoLookups=true
  -Duser.timezone=UTC
  -Dcom.sun.security.enableAIAcaIssuers=true
  -Djava.net.preferIPv6Addresses=true
  -Djava.net.preferIPv4Stack=false"

if [ -f /app/config/log4j2.xml ]; then
    JAVA_OPTS="${JAVA_OPTS} -Dlog4j.configurationFile=file:/app/config/log4j2.xml"
fi

if [ "${ENABLE_JMX_EXPORTER}" = "true" ]; then
    JAVA_OPTS="${JAVA_OPTS} -javaagent:/app/jmx_prometheus_javaagent.jar=${JMX_EXPORTER_PORT}:/app/jmx_config.yml"
fi

exec java ${JAVA_OPTS} -jar /app/whois-db.jar
