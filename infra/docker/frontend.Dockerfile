FROM node:22-bookworm-slim

WORKDIR /app

COPY --chown=node:node frontend/ frontend/
COPY --chown=node:node docs/ docs/
COPY --chown=node:node scripts/frontend-server.mjs scripts/frontend-server.mjs

ENV BIND_ADDRESS=0.0.0.0
ENV TLS_DIR=/tls

USER node

EXPOSE 8443

ENTRYPOINT ["node", "scripts/frontend-server.mjs"]