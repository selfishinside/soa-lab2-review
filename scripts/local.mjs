import { existsSync, readFileSync, writeFileSync, openSync, closeSync, unlinkSync, copyFileSync, mkdirSync } from 'node:fs';
import { spawn, execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import path from 'node:path';
import net from 'node:net';
import https from 'node:https';
import os from 'node:os';
import { createHash, randomBytes } from 'node:crypto';

const root = fileURLToPath(new URL('../', import.meta.url));
const runtime = path.join(root, '.runtime');
const pidFile = path.join(runtime, 'processes.json');
const unpackDir = path.join(os.tmpdir(), 'soa-payara-' + createHash('sha256').update(root).digest('hex').slice(0, 12));
const sleep = ms => new Promise(resolve => setTimeout(resolve, ms));
function alive(pid) { try { process.kill(pid, 0); return true; } catch { return false; } }
async function stop() {
  if (!existsSync(pidFile)) return console.log('Local services are stopped.');
  const pids = JSON.parse(readFileSync(pidFile));
  for (const { pid } of pids.reverse()) {
    if (!alive(pid)) continue;
    try { process.kill(-pid, 'SIGTERM'); } catch { process.kill(pid, 'SIGTERM'); }
    for (let i = 0; i < 100 && alive(pid); i++) await sleep(100);
  }
  unlinkSync(pidFile);
  console.log('Local services stopped. Data preserved in PostgreSQL.');
}
async function assertPortFree(port) {
  await new Promise((resolve, reject) => {
    const server = net.createServer();
    server.once('error', () => reject(new Error(`Port ${port} is in use; no existing processes were stopped.`)));
    server.listen(port, '127.0.0.1', () => server.close(resolve));
  });
}
async function ready(url, expected) {
  const ca = readFileSync(path.join(runtime, 'tls/server.crt'));
  for (let i = 0; i < 180; i++) {
    const status = await new Promise(resolve => {
      const req = https.get(url, { ca, timeout: 1000 }, res => { res.resume(); resolve(res.statusCode); });
      req.on('error', () => resolve(0));
      req.on('timeout', () => req.destroy());
    });
    if (status === expected) return;
    await sleep(1000);
  }
  throw new Error(`Service not ready: ${url}. See .runtime/logs.`);
}
if (process.argv[2] === 'stop') {
  await stop();
} else if (process.argv[2] === 'start') {
  if (existsSync(pidFile)) throw new Error('Run npm stop before starting again.');
  for (const port of [8181, 8543, 8443]) await assertPortFree(port);
  const wildfly = path.join(runtime, 'wildfly-33.0.0.Final');
  const workersWar = path.join(root, 'workers-service/target/workers.war');
  const hrWar = path.join(root, 'hr-service/target/hr.war');
  if (![workersWar, hrWar, path.join(runtime, 'wildfly-configured')].every(existsSync)) throw new Error('Run npm run setup and mvn clean package first.');
  const tokenFile = path.join(runtime, 'internal-token');
  let token = process.env.WORKERS_INTERNAL_TOKEN?.trim();
  if (!token) {
    if (!existsSync(tokenFile)) writeFileSync(tokenFile, randomBytes(32).toString('hex'), { mode: 0o600, flag: 'wx' });
    token = readFileSync(tokenFile, 'utf8').trim();
  }
  if (!token || token === 'local-development-token') throw new Error('Set a private internal token.');
  const deployCli = path.join(runtime, 'deploy-hr.cli');

  writeFileSync(deployCli, [
    'embed-server --server-config=standalone.xml --std-out=echo',
    `deploy "${hrWar}" --force`,
    'stop-embedded-server',
    ''
  ].join('\n'));

  execFileSync(
      path.join(wildfly, 'bin/jboss-cli.sh'),
      [`--file=${deployCli}`],
      { cwd: root, stdio: 'inherit' }
  );
  const entries = [];
  const start = (name, command, args, extraEnv = {}) => {
    const log = openSync(path.join(runtime, `logs/${name}.log`), 'a');
    const child = spawn(command, args, { cwd: root, env: { ...process.env, LANG: 'en_US.UTF-8', LC_ALL: 'en_US.UTF-8', ...(name === 'frontend' ? {} : { WORKERS_INTERNAL_TOKEN: token }), ...extraEnv }, detached: true, stdio: ['ignore', log, log] });
    closeSync(log);
    child.unref();
    entries.push({ name, pid: child.pid });
    writeFileSync(pidFile, JSON.stringify(entries));
  };
  try {
    mkdirSync(unpackDir, { recursive: true });
    const payaraRoot = path.join(unpackDir, `domain-${Date.now()}`);
    mkdirSync(path.join(payaraRoot, 'config'), { recursive: true });
    copyFileSync(path.join(runtime, 'tls/server.p12'), path.join(payaraRoot, 'config/keystore.p12'));
    const db = {
      host: process.env.WORKERS_DB_HOST || '127.0.0.1',
      port: process.env.WORKERS_DB_PORT || '5432',
      name: process.env.WORKERS_DB_NAME || 'soa',
      user: process.env.WORKERS_DB_USER || 'soa',
      password: process.env.WORKERS_DB_PASSWORD || 'soa'
    };
    const driver = path.join(root, 'workers-service/target/workers/WEB-INF/lib/postgresql-42.7.5.jar');
    if (!existsSync(driver)) throw new Error('PostgreSQL JDBC driver is missing. Run mvn package first.');
    const preboot = path.join(runtime, `payara-preboot-${Date.now()}.txt`);
    writeFileSync(preboot, [
      'set configs.config.server-config.network-config.network-listeners.network-listener.http-listener.enabled=false',
      'set configs.config.server-config.network-config.network-listeners.network-listener.https-listener.address=127.0.0.1',
      'create-jdbc-connection-pool --datasourceclassname org.postgresql.ds.PGSimpleDataSource --restype javax.sql.DataSource --isolationlevel read-committed workersPool',
      `set resources.jdbc-connection-pool.workersPool.property.serverName=${db.host}`,
      `set resources.jdbc-connection-pool.workersPool.property.portNumber=${db.port}`,
      `set resources.jdbc-connection-pool.workersPool.property.databaseName=${db.name}`,
      `set resources.jdbc-connection-pool.workersPool.property.user=${db.user}`,
      `set resources.jdbc-connection-pool.workersPool.property.password=${db.password}`,
      'create-jdbc-resource --connectionpoolid workersPool jdbc/WorkersDS',
      ''
    ].join('\n'));
    start('workers', 'java', ['-Xmx384m', '-Dfile.encoding=UTF-8', '-jar', path.join(runtime, 'downloads/payara-micro-6.2025.2.jar'), '--rootdir', payaraRoot, '--sslport', '8181', '--nohazelcast', '--disablephonehome', '--addLibs', driver, '--prebootcommandfile', preboot, '--deploy', workersWar, '--contextroot', '/']);
    start('hr', path.join(wildfly, 'bin/standalone.sh'), ['-b', '127.0.0.1', '-Djboss.https.port=8543', '-Dworkers.base.url=https://localhost:8181/api/v1', `-Dworkers.truststore=${path.join(runtime, 'tls/truststore.p12')}`, '-Dworkers.truststore.password=changeit'], { JAVA_OPTS: '-Xms64m -Xmx384m -Dfile.encoding=UTF-8 -Djava.net.preferIPv4Stack=true' });
    start('frontend', process.execPath, [path.join(root, 'scripts/frontend-server.mjs')]);
    await ready('https://localhost:8181/api/v1/workers', 200);
    await ready('https://localhost:8543/hr/index/1/1', 405);
    await ready('https://localhost:8443/', 200);
    console.log('Client: https://localhost:8443\nSwagger: https://localhost:8443/docs/\nWorkers: https://localhost:8181/api/v1\nHR: https://localhost:8543/hr');
  } catch (error) {
    await stop();
    throw error;
  }
} else throw new Error('Usage: node scripts/local.mjs start|stop');
