#!/bin/sh
set -eu

: "${WILDFLY_HOME:?Set WILDFLY_HOME}"
: "${SECOND_NODES_DIR:?Set SECOND_NODES_DIR}"

case "${1:-}" in
    1) http=28316; https=28417; management=28318 ;;
    2) http=28326; https=28427; management=28328 ;;
    *) printf '%s\n' "Usage: sh $0 1|2" >&2; exit 2 ;;
esac

base="$SECOND_NODES_DIR/node-$1"
: "${SECOND_HTTPS_KEYSTORE:?Set SECOND_HTTPS_KEYSTORE to the WildFly application.keystore source}"
if [ ! -f "$base/configuration/standalone.xml" ]; then
    mkdir -p "$base"
    cp -R "$WILDFLY_HOME/standalone/configuration" "$base/"
fi
install -m 600 "$SECOND_HTTPS_KEYSTORE" "$base/configuration/application.keystore"

exec "$WILDFLY_HOME/bin/standalone.sh" \
    -b 127.0.0.1 -bmanagement 127.0.0.1 \
    "-Djboss.server.base.dir=$base" \
    "-Djboss.node.name=second-node-$1" \
    "-Djboss.tx.node.id=second-$1" \
    "-Djboss.http.port=${SECOND_NODE_HTTP_PORT:-$http}" \
    "-Djboss.https.port=${SECOND_NODE_HTTPS_PORT:-$https}" \
    "-Djboss.management.http.port=${SECOND_NODE_MANAGEMENT_PORT:-$management}" \
    "-Dsecond.pool.max=${SECOND_POOL_MAX:-24}" \
    "-Dsecond.pool.timeout=${SECOND_POOL_TIMEOUT:-5}"
