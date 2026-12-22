#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")/.."

umask 077

TLS_DIR=".runtime/lab3-tls"

mkdir -p .runtime

echo "Preparing environment"

if [ ! -f .env ]; then
    (
        set -o noclobber

        printf 'WORKERS_DB_PASSWORD=%s\nWORKERS_INTERNAL_TOKEN=%s\n' \
            "$(openssl rand -hex 24)" \
            "$(openssl rand -hex 32)" > .env
    )

    echo ".env created"
else
    echo ".env already exists"
fi

echo "Preparing TLS"

if [ ! -d "$TLS_DIR" ]; then
    mkdir -p "$TLS_DIR"

    openssl req -x509 -newkey rsa:2048 -sha256 \
        -nodes -days 365 \
        -subj "/CN=localhost" \
        -addext "subjectAltName=DNS:localhost,DNS:workers-1,DNS:workers-2,DNS:api-gateway,DNS:hr-1,DNS:hr-2,DNS:haproxy,DNS:frontend,IP:127.0.0.1" \
        -keyout "$TLS_DIR/server.key" \
        -out "$TLS_DIR/server.crt"

    openssl pkcs12 -export \
        -name s1as \
        -in "$TLS_DIR/server.crt" \
        -inkey "$TLS_DIR/server.key" \
        -out "$TLS_DIR/server.p12" \
        -passout pass:changeit

    keytool -importcert -noprompt \
        -alias soa-lab3 \
        -file "$TLS_DIR/server.crt" \
        -keystore "$TLS_DIR/truststore.p12" \
        -storetype PKCS12 \
        -storepass changeit

    chmod 644 "$TLS_DIR/server.crt" "$TLS_DIR/truststore.p12"

    echo "TLS certificates generated"
else
    echo "TLS directory already exists"
fi

for file in server.key server.crt server.p12 truststore.p12; do
    if [ ! -s "$TLS_DIR/$file" ]; then
        echo "Missing TLS file: $file" >&2
        exit 1
    fi
done

openssl x509 -in "$TLS_DIR/server.crt" -noout -checkend 0


LAB4_TLS_DIR=".runtime/lab4-tls"
mkdir -p "$LAB4_TLS_DIR"

generate_keystore() {
    local name="$1"
    local aliases="$2"
    local alias="$name"
    if [ "$name" = "mule-server" ]; then alias="mule-esb"; fi

    if [ ! -f "$LAB4_TLS_DIR/$name.p12" ]; then
        keytool -genkeypair \
            -alias "$alias" \
            -keyalg RSA \
            -keysize 2048 \
            -validity 365 \
            -dname "CN=$name" \
            -ext "SAN=$aliases" \
            -storetype PKCS12 \
            -keystore "$LAB4_TLS_DIR/$name.p12" \
            -storepass changeit \
            -keypass changeit
    fi

    keytool -exportcert -rfc \
        -alias "$alias" \
        -keystore "$LAB4_TLS_DIR/$name.p12" \
        -storepass changeit \
        -file "$LAB4_TLS_DIR/$name.crt"

    openssl x509 \
        -in "$LAB4_TLS_DIR/$name.crt" \
        -noout -checkend 0

    chmod 644 "$LAB4_TLS_DIR/$name.crt"
}

echo "Preparing Lab4 TLS certificates"

generate_keystore mule-server \
    "dns:mule-esb,dns:localhost,dns:host.docker.internal,ip:127.0.0.1"


generate_keystore hr-rest-adapter \
    "dns:hr-rest-adapter,dns:localhost,ip:127.0.0.1"

TRUST_TMP="$(mktemp -d "$LAB4_TLS_DIR/.truststore.XXXXXX")"

for name in gateway mule-server hr-rest-adapter; do
    cert="$LAB4_TLS_DIR/$name.crt"

    if [ "$name" = "gateway" ]; then
        cert="$TLS_DIR/server.crt"
    fi

    keytool -importcert -noprompt \
        -alias "$name" \
        -file "$cert" \
        -keystore "$TRUST_TMP/truststore.p12" \
        -storetype PKCS12 \
        -storepass changeit
done

mv "$TRUST_TMP/truststore.p12" "$LAB4_TLS_DIR/truststore.p12"
rmdir "$TRUST_TMP"

chmod 644 "$LAB4_TLS_DIR/truststore.p12"


echo "Environment ready"