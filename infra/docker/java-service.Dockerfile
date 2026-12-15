ARG JAVA_VERSION=21

FROM eclipse-temurin:${JAVA_VERSION}-jre

ARG JAR_FILE

WORKDIR /app

COPY --chown=10001:10001 ${JAR_FILE} app.jar

USER 10001:10001

ENTRYPOINT ["java", "-jar", "/app/app.jar"]