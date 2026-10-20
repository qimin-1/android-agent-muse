import { randomBytes, randomUUID, createHash, timingSafeEqual } from "node:crypto";
import { getState, save, audit } from "./store.js";

export const PAIR_TTL_MS = 5 * 60 * 1000;
export const CLAIM_TTL_MS = 3 * 60 * 1000;
const MAX_PENDING = 5;
const MAX_PENDING_CLAIMS = 5;
const MAX_ATTEMPTS = 5;
const lastSeenWrites = new Map();
const revokeListeners = new Set();

const pending = new Map();
const claims = new Map();

function sha256(value) {
  return createHash("sha256").update(value).digest("hex");
}

function sameHash(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  try {
    return timingSafeEqual(Buffer.from(a, "hex"), Buffer.from(b, "hex"));
  } catch {
    return false;
  }
}

function sanitizeName(name) {
  const text = typeof name === "string" ? name.replace(/[\u0000-\u001f\u007f]/g, "").trim() : "";
  return (text || "手机").slice(0, 80);
}

function cleanup() {
  const now = Date.now();
  for (const [hash, entry] of pending) {
    if (entry.expiresAt <= now || entry.used) pending.delete(hash);
  }
}

function cleanupClaims() {
  const now = Date.now();
  for (const [id, claim] of claims) {
    if (claim.expiresAt <= now) claims.delete(id);
  }
}

export function createPairCode() {
  cleanup();
  if (pending.size >= MAX_PENDING) {
    const oldest = [...pending.entries()].sort((a, b) => a[1].expiresAt - b[1].expiresAt)[0];
    if (oldest) pending.delete(oldest[0]);
  }
  const code = randomBytes(32).toString("base64url");
  const expiresAt = Date.now() + PAIR_TTL_MS;
  pending.set(sha256(code), { expiresAt, attempts: 0, used: false });
  return { code, expiresAt };
}

export function pendingCount() {
  cleanup();
  return pending.size;
}

/**
 * Consume one QR code and hold the device in a pending claim until the
 * computer operator approves it. No device or token exists yet.
 */
export async function beginPairClaim(code, deviceName, ip) {
  cleanup();
  if (typeof code !== "string" || code.length < 16) {
    await audit("pair.reject", { ip, reason: "malformed" });
    return { ok: false, error: "invalid_or_expired" };
  }
  const hash = sha256(code);
  const entry = pending.get(hash);
  if (entry === undefined || entry.used || entry.expiresAt <= Date.now()) {
    await audit("pair.reject", { ip, reason: "invalid_or_expired" });
    return { ok: false, error: "invalid_or_expired" };
  }
  entry.attempts += 1;
  if (entry.attempts > MAX_ATTEMPTS) {
    pending.delete(hash);
    await audit("pair.reject", { ip, reason: "too_many_attempts" });
    return { ok: false, error: "invalid_or_expired" };
  }

  cleanupClaims();
  if (claims.size >= MAX_PENDING_CLAIMS) {
    return { ok: false, error: "too_many_pending" };
  }

  entry.used = true;
  pending.delete(hash);
  const claimId = randomUUID();
  const claimSecret = randomBytes(32).toString("base64url");
  const now = Date.now();
  const claim = {
    id: claimId,
    secretHash: sha256(claimSecret),
    deviceName: sanitizeName(deviceName),
    ip: ip ?? null,
    createdAt: new Date(now).toISOString(),
    expiresAt: now + CLAIM_TTL_MS,
    status: "pending",
    deviceId: null,
    token: null,
  };
  claims.set(claimId, claim);
  await audit("pair.pending", { claimId, name: claim.deviceName, ip });
  return { ok: true, pending: true, claimId, claimSecret, expiresAt: claim.expiresAt };
}

export function listPendingClaims() {
  cleanupClaims();
  return [...claims.values()]
    .filter((claim) => claim.status === "pending")
    .sort((a, b) => b.expiresAt - a.expiresAt)
    .map((claim) => ({
      id: claim.id,
      deviceName: claim.deviceName,
      ip: claim.ip,
      createdAt: claim.createdAt,
      expiresAt: claim.expiresAt,
    }));
}

async function createDevice(deviceName, ip) {
  const deviceId = randomUUID();
  const token = randomBytes(32).toString("base64url");
  const now = new Date().toISOString();
  const device = {
    id: deviceId,
    name: sanitizeName(deviceName),
    tokenHash: sha256(token),
    createdAt: now,
    lastSeenAt: null,
    revokedAt: null,
    pairedFrom: ip ?? null,
  };
  getState().devices.push(device);
  await save();
  await audit("pair.ok", { deviceId, name: device.name, ip });
  return { deviceId, token, name: device.name };
}

export async function approveClaim(claimId) {
  cleanupClaims();
  const claim = claims.get(String(claimId));
  if (claim === undefined || claim.status !== "pending") return null;
  const device = await createDevice(claim.deviceName, claim.ip);
  claim.status = "approved";
  claim.deviceId = device.deviceId;
  claim.token = device.token;
  claim.approvedAt = Date.now();
  await audit("pair.approve", { claimId: claim.id, deviceId: device.deviceId, name: device.name, ip: claim.ip });
  return { deviceId: device.deviceId, name: device.name };
}

export async function rejectClaim(claimId) {
  cleanupClaims();
  const claim = claims.get(String(claimId));
  if (claim === undefined || claim.status !== "pending") return false;
  claim.status = "rejected";
  await audit("pair.reject", { claimId: claim.id, name: claim.deviceName, ip: claim.ip, reason: "operator" });
  return true;
}

/**
 * The phone proves it owns the claim with the one-time secret it got from the
 * claim call. An approved claim yields its token exactly once.
 */
export function claimStatus(claimId, claimSecret) {
  cleanupClaims();
  const claim = claims.get(String(claimId ?? ""));
  if (claim === undefined) return { ok: false, error: "expired" };
  if (!sameHash(sha256(String(claimSecret ?? "")), claim.secretHash)) return { ok: false, error: "invalid" };
  if (claim.expiresAt <= Date.now()) {
    claims.delete(claim.id);
    return { ok: false, error: "expired" };
  }
  if (claim.status === "pending") {
    return { ok: true, status: "pending", expiresAt: claim.expiresAt };
  }
  if (claim.status === "rejected") {
    claims.delete(claim.id);
    return { ok: false, error: "rejected" };
  }
  if (claim.status === "approved") {
    if (typeof claim.token !== "string" || claim.token === "") {
      claims.delete(claim.id);
      return { ok: false, error: "revoked" };
    }
    const result = {
      ok: true,
      status: "approved",
      deviceId: claim.deviceId,
      deviceToken: claim.token,
      deviceName: claim.deviceName,
    };
    claims.delete(claim.id);
    void audit("pair.token", { claimId: claim.id, deviceId: claim.deviceId, ip: claim.ip });
    return result;
  }
  claims.delete(claim.id);
  return { ok: false, error: "expired" };
}

export function listDevices() {
  return getState().devices
    .filter((device) => device.revokedAt === null || device.revokedAt === undefined)
    .map((device) => ({
      id: device.id,
      name: device.name,
      createdAt: device.createdAt,
      lastSeenAt: device.lastSeenAt ?? null,
    }));
}

export async function revokeDevice(deviceId) {
  const device = getState().devices.find((item) => item.id === deviceId);
  if (device === undefined || device.revokedAt !== null && device.revokedAt !== undefined) {
    return false;
  }
  device.revokedAt = new Date().toISOString();
  for (const claim of claims.values()) {
    if (claim.deviceId === deviceId) claim.token = null;
  }
  await save();
  await audit("device.revoke", { deviceId });
  for (const listener of revokeListeners) {
    try { listener(deviceId); } catch { /* ignore */ }
  }
  return true;
}

export function onDeviceRevoked(listener) {
  revokeListeners.add(listener);
  return () => revokeListeners.delete(listener);
}

export function verifyDeviceToken(token) {
  if (typeof token !== "string" || token.length < 20) return null;
  const hash = sha256(token);
  let found = null;
  for (const item of getState().devices) {
    if (item.revokedAt !== null && item.revokedAt !== undefined) continue;
    if (sameHash(hash, item.tokenHash)) {
      found = item;
      break;
    }
  }
  if (found === null) return null;
  const now = Date.now();
  const last = lastSeenWrites.get(found.id) ?? 0;
  if (now - last > 60_000) {
    lastSeenWrites.set(found.id, now);
    found.lastSeenAt = new Date(now).toISOString();
    void save();
  }
  return found;
}
