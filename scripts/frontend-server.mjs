import https from 'node:https';
import { readFileSync, statSync } from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('../', import.meta.url));
const certificate = readFileSync(path.join(root, '.runtime/tls/server.crt'));
const types = { '.html': 'text/html; charset=utf-8', '.css': 'text/css', '.js': 'text/javascript', '.svg': 'image/svg+xml', '.yml': 'application/yaml' };
https.createServer({ key: readFileSync(path.join(root, '.runtime/tls/server.key')), cert: certificate }, (req, res) => {
  const url = new URL(req.url, 'https://localhost:8443');
  const isWorkers = /^\/api\/v1\/(workers|organizations)(\/|$)/
      .test(url.pathname);
  if (isWorkers || url.pathname.startsWith('/hr/')) {
    const upstream = https.request({ hostname: 'localhost', port: isWorkers ? 8444 : 8543, path: req.url, method: req.method, ca: certificate, headers: { ...req.headers, host: `localhost:${isWorkers ? 8444 : 8543}` }, timeout: 15000 }, response => {
      res.writeHead(response.statusCode, response.headers);
      response.pipe(res);
    });
    upstream.on('timeout', () => upstream.destroy(new Error('Upstream timeout')));
    upstream.on('error', () => {
      if (res.headersSent) return res.destroy();
      res.writeHead(503, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ status: 503, message: 'Сервис недоступен' }));
    });
    req.pipe(upstream);
    return;
  }
  try {
    const docs = url.pathname.startsWith('/docs/');
    const base = docs ? path.join(root, 'docs') : path.join(root, 'frontend');
    const relative = decodeURIComponent(docs ? url.pathname.slice(6) : url.pathname.slice(1)) || 'index.html';
    const file = path.resolve(base, relative);
    if (!file.startsWith(base + path.sep) || !statSync(file).isFile()) throw new Error('Not found');
    res.writeHead(200, { 'Content-Type': types[path.extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-store' });
    res.end(readFileSync(file));
  } catch {
    res.writeHead(404);
    res.end('Not found');
  }
}).listen(8443, '127.0.0.1', () => console.log('Client: https://localhost:8443'));
