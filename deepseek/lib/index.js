import { hostname } from "node:os";
import QRCode from "qrcode";
import { ensureStoreReady } from "./store.js";
import {
  createPairCode,
  beginPairClaim,
  approveClaim,
  rejectClaim,
  listPendingClaims,
  claimStatus,
  listDevices,
  pendingCount,
  revokeDevice,
} from "./pairing.js";
import { CompanionHub } from "./hub.js";

export const name = "dsh-companion";
export const inject = ["webServer", "connection", "sessionController", "workspaceRegistry"];

const VERSION = "0.1.0";
/** 对外可达的基础地址：profile 配置 > 环境变量 > 按请求头推断。 */
const PUBLIC_BASE_URL_CONFIG_KEY = "publicBaseUrl";
const PUBLIC_BASE_URL_ENV = "DSH_COMPANION_PUBLIC_URL";
const CLAIM_LIMIT = 10;
const STATUS_LIMIT = 120;
const CLAIM_WINDOW_MS = 60_000;

const claimBuckets = new Map();
const statusBuckets = new Map();

function json(res, status, body) {
  res.writeHead(status, {
    "content-type": "application/json; charset=utf-8",
    "cache-control": "no-store",
  });
  res.end(JSON.stringify(body));
}

async function readJson(req, limit = 64 * 1024) {
  const chunks = [];
  let size = 0;
  for await (const chunk of req) {
    size += chunk.length;
    if (size > limit) throw new Error("body too large");
    chunks.push(Buffer.from(chunk));
  }
  const text = Buffer.concat(chunks).toString("utf8");
  return text.trim() === "" ? {} : JSON.parse(text);
}

function adminRejected(ctx, req) {
  try {
    const connection = ctx.get("connection");
    if (connection === undefined || typeof connection.requestRejection !== "function") return 503;
    return connection.requestRejection(req);
  } catch {
    return 503;
  }
}

function clientIp(req) {
  const real = req.headers["x-real-ip"];
  if (typeof real === "string" && real.trim() !== "") return real.trim();
  return req.socket?.remoteAddress ?? "unknown";
}

/** 去掉首尾空白与末尾斜杠；非字符串或空串返回空串（= 未配置）。 */
function normalizeBaseUrl(value) {
  if (typeof value !== "string") return "";
  let text = value.trim();
  while (text.endsWith("/")) text = text.slice(0, -1);
  return text;
}

/** 没有显式配置时，从请求头还原外部可达地址（反代需带 X-Forwarded-*）。 */
function baseUrlFromRequest(req) {
  if (req === null || req === undefined) return "";
  const first = (value) => {
    const raw = Array.isArray(value) ? value[0] : value;
    return String(raw ?? "").split(",")[0].trim();
  };
  const host = first(req.headers?.["x-forwarded-host"]) || first(req.headers?.host);
  if (host === "") return "";
  const proto = first(req.headers?.["x-forwarded-proto"]).toLowerCase()
    || (req.socket?.encrypted === true ? "https" : "http");
  if (proto !== "http" && proto !== "https") return "";
  return normalizeBaseUrl(`${proto}://${host}`);
}

function allowRate(map, ip, limit) {
  const now = Date.now();
  if (map.size > 1000) {
    for (const [key, bucket] of map) {
      if (bucket.resetAt <= now) map.delete(key);
    }
    while (map.size > 1000) {
      const oldest = map.keys().next().value;
      if (oldest === undefined) break;
      map.delete(oldest);
    }
  }
  const bucket = map.get(ip);
  if (bucket === undefined || bucket.resetAt <= now) {
    map.set(ip, { count: 1, resetAt: now + CLAIM_WINDOW_MS });
    return true;
  }
  bucket.count += 1;
  return bucket.count <= limit;
}

function allowClaim(ip) {
  return allowRate(claimBuckets, ip, CLAIM_LIMIT);
}

function allowStatus(ip) {
  return allowRate(statusBuckets, ip, STATUS_LIMIT);
}

export function apply(ctx, config) {
  console.log(`[dsh-companion] applying v${VERSION}`);
  const configuredBaseUrl = normalizeBaseUrl(config?.[PUBLIC_BASE_URL_CONFIG_KEY])
    || normalizeBaseUrl(process.env[PUBLIC_BASE_URL_ENV]);
  const resolveBaseUrl = (req) => configuredBaseUrl !== "" ? configuredBaseUrl : baseUrlFromRequest(req);
  if (configuredBaseUrl !== "") {
    console.log(`[dsh-companion] public base url: ${configuredBaseUrl}`);
  } else {
    console.log(`[dsh-companion] public base url: derived from request headers`
      + ` (set ${PUBLIC_BASE_URL_ENV} or config.${PUBLIC_BASE_URL_CONFIG_KEY} to pin it)`);
  }
  const hub = new CompanionHub(ctx, resolveBaseUrl);

  ctx.effect(() => {
    const disposers = [];

    disposers.push(ctx.webServer.registerUpgrade({
      path: "/companion/ws",
      handler: (req, socket, head) => hub.handleUpgrade(req, socket, head),
    }));

    disposers.push(ctx.on("approval/request", (request, next) => hub.handleApproval(request, next), { prepend: true }));

    disposers.push(ctx.webServer.register({
      kind: "exact",
      path: "/companion/admin/ping",
      handler: (req, res) => json(res, 200, {
        ok: true,
        plugin: name,
        version: VERSION,
        at: new Date().toISOString(),
      }),
    }));

    disposers.push(ctx.webServer.register({
      kind: "exact",
      path: "/companion/admin/status",
      handler: async (req, res) => {
        const rej = adminRejected(ctx, req);
        if (rej !== undefined) return json(res, rej, { error: "forbidden" });
        await ensureStoreReady();
        json(res, 200, {
          ok: true,
          version: VERSION,
          publicBaseUrl: resolveBaseUrl(req) || null,
          server: hostname(),
          devices: listDevices(),
          pendingPairs: pendingCount(),
        });
      },
    }));

    disposers.push(ctx.webServer.register({
      kind: "exact",
      path: "/companion/admin/pair/start",
      handler: async (req, res) => {
        const rej = adminRejected(ctx, req);
        if (rej !== undefined) return json(res, rej, { error: "forbidden" });
        if (req.method !== "POST") return json(res, 405, { error: "method not allowed" });
        const baseUrl = resolveBaseUrl(req);
        if (baseUrl === "") {
          return json(res, 409, { ok: false, error: "public_base_url_unconfigured" });
        }
        await ensureStoreReady();
        const { code, expiresAt } = createPairCode();
        const url = `dsh1://pair?u=${encodeURIComponent(baseUrl)}&c=${code}&n=${encodeURIComponent(hostname())}`;
        const svg = await QRCode.toString(url, {
          type: "svg",
          margin: 1,
          width: 240,
          errorCorrectionLevel: "M",
        });
        json(res, 200, { ok: true, code, url, svg, expiresAt });
      },
    }));

    disposers.push(ctx.webServer.register({
      kind: "prefix",
      path: "/companion/admin/devices",
      handler: async (req, res) => {
        const rej = adminRejected(ctx, req);
        if (rej !== undefined) return json(res, rej, { error: "forbidden" });
        if (req.method !== "POST") return json(res, 405, { error: "method not allowed" });
        const parts = new URL(req.url, "http://localhost").pathname.split("/").filter(Boolean);
        if (parts.length !== 5 || parts[4] !== "revoke") {
          return json(res, 404, { error: "not found" });
        }
        await ensureStoreReady();
        const ok = await revokeDevice(decodeURIComponent(parts[3]));
        json(res, ok ? 200 : 404, { ok });
      },
    }));

    disposers.push(ctx.webServer.register({
      kind: "prefix",
      path: "/companion/admin/pair/claims",
      handler: async (req, res) => {
        const rej = adminRejected(ctx, req);
        if (rej !== undefined) return json(res, rej, { error: "forbidden" });
        await ensureStoreReady();
        const parts = new URL(req.url, "http://localhost").pathname.split("/").filter(Boolean);
        if (req.method === "GET" && parts.length === 4) {
          return json(res, 200, { ok: true, claims: listPendingClaims() });
        }
        if (req.method !== "POST") return json(res, 405, { error: "method not allowed" });
        if (parts.length !== 6) return json(res, 404, { ok: false, error: "not_found" });
        const claimId = decodeURIComponent(parts[4]);
        if (parts[5] === "approve") {
          const result = await approveClaim(claimId);
          if (result === null) return json(res, 404, { ok: false, error: "not_pending" });
          return json(res, 200, { ok: true, ...result });
        }
        if (parts[5] === "reject") {
          const ok = await rejectClaim(claimId);
          if (!ok) return json(res, 404, { ok: false, error: "not_pending" });
          return json(res, 200, { ok: true });
        }
        return json(res, 404, { ok: false, error: "not_found" });
      },
    }));

    disposers.push(ctx.webServer.register({
      kind: "exact",
      path: "/companion/public/ping",
      handler: (req, res) => json(res, 200, { ok: true, version: VERSION }),
    }));

    disposers.push(ctx.webServer.register({
      kind: "exact",
      path: "/companion/public/pair/claim",
      handler: async (req, res) => {
        if (req.method !== "POST") return json(res, 405, { error: "method not allowed" });
        const ip = clientIp(req);
        if (!allowClaim(ip)) return json(res, 429, { ok: false, error: "rate_limited" });
        let body;
        try {
          body = await readJson(req, 16 * 1024);
        } catch {
          return json(res, 400, { ok: false, error: "bad_request" });
        }
        await ensureStoreReady();
        const result = await beginPairClaim(body.code, body.deviceName, ip);
        if (!result.ok) {
          const status = result.error === "too_many_pending" ? 409 : 400;
          return json(res, status, { ok: false, error: result.error });
        }
        const baseUrl = resolveBaseUrl(req);
        json(res, 200, {
          ok: true,
          pending: true,
          claimId: result.claimId,
          claimSecret: result.claimSecret,
          expiresAt: result.expiresAt,
          ...(baseUrl === "" ? {} : { baseUrl }),
          server: { name: hostname(), version: VERSION },
        });
      },
    }));

    disposers.push(ctx.webServer.register({
      kind: "exact",
      path: "/companion/public/pair/status",
      handler: async (req, res) => {
        if (req.method !== "POST") return json(res, 405, { error: "method not allowed" });
        const ip = clientIp(req);
        if (!allowStatus(ip)) return json(res, 429, { ok: false, error: "rate_limited" });
        let body;
        try {
          body = await readJson(req, 16 * 1024);
        } catch {
          return json(res, 400, { ok: false, error: "bad_request" });
        }
        await ensureStoreReady();
        const result = claimStatus(body.claimId, body.claimSecret);
        if (!result.ok) {
          const status = result.error === "expired" ? 404 : 403;
          return json(res, status, { ok: false, error: result.error });
        }
        if (result.status === "pending") {
          return json(res, 200, { ok: true, status: "pending", expiresAt: result.expiresAt });
        }
        const baseUrl = resolveBaseUrl(req);
        json(res, 200, {
          ok: true,
          status: "approved",
          ...(baseUrl === "" ? {} : { baseUrl }),
          deviceId: result.deviceId,
          deviceToken: result.deviceToken,
          deviceName: result.deviceName,
          server: { name: hostname(), version: VERSION },
        });
      },
    }));

    // 观察审批事件，确认 prepend 生效；后续在这里接手机审批。
    disposers.push(() => hub.dispose());

    return () => {
      for (const dispose of disposers.splice(0)) {
        try { dispose(); } catch { /* ignore */ }
      }
    };
  }, "dsh-companion: routes");
}
