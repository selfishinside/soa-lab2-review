FROM eclipse-temurin:17-jdk-jammy

RUN groupadd -g 10001 mule \
    && useradd -u 10001 -g 10001 -m mule \
    && mkdir -p /opt/mule /app

COPY .runtime/downloads/mule-standalone-4.12.0.tar.gz /tmp/mule.tar.gz

RUN tar -xzf /tmp/mule.tar.gz \
    -C /opt/mule --strip-components=1 \
    && sed -i \
        -e 's/^wrapper.java.initmemory=.*/wrapper.java.initmemory=128/' \
        -e 's/^wrapper.java.maxmemory=.*/wrapper.java.maxmemory=512/' \
        /opt/mule/conf/wrapper.conf \
    && rm /tmp/mule.tar.gz \
    && chown -R 10001:10001 /opt/mule /app

COPY --chown=10001:10001 .runtime/lab4-mule/mule-esb-kernel.jar /app/mule-esb.jar
COPY --chmod=755 infra/docker/mule-entrypoint.sh /app/entrypoint.sh

ENV MULE_HOME=/opt/mule

USER 10001:10001

EXPOSE 8081

ENTRYPOINT ["/app/entrypoint.sh"]
