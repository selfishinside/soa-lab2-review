FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --chown=10001:10001 .runtime/downloads/payara-micro-6.2025.2.jar payara-micro.jar

COPY --chown=10001:10001 workers-service/target/workers.war workers.war

COPY --chown=10001:10001 workers-service/target/workers/WEB-INF/lib/postgresql-42.7.5.jar postgresql.jar

COPY --chown=10001:10001 --chmod=755 infra/docker/workers-entrypoint.sh entrypoint.sh

ENV JAVA_TOOL_OPTIONS="-Xmx384m -Dfile.encoding=UTF-8"

USER 10001:10001

EXPOSE 8181

ENTRYPOINT ["/app/entrypoint.sh"]