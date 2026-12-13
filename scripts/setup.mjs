import { existsSync, mkdirSync, copyFileSync, writeFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import path from 'node:path';

const root = fileURLToPath(new URL('../', import.meta.url));
const runtime = path.join(root, '.runtime');
const run = (command, args) => execFileSync(command, args, { cwd: root, stdio: 'inherit', env: { ...process.env, LANG: 'en_US.UTF-8', LC_ALL: 'en_US.UTF-8' } });
for (const dir of ['downloads', 'logs', 'tls', 'payara/config']) mkdirSync(path.join(runtime, dir), { recursive: true });
const payara = path.join(runtime, 'downloads/payara-micro-6.2025.2.jar');
const wildflyZip = path.join(runtime, 'downloads/wildfly-33.0.0.Final.zip');
const wildfly = path.join(runtime, 'wildfly-33.0.0.Final');
if (!existsSync(payara)) run('curl', ['-fL', '--retry', '2', '-o', payara, 'https://repo.maven.apache.org/maven2/fish/payara/extras/payara-micro/6.2025.2/payara-micro-6.2025.2.jar']);
if (!existsSync(wildflyZip)) run('curl', ['-fL', '--retry', '2', '-o', wildflyZip, 'https://github.com/wildfly/wildfly/releases/download/33.0.0.Final/wildfly-33.0.0.Final.zip']);
if (!existsSync(wildfly)) run('unzip', ['-q', wildflyZip, '-d', runtime]);
const tls = path.join(runtime, 'tls');
if (!existsSync(path.join(tls, 'server.p12'))) {
  run('openssl', ['req', '-x509', '-newkey', 'rsa:2048', '-sha256', '-nodes', '-days', '365', '-subj', '/CN=localhost', '-addext', 'subjectAltName=DNS:localhost,IP:127.0.0.1', '-keyout', path.join(tls, 'server.key'), '-out', path.join(tls, 'server.crt')]);
  run('openssl', ['pkcs12', '-export', '-name', 's1as', '-in', path.join(tls, 'server.crt'), '-inkey', path.join(tls, 'server.key'), '-out', path.join(tls, 'server.p12'), '-passout', 'pass:changeit']);
}
if (!existsSync(path.join(tls, 'truststore.p12'))) run('keytool', ['-importcert', '-noprompt', '-alias', 'local-soa', '-file', path.join(tls, 'server.crt'), '-keystore', path.join(tls, 'truststore.p12'), '-storetype', 'PKCS12', '-storepass', 'changeit']);
copyFileSync(path.join(tls, 'server.p12'), path.join(runtime, 'payara/config/keystore.p12'));

// Configure the local WildFly instance offline.
const cli = path.join(runtime, 'configure-wildfly.cli');
writeFileSync(cli, [
  'embed-server --server-config=standalone.xml --std-out=echo',
  'batch',
  '/subsystem=remoting/http-connector=http-remoting-connector:write-attribute(name=connector-ref,value=https)',
  '/subsystem=undertow/server=default-server/http-listener=default:remove',
  `/subsystem=elytron/key-store=applicationKS:write-attribute(name=path,value="${path.join(tls, 'server.p12')}")`,
  '/subsystem=elytron/key-store=applicationKS:undefine-attribute(name=relative-to)',
  '/subsystem=elytron/key-store=applicationKS:write-attribute(name=type,value=PKCS12)',
  '/subsystem=elytron/key-store=applicationKS:write-attribute(name=credential-reference,value={clear-text=changeit})',
  '/subsystem=elytron/key-manager=applicationKM:write-attribute(name=credential-reference,value={clear-text=changeit})',
  '/subsystem=elytron/key-manager=applicationKM:undefine-attribute(name=generate-self-signed-certificate-host)',
  '/subsystem=jmx/remoting-connector=jmx:remove',
  '/subsystem=metrics:remove',
  '/subsystem=health:remove',
  '/subsystem=deployment-scanner/scanner=default:remove',
  '/core-service=management/management-interface=http-interface:remove',
  'run-batch',
  'stop-embedded-server', ''
].join('\n'));
if (!existsSync(path.join(runtime, 'wildfly-configured'))) {
  const original = execFileSync('unzip', ['-p', wildflyZip, 'wildfly-33.0.0.Final/standalone/configuration/standalone.xml']);
  writeFileSync(path.join(wildfly, 'standalone/configuration/standalone.xml'), original);
  run(path.join(wildfly, 'bin/jboss-cli.sh'), [`--file=${cli}`]);
  writeFileSync(path.join(runtime, 'wildfly-configured'), 'HTTPS only\n');
}
console.log('Local runtimes and TLS prepared. Next: mvn clean package && npm start');
