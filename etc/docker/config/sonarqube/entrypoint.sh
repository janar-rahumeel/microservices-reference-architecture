#!/bin/sh

set -eu

TRUSTSTORE_PATH="/tmp/cacerts"

cp /opt/java/openjdk/lib/security/cacerts "${TRUSTSTORE_PATH}"
keytool -importcert -noprompt -alias mra-root-ca -file /certs/root_ca.crt -keystore "${TRUSTSTORE_PATH}" -storepass changeit >/dev/null

export SONAR_WEB_JAVAADDITIONALOPTS="${SONAR_WEB_JAVAADDITIONALOPTS} -Djavax.net.ssl.trustStore=${TRUSTSTORE_PATH}"
export SONAR_CE_JAVAADDITIONALOPTS="${SONAR_CE_JAVAADDITIONALOPTS} -Djavax.net.ssl.trustStore=${TRUSTSTORE_PATH}"

exec /opt/sonarqube/docker/community-branch-entrypoint.sh "$@"
