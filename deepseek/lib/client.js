window.__ModuleLoader__.load({
  id: "dsh-companion",
  factory: (require) => {
    var module = { exports: {} };
    var exports = module.exports;
    const React = require("react");
    const h = React.createElement;
    const NS = "dsh-companion";
    const inject = ["slots", "locale"];

    function api(path, options) {
      return fetch(new URL(path, new URL("companion/admin/", document.baseURI)).toString(), {
        credentials: "same-origin",
        ...options,
      }).then((res) => {
        if (!res.ok) throw new Error("HTTP " + res.status);
        return res.json();
      });
    }

    function Section(props) {
      const t = props.t;
      const [status, setStatus] = React.useState(null);
      const [qr, setQr] = React.useState(null);
      const [claims, setClaims] = React.useState([]);
      const [error, setError] = React.useState(null);
      const [busy, setBusy] = React.useState(false);

      const refresh = React.useCallback(() => {
        api("status").then(setStatus).catch((e) => setError(String(e)));
      }, []);

      const loadClaims = React.useCallback(() => {
        api("pair/claims").then((data) => setClaims(data.claims || [])).catch(() => {});
      }, []);

      React.useEffect(() => {
        refresh();
        loadClaims();
        const timer = setInterval(loadClaims, 2000);
        return () => clearInterval(timer);
      }, [refresh, loadClaims]);

      const start = () => {
        setBusy(true);
        setError(null);
        api("pair/start", { method: "POST" })
          .then(setQr)
          .catch((e) => setError(String(e)))
          .finally(() => setBusy(false));
      };

      const revoke = (id) => {
        api("devices/" + encodeURIComponent(id) + "/revoke", { method: "POST" })
          .then(() => { setQr(null); refresh(); })
          .catch((e) => setError(String(e)));
      };

      const decide = (id, action) => {
        api("pair/claims/" + encodeURIComponent(id) + "/" + action, { method: "POST" })
          .then(() => { loadClaims(); refresh(); })
          .catch((e) => setError(String(e)));
      };

      return h("div", { style: { padding: "8px 4px", maxWidth: 720 } },
        h("h2", { style: { margin: "0 0 8px" } }, t("nav")),
        h("p", { style: { opacity: 0.75, margin: "0 0 16px", lineHeight: 1.6 } }, t("intro")),
        h("button", { onClick: start, disabled: busy, style: { padding: "8px 14px", cursor: "pointer" } },
          busy ? t("working") : t("showQr")),
        error ? h("p", { style: { color: "#c0392b" } }, error) : null,
        qr ? h("div", { style: { marginTop: 18 } },
          h("div", { style: { background: "#fff", padding: 12, display: "inline-block", borderRadius: 8 },
            dangerouslySetInnerHTML: { __html: qr.svg } }),
          h("p", { style: { fontSize: 12, opacity: 0.65, wordBreak: "break-all" } }, qr.url),
          h("p", { style: { fontSize: 12, opacity: 0.65 } },
            t("expires") + " " + new Date(qr.expiresAt).toLocaleTimeString()),
          h("p", { style: { fontSize: 12.5, opacity: 0.8, marginTop: 8 } }, t("scanHint")),
          qr.lanSvg ? h("div", { style: { marginTop: 22 } },
            h("h3", { style: { fontSize: 15, margin: "0 0 4px" } }, t("lanTitle")),
            h("div", { style: { background: "#fff", padding: 12, display: "inline-block", borderRadius: 8 },
              dangerouslySetInnerHTML: { __html: qr.lanSvg } }),
            h("p", { style: { fontSize: 12, opacity: 0.65, wordBreak: "break-all" } }, qr.lanUrl),
            h("p", { style: { fontSize: 12.5, opacity: 0.8, marginTop: 8 } }, t("lanHint"))
          ) : null,
          qr.caSvg ? h("div", { style: { marginTop: 22 } },
            h("h3", { style: { fontSize: 15, margin: "0 0 4px" } }, t("caTitle")),
            h("div", { style: { background: "#fff", padding: 12, display: "inline-block", borderRadius: 8 },
              dangerouslySetInnerHTML: { __html: qr.caSvg } }),
            h("p", { style: { fontSize: 12, opacity: 0.65, wordBreak: "break-all" } }, qr.caUrl),
            h("p", { style: { fontSize: 12.5, opacity: 0.8, marginTop: 8 } }, t("caHint"))
          ) : null
        ) : null,
        claims.length > 0 ? h("div", { style: { marginTop: 22 } },
          h("h3", { style: { fontSize: 15, margin: "0 0 4px" } }, t("pending")),
          h("p", { style: { fontSize: 12, opacity: 0.6, margin: "0 0 6px" } }, t("pendingHint")),
          claims.map((claim) => h("div", {
            key: claim.id,
            style: { display: "flex", alignItems: "center", gap: 10, padding: "10px 0", borderBottom: "1px solid rgba(127,127,127,.2)" },
          },
            h("div", { style: { flex: 1 } },
              h("div", { style: { fontWeight: 600 } }, claim.deviceName),
              h("div", { style: { fontSize: 12, opacity: 0.6 } },
                (claim.ip || "—") + " · " + new Date(claim.createdAt).toLocaleTimeString())),
            h("button", {
              onClick: () => decide(claim.id, "approve"),
              style: { padding: "5px 14px", cursor: "pointer", background: "#1f7a4d", color: "#fff", border: "none", borderRadius: 6 },
            }, t("allow")),
            h("button", {
              onClick: () => decide(claim.id, "reject"),
              style: { padding: "5px 12px", cursor: "pointer", background: "transparent", color: "inherit", border: "1px solid rgba(127,127,127,.5)", borderRadius: 6 },
            }, t("deny"))
          ))
        ) : null,
        status ? h("div", { style: { marginTop: 24 } },
          h("h3", { style: { fontSize: 15, margin: "0 0 8px" } }, t("devices")),
          (status.devices || []).length === 0
            ? h("p", { style: { opacity: 0.6 } }, t("noDevices"))
            : h("div", null, (status.devices || []).map((d) =>
              h("div", { key: d.id, style: { display: "flex", alignItems: "center", gap: 12, padding: "8px 0", borderBottom: "1px solid rgba(127,127,127,.2)" } },
                h("div", { style: { flex: 1 } },
                  h("div", { style: { fontWeight: 600 } }, d.name),
                  h("div", { style: { fontSize: 12, opacity: 0.6 } },
                    d.id.slice(0, 8) + " · " + (d.lastSeenAt ? new Date(d.lastSeenAt).toLocaleString() : "—"))),
                h("button", { onClick: () => revoke(d.id), style: { padding: "4px 10px", cursor: "pointer" } }, t("revoke"))
              ))),
          h("p", { style: { fontSize: 12, opacity: 0.5, marginTop: 12 } },
            t("server") + " " + (status.server || "—"))
        ) : null
      );
    }

    function apply(ctx) {
      const t = ctx.locale.bind(NS);
      ctx.effect(() => ctx.locale.register(NS, {
        zh: {
          nav: "手机配对",
          intro: "用手机 App 扫描二维码，然后在这台电脑上点「允许」完成配对。配对后，手机可以把任务交给电脑端智能体，并接收审批通知。",
          showQr: "显示配对二维码",
          working: "生成中…",
          expires: "有效期至",
          scanHint: "手机扫码后会出现在下方，确认设备名后点「允许」。",
          lanTitle: "局域网直连（同一个 WiFi）",
          lanHint: "手机和这台电脑连同一个 WiFi 时，用手机 App 扫这个码直连电脑，配对码和连接都不出局域网。先装下面的 CA 证书。",
          caTitle: "CA 证书（先装这个）",
          caHint: "先用手机浏览器扫这个码下载并安装证书。装完把 App 完全退掉（后台划掉）再打开，然后扫上面的配对码——不重开的话 App 还看不到刚装的证书。",
          pending: "待确认的手机",
          pendingHint: "只有点「允许」后才会发放配对令牌。",
          allow: "允许",
          deny: "拒绝",
          devices: "已配对设备",
          noDevices: "还没有设备。点击上方按钮生成二维码。",
          revoke: "撤销",
          server: "服务端",
        },
        en: {
          nav: "Phone pairing",
          intro: "Scan the QR code with the phone app, then click Allow on this computer. After pairing, the phone can hand tasks to the computer agent and receive approval notifications.",
          showQr: "Show pairing QR",
          working: "Generating…",
          expires: "Expires",
          scanHint: "After scanning, the phone appears below. Check its name and click Allow.",
          lanTitle: "Direct LAN (same Wi-Fi)",
          lanHint: "When the phone and this computer are on the same Wi-Fi, scan this with the phone app to connect straight to the computer — neither the pairing code nor the connection leaves your network. Install the CA certificate below first.",
          caTitle: "CA certificate (install this first)",
          caHint: "First scan this with the phone browser to download and install the certificate. Then fully close the app (swipe it away) and reopen it before scanning the pairing code above — otherwise the app cannot see the certificate you just installed.",
          pending: "Phones waiting for approval",
          pendingHint: "The pairing token is issued only after you click Allow.",
          allow: "Allow",
          deny: "Deny",
          devices: "Paired devices",
          noDevices: "No devices yet. Generate a QR code above.",
          revoke: "Revoke",
          server: "Server",
        },
      }), "dsh-companion: locale");

      ctx.slots.inject("settings.section", () => ctx.slots.register({
        name: "settings.section",
        id: "companion",
        order: 60,
        label: () => t("nav"),
        locale: NS,
        inject: () => ({}),
      }, Section));
    }

    exports.apply = apply;
    exports.inject = inject;
    return module.exports;
  }
});
