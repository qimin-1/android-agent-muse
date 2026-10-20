import { chmod, mkdir, readFile, writeFile, rename, appendFile } from "node:fs/promises";
import { existsSync } from "node:fs";
import { join } from "node:path";
import { homedir } from "node:os";

const DIR = join(homedir(), ".dsh", "companion");
const STATE = join(DIR, "state.json");
const AUDIT = join(DIR, "audit.ndjson");

let state = null;
let writeChain = Promise.resolve();
let readyPromise = null;

export function ensureStoreReady() {
  if (readyPromise === null) readyPromise = initStore();
  return readyPromise;
}

export async function initStore() {
  await mkdir(DIR, { recursive: true, mode: 0o700 });
  await chmod(DIR, 0o700).catch(() => {});
  if (existsSync(STATE)) {
    try {
      const parsed = JSON.parse(await readFile(STATE, "utf8"));
      if (parsed && typeof parsed === "object") state = parsed;
    } catch (error) {
      console.error("[dsh-companion] state load failed:", error);
    }
  }
  if (!state || typeof state !== "object") state = {};
  if (!Array.isArray(state.devices)) state.devices = [];
  if (!Array.isArray(state.bindings)) state.bindings = [];
  await save();
  return state;
}

export function getState() {
  return state;
}

export function save() {
  writeChain = writeChain.then(async () => {
    const tmp = `${STATE}.tmp`;
    await writeFile(tmp, JSON.stringify(state, null, 2), { mode: 0o600 });
    await rename(tmp, STATE);
    await chmod(STATE, 0o600).catch(() => {});
  }).catch((error) => {
    console.error("[dsh-companion] state save failed:", error);
  });
  return writeChain;
}

export async function audit(event, detail = {}) {
  const line = JSON.stringify({ at: new Date().toISOString(), event, ...detail }) + "\n";
  try {
    await appendFile(AUDIT, line, { mode: 0o600 });
  } catch (error) {
    console.error("[dsh-companion] audit write failed:", error);
  }
}

export { DIR };
