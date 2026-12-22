#!/bin/sh

set -eu
umask 077

mkdir -p /tmp/mule-resources/tls

cp /tls/mule-server.p12 /tmp/mule-resources/tls/
cp /tls/truststore.p12 /tmp/mule-resources/tls/

cp /app/mule-esb.jar /opt/mule/apps/mule-esb.jar

jar uf /opt/mule/apps/mule-esb.jar \
    -C /tmp/mule-resources tls

exec /opt/mule/bin/mule
