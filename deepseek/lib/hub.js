import { randomUUID } from "node:crypto";
import { mkdir } from "node:fs/promises";
import { join } from "node:path";
import { homedir, hostname } from "node:os";
import { WebSocketServer } from "ws";
import { getState, save, audit, ensureStoreReady } from "./store.js";
import { verifyDeviceToken, onDeviceRevoked } from "./pairing.js";

const LEGACY_WORKSPACE = join(homedir(), "dsh-companion-workspace");
const WORKSPACES_ROOT = join(homedir(), "dsh-companion-workspaces");
const APPROVAL_TIMEOUT_MS = 30 * 60 * 1000;
const TASK_RETENTION_MS = 30 * 60 * 1000;

function textOf(value) {
  if (typeof value === "string") return value;
  if (Array.isArray(value)) return value.map(textOf).join("");
  if (value && typeof value === "object") {
    if (typeof value.text === "string") return value.text;
    if (typeof value.delta === "string") return value.delta;
    if (value.content !== undefined) return textOf(value.content);
  }
  return "";
}

/** Only model-visible text; reasoning/thinking blocks are deliberately excluded. */
function visibleText(value) {
  if (typeof value === "string") return value;
  if (Array.isArray(value)) return value.map(visibleText).join("");
  if (value && typeof value === "object") {
    if (value.type === "reasoning" || value.type === "reasoning-delta" || value.type === "thinking") return "";
    if (value.type === "text" || value.type === "text-delta" || value.type === "output_text") return value.text ?? "";
    if (value.content !== undefined) return visibleText(value.content);
    if (typeof value.delta === "string") return value.delta;
    if (value.type === undefined && typeof value.text === "string") return value.text;
  }
  return "";
}

function messageText(message) {
  if (!message || typeof message !== "object") return "";
  return visibleText(message.content) || textOf(message.content);
}

function truncate(value, max) {
  const text = typeof value === "string" ? value : String(value ?? "");
  return text.length > max ? `${text.slice(0, max)}…` : text;
}

function titleFor(title, text) {
  const base = typeof title === "string" && title.trim() !== ""
    ? title.trim()
    : String(text ?? "").trim().split(/\r?\n/)[0];
  return `[手机] ${truncate(base || "会话", 40)}`;
}

function promptFor(title, text) {
  return `【来自手机端对话：${title}】\n${text}\n\n请直接执行这个任务；需要审批的操作会发到手机。完成后用简洁的中文汇报结果。`;
}

function bearer(req) {
  const header = req.headers.authorization;
  if (typeof header !== "string") return null;
  const match = /^Bearer\s+(.+)$/i.exec(header.trim());
  return match?.[1] ?? null;
}

function toolCallDetail(session, callId) {
  if (session === undefined || callId === undefined) return null;
  try {
    const end = Number(session.seq ?? 0);
    for (let seq = end - 1; seq >= Math.max(0, end - 200); seq -= 1) {
      const event = session.eventAt?.(seq);
      if (event?.type !== "tool/call" || event.data?.callId !== callId) continue;
      let args = event.data.arguments;
      try { args = JSON.parse(args); } catch { /* keep raw string */ }
      return {
        tool: event.data.name ?? null,
        arguments: truncate(
          typeof args === "string" ? args : JSON.stringify(args, null, 2),
          4000,
        ),
      };
    }
  } catch { /* best effort only */ }
  return null;
}

export class CompanionHub {
  constructor(ctx, resolveBaseUrl) {
    this.ctx = ctx;
    this.resolveBaseUrl = typeof resolveBaseUrl === "function"
      ? resolveBaseUrl
      : () => String(resolveBaseUrl ?? "");
    this.deviceBaseUrls = new Map();
    this.ready = ensureStoreReady();
    this.connections = new Map();
    this.tasks = new Map();
    this.approvals = new Map();
    this.workspaceChain = Promise.resolve();
    this.disposed = false;
    this.wss = new WebSocketServer({ noServer: true, maxPayload: 256 * 1024 });
    this.heartbeat = setInterval(() => this.beat(), 30_000);
    this.heartbeat.unref?.();
    this.offRevoke = onDeviceRevoked((deviceId) => this.closeDevice(deviceId));
    this.wss.on("connection", (ws, req) => this.onConnection(ws, req));
    this.migrateDeviceWorkspaces();
  }

  dispose() {
    this.disposed = true;
    clearInterval(this.heartbeat);
    this.offRevoke();
    for (const set of this.connections.values()) {
      for (const ws of set) {
        try { ws.close(1001, "plugin reload"); } catch { /* ignore */ }
      }
    }
    this.connections.clear();
    for (const approval of this.approvals.values()) {
      approval.resolve?.("cancelled");
    }
    this.approvals.clear();
    try { this.wss.close(); } catch { /* ignore */ }
  }

  beat() {
    for (const ws of this.wss.clients) {
      if (ws.isAlive === false) {
        try { ws.terminate(); } catch { /* ignore */ }
        continue;
      }
      ws.isAlive = false;
      try { ws.ping(); } catch { /* ignore */ }
    }
  }

  async handleUpgrade(req, socket, head) {
    await this.ready;
    const device = verifyDeviceToken(bearer(req));
    if (device === null) {
      socket.write("HTTP/1.1 401 Unauthorized\r\nConnection: close\r\nContent-Length: 0\r\n\r\n");
      socket.destroy();
      return;
    }
    this.wss.handleUpgrade(req, socket, head, (ws) => {
      ws.deviceId = device.id;
      ws.deviceName = device.name;
      this.wss.emit("connection", ws, req);
    });
  }

  onConnection(ws, req) {
    ws.isAlive = true;
    ws.on("pong", () => { ws.isAlive = true; });
    const deviceId = ws.deviceId;
    const deviceBaseUrl = this.resolveBaseUrl(req);
    if (deviceBaseUrl !== "") this.deviceBaseUrls.set(deviceId, deviceBaseUrl);
    const set = this.connections.get(deviceId) ?? new Set();
    set.add(ws);
    this.connections.set(deviceId, set);
    void this.ready.then(() => {
      this.send(ws, {
        type: "hello",
        version: "0.1.0",
        server: { baseUrl: this.deviceBaseUrls.get(deviceId) ?? "" },
        device: { id: deviceId, name: ws.deviceName },
        now: Date.now(),
      });
      this.sendSnapshot(deviceId, ws);
    });
    ws.on("message", (data) => {
      try {
        const message = JSON.parse(data.toString("utf8"));
        void this.onMessage(ws, deviceId, message).catch((error) => {
          this.send(ws, { type: "error", id: message?.id ?? null, error: String(error?.message ?? error) });
        });
      } catch (error) {
        this.send(ws, { type: "error", id: null, error: `bad message: ${String(error?.message ?? error)}` });
      }
    });
    ws.on("close", () => {
      set.delete(ws);
      if (set.size === 0) this.connections.delete(deviceId);
      void audit("ws.disconnect", { deviceId });
    });
    void audit("ws.connect", { deviceId, ip: req.headers["x-real-ip"] ?? null });
  }

  send(ws, message) {
    if (ws.readyState !== 1) return;
    try { ws.send(JSON.stringify(message)); } catch { /* ignore */ }
  }

  sendDevice(deviceId, message) {
    const set = this.connections.get(deviceId);
    if (set === undefined) return false;
    for (const ws of set) this.send(ws, message);
    return set.size > 0;
  }

  sendSnapshot(deviceId, ws) {
    const tasks = [...this.tasks.values()]
      .filter((task) => task.deviceId === deviceId && !task.finished)
      .map((task) => ({
        requestId: task.requestId ?? null,
        taskId: task.id,
        sessionId: task.sessionId,
        conversationId: task.conversationId,
        status: task.status,
        title: task.title,
      }));
    const approvals = [...this.approvals.values()]
      .filter((approval) => approval.deviceId === deviceId)
      .map((approval) => this.approvalWire(approval));
    this.send(ws, { type: "snapshot", tasks, approvals });
  }

  async onMessage(ws, deviceId, message) {
    const type = message?.type;
    if (type === "ping") {
      this.send(ws, { type: "pong", id: message.id ?? null, now: Date.now() });
      return;
    }
    if (type === "task.send") {
      await this.dispatchTask(deviceId, message);
      return;
    }
    if (type === "task.cancel") {
      await this.cancelTask(deviceId, message);
      return;
    }
    if (type === "task.list") {
      const tasks = [...this.tasks.values()]
        .filter((task) => task.deviceId === deviceId)
        .map((task) => ({
          requestId: task.requestId ?? null,
          taskId: task.id,
          sessionId: task.sessionId,
          conversationId: task.conversationId,
          status: task.status,
          title: task.title,
          text: task.finalText || "",
          error: task.error ?? null,
          createdAt: task.createdAt,
        }));
      this.send(ws, { type: "task.list", id: message.id ?? null, tasks });
      return;
    }
    if (type === "approval.answer") {
      this.answerApproval(deviceId, message, ws);
      return;
    }
    if (type === "rpc") {
      await this.handleRpc(ws, deviceId, message);
      return;
    }
    this.send(ws, { type: "error", id: message?.id ?? null, error: `unknown message type: ${String(type)}` });
  }

  ensureDeviceWorkspace(deviceId) {
    const run = this.workspaceChain.then(() => this.ensureDeviceWorkspaceInner(deviceId));
    this.workspaceChain = run.catch(() => {});
    return run;
  }

  async ensureDeviceWorkspaceInner(deviceId) {
    const registry = this.ctx.get("workspaceRegistry");
    if (registry === undefined) throw new Error("workspaceRegistry 服务不可用");
    const state = getState();
    if (state.deviceWorkspaces === null || typeof state.deviceWorkspaces !== "object" || Array.isArray(state.deviceWorkspaces)) {
      state.deviceWorkspaces = {};
    }
    const existing = state.deviceWorkspaces[deviceId];
    if (existing !== undefined) {
      const workspace = registry.get(existing.workspaceId);
      if (workspace !== undefined) {
        await this.attachBoundSessions(deviceId, workspace);
        return workspace;
      }
      return await this.registerDeviceWorkspace(deviceId, existing.path, existing.title);
    }

    const hasBindings = state.bindings.some((row) => row.deviceId === deviceId);
    const legacyTaken = Object.entries(state.deviceWorkspaces)
      .some(([id, row]) => id !== deviceId && row?.path === LEGACY_WORKSPACE);
    const path = hasBindings && !legacyTaken
      ? LEGACY_WORKSPACE
      : join(WORKSPACES_ROOT, String(deviceId).replace(/[^0-9a-zA-Z]/g, "").slice(0, 8) || "phone");
    return await this.registerDeviceWorkspace(deviceId, path);
  }

  async registerDeviceWorkspace(deviceId, path, storedTitle) {
    const registry = this.ctx.get("workspaceRegistry");
    await mkdir(path, { recursive: true, mode: 0o700 }).catch(() => {});
    const deviceName = getState().devices.find((device) => device.id === deviceId)?.name ?? "手机";
    const workspace = await registry.create(path, storedTitle ?? `手机 · ${deviceName}`);
    const state = getState();
    state.deviceWorkspaces[deviceId] = {
      workspaceId: workspace.id,
      path: workspace.path,
      title: workspace.title,
      createdAt: new Date().toISOString(),
    };
    await save();
    await this.attachBoundSessions(deviceId, workspace);
    if (workspace.path === LEGACY_WORKSPACE) await this.attachLegacySessions(workspace);
    await audit("workspace.ensure", { deviceId, workspaceId: workspace.id, path: workspace.path });
    return workspace;
  }

  async attachBoundSessions(deviceId, workspace) {
    const rows = getState().bindings.filter((row) => row.deviceId === deviceId);
    let changed = false;
    for (const row of rows) {
      if (row.workspaceId !== workspace.id) {
        row.workspaceId = workspace.id;
        changed = true;
      }
      if (workspace.sessionIds.includes(row.sessionId)) continue;
      try {
        await workspace.attachSession(row.sessionId);
      } catch (error) {
        console.error(`[dsh-companion] attach ${row.sessionId} -> ${workspace.id} failed: ${error?.message ?? error}`);
      }
    }
    if (changed) await save();
  }

  /** One-time adoption of sessions left ungrouped in the pre-isolation shared directory. */
  async attachLegacySessions(workspace) {
    const persistence = this.ctx.get("sessionPersistence");
    if (persistence === undefined) return;
    let snapshots;
    try {
      snapshots = await persistence.list();
    } catch (error) {
      console.error("[dsh-companion] list stored sessions failed:", error);
      return;
    }
    const archived = new Set(this.ctx.get("workspaceRegistry")?.archivedSessionIds ?? []);
    const rows = snapshots
      .filter((row) => typeof row?.header?.id === "string"
        && row.header.cwd === workspace.path
        && !archived.has(row.header.id))
      .sort((left, right) => (left.header.createdAt ?? 0) - (right.header.createdAt ?? 0));
    for (const row of rows) {
      if (workspace.sessionIds.includes(row.header.id)) continue;
      try {
        await workspace.attachSession(row.header.id);
      } catch (error) {
        console.error(`[dsh-companion] attach legacy ${row.header.id} failed: ${error?.message ?? error}`);
      }
    }
  }

  migrateDeviceWorkspaces() {
    void this.ready.then(async () => {
      if (this.disposed) return;
      const state = getState();
      const deviceIds = [...new Set(state.bindings
        .filter((row) => state.devices.some((device) => device.id === row.deviceId
          && (device.revokedAt === null || device.revokedAt === undefined)))
        .map((row) => row.deviceId))];
      for (const deviceId of deviceIds) {
        try {
          await this.ensureDeviceWorkspace(deviceId);
        } catch (error) {
          console.error(`[dsh-companion] workspace migration failed for ${deviceId}:`, error);
        }
      }
    }).catch((error) => console.error("[dsh-companion] workspace migration failed:", error));
  }

  async ensureSession(deviceId, conversationId, title, text) {
    const state = getState();
    if (!Array.isArray(state.companionSessions)) state.companionSessions = [];
    const key = String(conversationId);
    let binding = state.bindings.find((item) =>
      item.deviceId === deviceId && String(item.phoneConversationId) === key);
    if (binding !== undefined) return binding;

    const workspace = await this.ensureDeviceWorkspace(deviceId);
    const wantedPreset = state.devicePrefs?.[deviceId]?.agentPreset;
    const created = await this.ctx.sessionController.create({
      workspaceId: workspace.id,
      ...(typeof wantedPreset === "string" && wantedPreset !== "" ? { agentPreset: wantedPreset } : {}),
    });
    const sessionId = created.sessionId;
    const sessionTitle = titleFor(title, text);
    try {
      await this.ctx.sessionController.rename({ sessionId, title: sessionTitle });
    } catch (error) {
      console.error("[dsh-companion] rename failed:", error);
    }
    binding = {
      deviceId,
      phoneConversationId: key,
      sessionId,
      workspaceId: workspace.id,
      title: sessionTitle,
      agentPreset: created.agentPreset ?? (typeof wantedPreset === "string" && wantedPreset !== "" ? wantedPreset : null),
      createdAt: new Date().toISOString(),
      lastTaskAt: null,
    };
    state.bindings.push(binding);
    if (!state.companionSessions.includes(sessionId)) state.companionSessions.push(sessionId);
    if (state.companionSessions.length > 1000) state.companionSessions.splice(0, state.companionSessions.length - 1000);
    await save();
    await audit("session.bind", { deviceId, conversationId: key, sessionId, workspaceId: workspace.id });
    return binding;
  }

  async dispatchTask(deviceId, message) {
    const text = typeof message.text === "string" ? message.text.trim() : "";
    if (text === "") {
      this.sendDevice(deviceId, { type: "error", id: message.id ?? null, error: "task text is empty" });
      return;
    }
    if (message.conversationId === undefined || message.conversationId === null) {
      this.sendDevice(deviceId, { type: "error", id: message.id ?? null, error: "conversationId is required" });
      return;
    }
    await this.ready;
    let binding;
    try {
      binding = await this.ensureSession(deviceId, message.conversationId, message.title, text);
    } catch (error) {
      this.sendDevice(deviceId, {
        type: "error",
        id: message.id ?? null,
        error: `创建电脑端会话失败：${String(error?.message ?? error)}`,
      });
      return;
    }

    const taskId = randomUUID();
    const task = {
      id: taskId,
      requestId: message.id ?? null,
      deviceId,
      sessionId: binding.sessionId,
      conversationId: String(message.conversationId),
      title: binding.title,
      status: "running",
      createdAt: Date.now(),
      finalText: "",
      streamText: "",
      error: null,
      finished: false,
      abort: new AbortController(),
      lastProgressAt: 0,
    };
    this.tasks.set(taskId, task);
    this.sendDevice(deviceId, {
      type: "task.accepted",
      id: message.id ?? null,
      requestId: message.id ?? null,
      taskId,
      sessionId: binding.sessionId,
      title: binding.title,
    });
    await audit("task.send", { deviceId, taskId, sessionId: binding.sessionId, conversationId: task.conversationId });

    binding.lastTaskAt = new Date().toISOString();
    void save();
    void this.followTask(task);
    try {
      await this.ctx.sessionController.prompt({
        requestId: randomUUID(),
        sessionId: binding.sessionId,
        mode: "queue",
        content: [{ type: "text", text: promptFor(binding.title, text) }],
      }, task.abort.signal);
    } catch (error) {
      if (!task.finished) this.finishTask(task, "error", `提交任务失败：${String(error?.message ?? error)}`);
    }
  }

  async followTask(task) {
    try {
      const frames = this.ctx.sessionController.follow({
        address: { kind: "session", sessionId: task.sessionId },
        assistantStream: true,
      }, task.abort.signal);
      for await (const frame of frames) {
        if (task.finished) break;
        this.onFrame(task, frame);
      }
    } catch (error) {
      if (!task.finished && !task.abort.signal.aborted) {
        this.finishTask(task, "error", `接收任务结果失败：${String(error?.message ?? error)}`);
      }
    }
  }

  onFrame(task, frame) {
    if (frame?.type === "snapshot") return;
    if (frame?.type === "assistant-stream") {
      const delta = visibleText(frame.frame?.chunk);
      if (delta !== "") {
        task.streamText += delta;
        this.progress(task, "assistant", task.streamText);
      }
      return;
    }
    if (frame?.type !== "event") return;
    const event = frame.event;
    const data = event?.data;
    if (event?.type === "assistant/message") {
      const text = messageText(data?.message);
      if (text !== "") {
        task.finalText = text;
        this.progress(task, "assistant", text);
      }
      return;
    }
    if (event?.type === "tool/call") {
      this.progress(task, "tool", String(data?.name ?? "工具调用"));
      return;
    }
    if (event?.type === "turn/end") {
      const kind = data?.reason?.kind ?? "completed";
      if (kind === "completed" || kind === "max-tokens") {
        this.finishTask(task, "done", task.finalText || task.streamText);
      } else if (kind === "aborted") {
        this.finishTask(task, "cancelled", task.finalText || "任务已取消");
      } else {
        const detail = data?.reason?.error?.message ?? data?.reason?.error?.code ?? kind;
        this.finishTask(task, "error", `任务失败：${truncate(detail, 500)}`);
      }
    }
  }

  progress(task, kind, text) {
    if (task.finished) return;
    const now = Date.now();
    if (kind === "assistant" && now - task.lastProgressAt < 700) return;
    task.lastProgressAt = now;
    this.sendDevice(task.deviceId, {
      type: "task.event",
      taskId: task.id,
      requestId: task.requestId ?? null,
      sessionId: task.sessionId,
      conversationId: task.conversationId,
      event: { kind, text: truncate(text, 1200) },
    });
  }

  finishTask(task, status, text) {
    if (task.finished) return;
    task.finished = true;
    task.status = status;
    if (status === "done") task.finalText = text;
    else if (status === "error") task.error = text;
    try { task.abort.abort(); } catch { /* ignore */ }
    for (const approval of this.approvals.values()) {
      if (approval.taskId === task.id) approval.resolve?.(status === "cancelled" ? "cancelled" : "rejected");
    }
    const binding = getState().bindings.find((item) => item.sessionId === task.sessionId);
    if (binding !== undefined) binding.lastTaskAt = new Date().toISOString();
    void save();
    void audit(`task.${status}`, { deviceId: task.deviceId, taskId: task.id, sessionId: task.sessionId });
    if (status === "done") {
      this.sendDevice(task.deviceId, {
        type: "task.done", taskId: task.id, requestId: task.requestId ?? null,
        sessionId: task.sessionId, conversationId: task.conversationId, text, status,
      });
    } else if (status === "cancelled") {
      this.sendDevice(task.deviceId, {
        type: "task.cancelled", taskId: task.id, requestId: task.requestId ?? null,
        sessionId: task.sessionId, conversationId: task.conversationId, text,
      });
    } else {
      this.sendDevice(task.deviceId, {
        type: "task.error", taskId: task.id, requestId: task.requestId ?? null,
        sessionId: task.sessionId, conversationId: task.conversationId, error: text,
      });
    }
    setTimeout(() => {
      const current = this.tasks.get(task.id);
      if (current !== undefined && current.finished) this.tasks.delete(task.id);
    }, TASK_RETENTION_MS).unref?.();
  }

  async cancelTask(deviceId, message) {
    const task = [...this.tasks.values()].find((item) =>
      item.id === message.taskId && item.deviceId === deviceId && !item.finished);
    if (task === undefined) {
      this.sendDevice(deviceId, { type: "error", id: message.id ?? null, error: "task not found" });
      return;
    }
    try {
      this.ctx.sessionController.cancel({ sessionId: task.sessionId });
    } catch (error) {
      console.error("[dsh-companion] cancel failed:", error);
    }
    this.finishTask(task, "cancelled", "任务已取消");
  }

  approvalWire(approval) {
    return {
      approvalId: approval.id,
      taskId: approval.taskId,
      sessionId: approval.sessionId,
      toolName: approval.toolName,
      reason: approval.reason ?? null,
      displayReason: approval.displayReason ?? null,
      detail: approval.detail,
      createdAt: approval.createdAt,
    };
  }

  async handleApproval(request, next) {
    const sessionId = request.agent?.session?.id;
    const state = getState();
    if (sessionId === undefined || !Array.isArray(state.companionSessions) || !state.companionSessions.includes(sessionId)) {
      return next();
    }
    const task = [...this.tasks.values()].find((item) => item.sessionId === sessionId && !item.finished);
    const binding = state.bindings.find((item) => item.sessionId === sessionId);
    const deviceId = task?.deviceId ?? binding?.deviceId;
    if (deviceId === undefined || !this.activeDevice(deviceId)) return next();

    const id = randomUUID();
    const approval = {
      id,
      deviceId,
      taskId: task?.id ?? null,
      sessionId,
      toolName: request.toolName ?? "unknown",
      reason: request.reason ?? null,
      displayReason: request.displayReason ?? null,
      detail: toolCallDetail(request.agent?.session, request.callId),
      createdAt: Date.now(),
      resolve: null,
      timer: null,
    };
    this.approvals.set(id, approval);
    this.sendDevice(deviceId, { type: "approval.request", ...this.approvalWire(approval) });
    await audit("approval.request", {
      deviceId, approvalId: id, sessionId, toolName: approval.toolName, callId: request.callId ?? null,
    });

    const decision = await new Promise((resolve) => {
      approval.resolve = resolve;
      approval.timer = setTimeout(() => resolve("timeout"), APPROVAL_TIMEOUT_MS);
      request.signal?.addEventListener("abort", () => resolve("cancelled"), { once: true });
    });
    clearTimeout(approval.timer);
    this.approvals.delete(id);
    const outcome = decision === "allowed-once"
      ? "allowed-once"
      : decision === "rejected"
        ? "rejected"
        : "cancelled";
    this.sendDevice(deviceId, { type: "approval.resolved", approvalId: id, decision: outcome });
    await audit("approval.decision", {
      deviceId, approvalId: id, sessionId, decision: outcome, timedOut: decision === "timeout",
    });
    return outcome;
  }

  answerApproval(deviceId, message, ws) {
    const approval = this.approvals.get(message.approvalId);
    if (approval === undefined || approval.deviceId !== deviceId) {
      this.send(ws, { type: "approval.resolved", approvalId: message.approvalId ?? null, decision: "expired" });
      return;
    }
    const decision = message.decision === "allowed-once" || message.decision === "rejected"
      ? message.decision
      : null;
    if (decision === null) {
      this.send(ws, { type: "error", id: message.id ?? null, error: "decision must be allowed-once or rejected" });
      return;
    }
    approval.resolve?.(decision);
  }

  activeDevice(deviceId) {
    const device = getState().devices.find((item) => item.id === deviceId);
    return device !== undefined && (device.revokedAt === null || device.revokedAt === undefined);
  }

  closeDevice(deviceId) {
    const set = this.connections.get(deviceId);
    if (set !== undefined) {
      for (const ws of set) {
        try { ws.close(1008, "device revoked"); } catch { /* ignore */ }
      }
      this.connections.delete(deviceId);
    }
    for (const task of this.tasks.values()) {
      if (task.deviceId !== deviceId || task.finished) continue;
      try { this.ctx.sessionController.cancel({ sessionId: task.sessionId }); } catch { /* ignore */ }
      this.finishTask(task, "cancelled", "设备已撤销，任务已取消");
    }
    for (const approval of this.approvals.values()) {
      if (approval.deviceId === deviceId) approval.resolve?.("cancelled");
    }
  }

  bindingFor(deviceId, conversationId) {
    const state = getState();
    const rows = Array.isArray(state.bindings) ? state.bindings : [];
    if (conversationId !== undefined && conversationId !== null) {
      const key = String(conversationId);
      const exact = rows.find((row) =>
        row.deviceId === deviceId && String(row.phoneConversationId) === key);
      if (exact !== undefined) return exact;
    }
    let latest;
    let latestAt = "";
    for (const row of rows) {
      if (row.deviceId !== deviceId) continue;
      const at = String(row.lastTaskAt ?? row.createdAt ?? "");
      if (latest === undefined || at > latestAt) {
        latest = row;
        latestAt = at;
      }
    }
    return latest;
  }

  async presetRows() {
    const presets = this.ctx.get("agentPresets");
    if (presets === undefined) return [];
    try {
      const roster = await presets.remoteExportList();
      return Array.isArray(roster?.presets) ? roster.presets : [];
    } catch {
      return [];
    }
  }

  async rpc(deviceId, op, args) {
    if (op === "status") {
      const binding = this.bindingFor(deviceId, args?.conversationId);
      const catalog = await this.ctx.sessionController.modelCatalog();
      let selection = catalog.default;
      if (binding !== undefined) {
        try {
          const projections = await this.ctx.sessionController.projections(
            { sessionId: binding.sessionId }, AbortSignal.timeout(4000));
          const value = projections?.kind === "sequenced" ? projections.values?.modelSelection : undefined;
          selection = value?.next ?? value?.lastUsed ?? selection;
        } catch { /* keep deployment default */ }
      }
      const presets = await this.presetRows();
      const pluginEntries = await this.rpcPluginEntries();
      return {
        server: hostname(),
        publicBaseUrl: this.deviceBaseUrls.get(deviceId) ?? this.resolveBaseUrl(),
        model: selection,
        catalogDefault: catalog.default,
        providers: catalog.groups.length,
        presets: {
          count: presets.length,
          default: presets.find((row) => row.isDefault === true)?.id ?? null,
          preferred: getState().devicePrefs?.[deviceId]?.agentPreset ?? null,
        },
        plugins: this.ctx.get("pluginInventory") === undefined ? null : pluginEntries.length,
        binding: binding === undefined ? null : {
          conversationId: binding.phoneConversationId,
          sessionId: binding.sessionId,
          title: binding.title,
          agentPreset: binding.agentPreset ?? null,
        },
      };
    }
    if (op === "models.list") {
      const catalog = await this.ctx.sessionController.modelCatalog();
      return {
        default: catalog.default,
        groups: catalog.groups.map((group) => ({
          id: group.id,
          name: group.name,
          models: group.models.map((model) => ({
            id: model.id,
            name: model.name,
            ...(model.description === undefined ? {} : { description: model.description }),
            ...(model.reasoning === undefined ? {} : { reasoning: model.reasoning }),
          })),
        })),
        failures: catalog.failures.map((row) => ({ id: row.id, message: row.message })),
      };
    }
    if (op === "models.set") {
      const binding = this.bindingFor(deviceId, args?.conversationId);
      if (binding === undefined) {
        throw new Error("这个手机对话还没绑定电脑会话：先发一个任务，再改模型");
      }
      const provider = typeof args?.provider === "string" ? args.provider.trim() : "";
      const model = typeof args?.model === "string" ? args.model.trim() : "";
      if (provider === "" || model === "") throw new Error("provider 和 model 必填");
      const select = { sessionId: binding.sessionId, provider, model };
      if (typeof args?.reasoningEffort === "string" && args.reasoningEffort.trim() !== "") {
        select.reasoningEffort = args.reasoningEffort.trim();
      }
      const value = await this.ctx.sessionController.selectModel(select);
      await audit("model.select", {
        deviceId, sessionId: binding.sessionId, provider: value.selected.provider,
        model: value.selected.model, reasoningEffort: value.selected.reasoningEffort ?? null,
      });
      return { selected: value.selected, sessionId: binding.sessionId };
    }
    if (op === "presets.list") {
      return { presets: await this.presetRows() };
    }
    if (op === "presets.use") {
      const id = typeof args?.id === "string" ? args.id.trim() : "";
      const state = getState();
      if (id === "") {
        if (state.devicePrefs?.[deviceId] !== undefined) {
          delete state.devicePrefs[deviceId].agentPreset;
          await save();
        }
        await audit("preset.select", { deviceId, agentPreset: null });
        return { agentPreset: null, appliesTo: "new-conversation-binding" };
      }
      const rows = await this.presetRows();
      if (rows.length > 0 && !rows.some((row) => row.id === id)) {
        throw new Error(`没有这个专家角色：${id}`);
      }
      if (!state.devicePrefs || typeof state.devicePrefs !== "object") state.devicePrefs = {};
      state.devicePrefs[deviceId] = { ...state.devicePrefs[deviceId], agentPreset: id };
      await save();
      await audit("preset.select", { deviceId, agentPreset: id });
      return { agentPreset: id, appliesTo: "new-conversation-binding" };
    }
    if (op === "plugins.list") {
      return {
        plugins: await this.rpcPluginEntries(),
        available: this.ctx.get("pluginInventory") !== undefined,
      };
    }
    if (op === "settings.list") {
      const settings = this.ctx.get("settings");
      if (settings === undefined) return { available: false, namespaces: [] };
      const descriptor = settings.describe({ redactSecrets: true });
      return {
        available: true,
        writable: settings.writable === true,
        namespaces: descriptor.map((row) => ({
          ns: String(row.ns),
          revision: row.revision ?? null,
          applicable: row.applies ?? null,
          keys: Object.keys(row.user ?? row.value ?? {}).slice(0, 40),
        })),
      };
    }
    throw new Error(`unknown rpc op: ${String(op)}`);
  }

  async rpcPluginEntries() {
    const inventory = this.ctx.get("pluginInventory");
    if (inventory === undefined) return [];
    const snapshot = await inventory.list();
    return (snapshot?.entries ?? []).map((entry) => ({
      name: entry.moduleName,
      enabled: entry.enabled,
      phase: entry.fiberPhase,
    }));
  }

  async handleRpc(ws, deviceId, message) {
    const id = message?.id ?? null;
    try {
      const result = await this.rpc(deviceId, message?.op, message?.args ?? {});
      this.send(ws, { type: "rpc.result", id, ok: true, result });
    } catch (error) {
      this.send(ws, { type: "rpc.result", id, ok: false, error: String(error?.message ?? error) });
    }
  }
}
