#!/bin/sh

set -eu
umask 077

: "${WORKERS_DB_HOST:=postgres}"
: "${WORKERS_DB_PORT:=5432}"
: "${WORKERS_DB_NAME:=soa_lab3}"
: "${WORKERS_DB_USER:=soa}"
: "${WORKERS_PORT:=8181}"

: "${WORKERS_DB_PASSWORD:?Database password is required}"
: "${WORKERS_INTERNAL_TOKEN:?Internal token is required}"

export WORKERS_PORT

for value in "$WORKERS_DB_HOST" "$WORKERS_DB_PORT" \
             "$WORKERS_DB_NAME" "$WORKERS_DB_USER" \
             "$WORKERS_DB_PASSWORD"; do
    case "$value" in
        *[!a-zA-Z0-9._-]*)
            echo "Unsupported character in database configuration" >&2
            exit 1
            ;;
    esac
done

# Prepare Payara runtime
PAYARA_ROOT="$(mktemp -d /tmp/payara-XXXXXX)"

mkdir -p "$PAYARA_ROOT/config"

cp /tls/server.p12 "$PAYARA_ROOT/config/keystore.p12"

# Configure PostgreSQL
PREBOOT="$PAYARA_ROOT/preboot.txt"

cat > "$PREBOOT" <<EOF
set configs.config.server-config.network-config.network-listeners.network-listener.http-listener.enabled=false
set configs.config.server-config.network-config.network-listeners.network-listener.https-listener.address=0.0.0.0
create-jdbc-connection-pool --datasourceclassname org.postgresql.ds.PGSimpleDataSource --restype javax.sql.DataSource --isolationlevel read-committed workersPool
set resources.jdbc-connection-pool.workersPool.property.serverName=${WORKERS_DB_HOST}
set resources.jdbc-connection-pool.workersPool.property.portNumber=${WORKERS_DB_PORT}
set resources.jdbc-connection-pool.workersPool.property.databaseName=${WORKERS_DB_NAME}
set resources.jdbc-connection-pool.workersPool.property.user=${WORKERS_DB_USER}
set resources.jdbc-connection-pool.workersPool.property.password=${WORKERS_DB_PASSWORD}
create-jdbc-resource --connectionpoolid workersPool jdbc/WorkersDS
EOF

# Start Payara
exec java -jar /app/payara-micro.jar \
    --rootdir "$PAYARA_ROOT" \
    --sslport "$WORKERS_PORT" \
    --nohazelcast \
    --disablephonehome \
    --addLibs /app/postgresql.jar \
    --prebootcommandfile "$PREBOOT" \
    --deploy /app/workers.war \
    --contextroot /