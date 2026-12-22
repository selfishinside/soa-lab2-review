#!/usr/bin/env bash

set -euo pipefail

cd "$(dirname "$0")/.."

JAVA21_HOME="${JAVA21_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
JAVA11_HOME="${JAVA11_HOME:-/usr/lib/jvm/java-11-openjdk-amd64}"

JAVA17_HOME="${JAVA17_HOME:-/usr/lib/jvm/java-17-openjdk-amd64}"

echo "Building Java 21 services"

JAVA_HOME="$JAVA21_HOME" PATH="$JAVA21_HOME/bin:$PATH" \
    mvn -pl workers-service,hr-service,hr-rest-adapter,config-server,discovery-server \
    -am clean package

echo "Building Java 11 API Gateway"

JAVA_HOME="$JAVA11_HOME" PATH="$JAVA11_HOME/bin:$PATH" \
    mvn -pl api-gateway -am clean package

echo "Preparing Payara Micro"

mkdir -p .runtime/downloads

PAYARA=".runtime/downloads/payara-micro-6.2025.2.jar"

if [ ! -s "$PAYARA" ]; then
    curl -fL --retry 3 \
        -o "$PAYARA.tmp" \
        https://repo.maven.apache.org/maven2/fish/payara/extras/payara-micro/6.2025.2/payara-micro-6.2025.2.jar

    mv "$PAYARA.tmp" "$PAYARA"
fi

build_java_image() {
    local service="$1"
    local version="$2"
    local artifact="$3"

    echo "Building $service image"

    docker build \
        -f infra/docker/java-service.Dockerfile \
        --build-arg JAVA_VERSION="$version" \
        --build-arg JAR_FILE="$artifact" \
        -t "soa-lab3/$service:local" .
}

build_java_image config-server 21 config-server/target/config-server.jar
build_java_image discovery-server 21 discovery-server/target/discovery-server.jar
build_java_image hr-service 21 hr-service/target/hr.jar
build_java_image api-gateway 11 api-gateway/target/api-gateway.jar

echo "Building Workers image"

docker build \
    -f infra/docker/workers.Dockerfile \
    -t soa-lab3/workers-service:local .

echo "Building frontend image"

docker build \
    -f infra/docker/frontend.Dockerfile \
    -t soa-lab3/frontend:local .

echo "Building REST adapter image"
build_java_image hr-rest-adapter 21 hr-rest-adapter/target/hr-rest-adapter.jar

echo "Building Mule application"

JAVA_HOME="$JAVA17_HOME" PATH="$JAVA17_HOME/bin:$PATH" \
    mvn -f mule-esb/pom.xml clean package -DskipTests

python3 scripts/prepare-mule-artifact.py

MULE_ARCHIVE=".runtime/downloads/mule-standalone-4.12.0.tar.gz"

if [ ! -s "$MULE_ARCHIVE" ]; then
    curl -fL --retry 3 \
        -o "$MULE_ARCHIVE.tmp" \
        https://repository.mulesoft.org/nexus/service/local/repositories/releases/content/org/mule/distributions/mule-standalone/4.12.0/mule-standalone-4.12.0.tar.gz

    mv "$MULE_ARCHIVE.tmp" "$MULE_ARCHIVE"
fi

echo "3d860ae6066051ef38d1edff778c11c4c067754b8ad04f08809db99f8fa385ff  $MULE_ARCHIVE" | sha256sum -c -

docker build \
    -f infra/docker/mule.Dockerfile \
    -t soa-lab3/mule-esb:local .

echo "Build completed"

docker image ls --filter 'reference=soa-lab3/*'