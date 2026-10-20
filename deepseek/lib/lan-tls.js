// lan-tls.js — 局域网扫码配对接入（自签 CA + 自带 TLS 端口）
//
// 为什么要有这个：公网那条路要经过 frp + nginx + gate 三道，用户自己装机时未必有域名；
// 局域网直连更简单，但明文 HTTP 在店铺/公共 WiFi 上会被抓包（配对码和长期令牌都会漏），
// 所以这里自己签一套证书，把配对和长连接都放进 TLS。
//
// 设计要点：
// 1. 证书用纯 JS（node-forge）生成 —— 不依赖 openssl，Linux/macOS/Windows 行为一致。
// 2. CA 只签一次、长期有效；服务器证书每次启动按**当前网卡 IP** 重签（内网 IP 变了自动跟上，
//    手机上只要装过一次 CA，换 IP 不用重装任何东西）。
// 3. 只监听 /companion/public/* 和 /companion/ws，其余路径一律 404 —— 不把 DSH 本体暴露到局域网。
// 4. 另开一个**明文 HTTP 小端口**专门发 CA 证书：手机浏览器要下载 CA 时装还没装，走 https 会先报证书错误，
//    走 http 才能一次下完。
import { networkInterfaces, hostname } from "node:os";
import { createServer as createHttpsServer } from "node:https";
import { createServer as createHttpServer, request as httpRequest } from "node:http";
import { mkdir, readFile, writeFile, chmod } from "node:fs/promises";
import { existsSync } from "node:fs";
import { join } from "node:path";
import forge from "node-forge";

const CA_DAYS = 3650;        // CA 十年，手机上装一次就够
const SERVER_DAYS = 825;     // 服务器证书按业界上限
const KEY_BITS = 2048;

const CA_CERT_FILE = "ca.crt.pem";
const CA_KEY_FILE = "ca.key.pem";
const SERVER_CERT_FILE = "server.crt.pem";
const SERVER_KEY_FILE = "server.key.pem";
const SERVER_META_FILE = "server.meta.json";

/** 当前机器所有对外的 IPv4（排除回环）。 */
export function localIPv4s() {
  const out = [];
  const all = networkInterfaces();
  for (const name of Object.keys(all)) {
    for (const item of all[name] ?? []) {
      if (item.family !== "IPv4" || item.internal) continue;
      if (out.includes(item.address)) continue;
      out.push(item.address);
    }
  }
  return out.sort();
}

function altNamesFor(ips) {
  const names = [
    { type: 2, value: "localhost" },
    { type: 2, value: hostname() },
    { type: 7, ip: "127.0.0.1" },
  ];
  for (const ip of ips) names.push({ type: 7, ip });
  return names;
}

function newSerial() {
  return "01" + Date.now().toString(16) + Math.floor(Math.random() * 0xffff).toString(16);
}

function makeCa() {
  const keys = forge.pki.rsa.generateKeyPair(KEY_BITS);
  const cert = forge.pki.createCertificate();
  cert.publicKey = keys.publicKey;
  cert.serialNumber = newSerial();
  cert.validity.notBefore = new Date(Date.now() - 24 * 3600 * 1000);
  cert.validity.notAfter = new Date(Date.now() + CA_DAYS * 24 * 3600 * 1000);
  const subject = [
    { name: "commonName", value: "DSH Companion LAN CA" },
    { name: "organizationName", value: "dsh-companion" },
  ];
  cert.setSubject(subject);
  cert.setIssuer(subject);
  cert.setExtensions([
    { name: "basicConstraints", cA: true, critical: true },
    { name: "keyUsage", keyCertSign: true, cRLSign: true, critical: true },
    { name: "subjectKeyIdentifier" },
  ]);
  cert.sign(keys.privateKey, forge.md.sha256.create());
  return {
    certPem: forge.pki.certificateToPem(cert),
    keyPem: forge.pki.privateKeyToPem(keys.privateKey),
  };
}

function makeServerCert(caCertPem, caKeyPem, ips) {
  const caCert = forge.pki.certificateFromPem(caCertPem);
  const caKey = forge.pki.privateKeyFromPem(caKeyPem);
  const keys = forge.pki.rsa.generateKeyPair(KEY_BITS);
  const cert = forge.pki.createCertificate();
  cert.publicKey = keys.publicKey;
  cert.serialNumber = newSerial();
  cert.validity.notBefore = new Date(Date.now() - 24 * 3600 * 1000);
  cert.validity.notAfter = new Date(Date.now() + SERVER_DAYS * 24 * 3600 * 1000);
  cert.setSubject([{ name: "commonName", value: hostname() }]);
  cert.setIssuer(caCert.subject.attributes);
  cert.setExtensions([
    { name: "basicConstraints", cA: false },
    { name: "keyUsage", digitalSignature: true, keyEncipherment: true, critical: true },
    { name: "extKeyUsage", serverAuth: true },
    { name: "subjectAltName", altNames: altNamesFor(ips) },
  ]);
  cert.sign(caKey, forge.md.sha256.create());
  return {
    certPem: forge.pki.certificateToPem(cert),
    keyPem: forge.pki.privateKeyToPem(keys.privateKey),
  };
}

/**
 * 准备证书：CA 没有就签一个；服务器证书的 SAN 不覆盖当前 IP 就重签。
 * 返回 { caCertPath, ips, regenerated }。
 */
export async function ensureMaterial(dir, log = () => {}) {
  await mkdir(dir, { recursive: true, mode: 0o700 });
  await chmod(dir, 0o700).catch(() => {});
  const p = (f) => join(dir, f);
  const ips = localIPv4s();

  if (!existsSync(p(CA_CERT_FILE)) || !existsSync(p(CA_KEY_FILE))) {
    const ca = makeCa();
    await writeFile(p(CA_CERT_FILE), ca.certPem, { mode: 0o644 });
    await writeFile(p(CA_KEY_FILE), ca.keyPem, { mode: 0o600 });
    await chmod(p(CA_KEY_FILE), 0o600).catch(() => {});
    log(`[dsh-companion] LAN CA created (${p(CA_CERT_FILE)})`);
  }

  let covered = [];
  if (existsSync(p(SERVER_META_FILE))) {
    try {
      const meta = JSON.parse(await readFile(p(SERVER_META_FILE), "utf8"));
      if (Array.isArray(meta?.ips)) covered = meta.ips;
    } catch { /* 元数据坏了就当没覆盖，重签 */ }
  }
  const missing = ips.filter((ip) => !covered.includes(ip));
  const haveServer = existsSync(p(SERVER_CERT_FILE)) && existsSync(p(SERVER_KEY_FILE));
  if (!haveServer || missing.length > 0) {
    const caCertPem = await readFile(p(CA_CERT_FILE), "utf8");
    const caKeyPem = await readFile(p(CA_KEY_FILE), "utf8");
    const server = makeServerCert(caCertPem, caKeyPem, ips);
    await writeFile(p(SERVER_CERT_FILE), server.certPem, { mode: 0o644 });
    await writeFile(p(SERVER_KEY_FILE), server.keyPem, { mode: 0o600 });
    await chmod(p(SERVER_KEY_FILE), 0o600).catch(() => {});
    await writeFile(p(SERVER_META_FILE), JSON.stringify({ ips, at: new Date().toISOString() }, null, 2), { mode: 0o600 });
    log(`[dsh-companion] LAN server cert issued for ${ips.join(", ") || "(no lan ip)"}`);
  }
  return { caCertPath: p(CA_CERT_FILE), ips, regenerated: !haveServer || missing.length > 0 };
}

/** 只允许这两类路径穿过局域网端口 —— 别把 DSH 本体暴露出去。 */
function pathAllowed(pathname) {
  return pathname.startsWith("/companion/public/") || pathname === "/companion/ws";
}

function forwardHeaders(req) {
  const headers = { ...req.headers };
  headers["x-forwarded-proto"] = "https";
  headers["x-forwarded-host"] = req.headers.host ?? "";
  const prior = req.socket?.remoteAddress ?? "";
  headers["x-forwarded-for"] = req.headers["x-forwarded-for"]
    ? `${req.headers["x-forwarded-for"]}, ${prior}`
    : prior;
  return headers;
}

/**
 * 起局域网端口。
 * httpsPort：TLS 端口，只转发 /companion/public/* 和 /companion/ws 到 upstreamPort
 * httpPort ：明文端口，只发 CA 证书（手机浏览器下载用）
 */
export async function startLanAccess(options) {
  const {
    dir,
    upstreamPort = 3081,
    httpsPort = 3083,
    httpPort = 3084,
    log = () => {},
  } = options;

  const { caCertPath, ips } = await ensureMaterial(dir, log);
  const caPem = await readFile(caCertPath, "utf8");

  const httpsServer = createHttpsServer({
    key: await readFile(join(dir, SERVER_KEY_FILE), "utf8"),
    cert: await readFile(join(dir, SERVER_CERT_FILE), "utf8"),
  }, (req, res) => {
    let pathname = "/";
    try { pathname = new URL(req.url, "https://lan").pathname; } catch { /* 保持默认 */ }
    if (!pathAllowed(pathname)) {
      res.writeHead(404, { "content-type": "text/plain; charset=utf-8" });
      res.end("not found\n");
      return;
    }
    const upstream = httpRequest({
      host: "127.0.0.1",
      port: upstreamPort,
      method: req.method,
      path: req.url,
      headers: forwardHeaders(req),
    }, (up) => {
      res.writeHead(up.statusCode ?? 502, up.headers);
      up.pipe(res);
    });
    upstream.on("error", (error) => {
      log(`[dsh-companion] LAN proxy error: ${error.message}`);
      if (!res.headersSent) res.writeHead(502, { "content-type": "application/json" });
      res.end(JSON.stringify({ ok: false, error: "upstream_unreachable" }));
    });
    req.pipe(upstream);
  });

  // WebSocket 升级同样只放行 /companion/ws
  httpsServer.on("upgrade", (req, socket, head) => {
    let pathname = "/";
    try { pathname = new URL(req.url, "https://lan").pathname; } catch { /* 保持默认 */ }
    if (!pathAllowed(pathname)) { socket.destroy(); return; }
    const upstream = httpRequest({
      host: "127.0.0.1",
      port: upstreamPort,
      method: req.method,
      path: req.url,
      headers: forwardHeaders(req),
    });
    upstream.on("upgrade", (up, upSocket, upHead) => {
      const lines = [`HTTP/1.1 ${up.statusCode} ${up.statusMessage}`];
      for (let i = 0; i < up.rawHeaders.length; i += 2) {
        lines.push(`${up.rawHeaders[i]}: ${up.rawHeaders[i + 1]}`);
      }
      socket.write(lines.join("\r\n") + "\r\n\r\n");
      if (upHead?.length) upSocket.unshift(upHead);
      if (head?.length) upSocket.write(head);
      upSocket.pipe(socket);
      socket.pipe(upSocket);
      const bye = () => { upSocket.destroy(); socket.destroy(); };
      upSocket.on("error", bye);
      socket.on("error", bye);
      upSocket.on("close", bye);
      socket.on("close", bye);
    });
    upstream.on("error", () => socket.destroy());
    upstream.end();
  });

  const httpServer = createHttpServer((req, res) => {
    let pathname = "/";
    try { pathname = new URL(req.url, "http://lan").pathname; } catch { /* 保持默认 */ }
    if (pathname === "/companion/ca.crt" || pathname === "/companion/ca") {
      res.writeHead(200, {
        "content-type": "application/x-x509-ca-cert",
        "content-disposition": 'attachment; filename="dsh-companion-ca.crt"',
        "cache-control": "no-store",
      });
      res.end(caPem);
      return;
    }
    res.writeHead(404, { "content-type": "text/plain; charset=utf-8" });
    res.end("not found\n");
  });

  const listen = (server, port) => new Promise((resolve, reject) => {
    server.once("error", reject);
    server.listen(port, "0.0.0.0", () => resolve(undefined));
  });

  await listen(httpsServer, httpsPort);
  // 第二个端口起不来就把第一个也关掉再抛：否则 reject 之后调用方拿不到句柄，
  // 3083 会一直挂着没人能 stop。
  try {
    await listen(httpServer, httpPort);
  } catch (error) {
    httpsServer.close();
    throw error;
  }
  log(`[dsh-companion] LAN access on https://<lan-ip>:${httpsPort} (pairing)`
    + ` and http://<lan-ip>:${httpPort}/companion/ca.crt (CA download)`);

  return {
    ips,
    httpsPort,
    httpPort,
    lanBaseUrl: (ip) => `https://${ip}:${httpsPort}`,
    caUrl: (ip) => `http://${ip}:${httpPort}/companion/ca.crt`,
    stop: () => { httpsServer.close(); httpServer.close(); },
  };
}