# Security Policy

## Supported versions

The public tree is pre-1.0; security fixes land on `master` and are included in the next release. Please test against the latest `master`.

## Reporting a vulnerability

**Do not open a public issue with exploit details, real API keys, private endpoints, or personal data.**

- Preferred: send a private message to the maintainer on Gitee (`@linyuan-ai1`).
- If private messaging is unavailable, open a minimal issue that only says "security report — please provide a private channel" and wait for a reply.

Please include:

- affected version / commit;
- the component (app, dsh plugin, pairing, storage, permissions, etc.);
- reproduction steps or a proof of concept with secrets removed;
- impact and any suggested fix.

Do not include live credentials. Redact keys as `***` and private hosts as `x.x.x.x`.

## Scope

Examples of in-scope issues:

- credential or private-data leakage;
- authentication/authorization bypass in the dsh pairing or approval flow;
- unintended permission escalation or silent screen automation;
- unsafe deeplink / intent handling;
- path traversal or arbitrary file write/read;
- supply-chain or build-config issues that would expose contributors.

The app is an automation assistant with powerful accessibility/IME permissions by design; "the app can operate other apps when the user grants it" is expected behavior, not a vulnerability by itself.

## Out of scope

- issues that require the attacker to already have root or the user's unlocked device;
- missing hardening that has no concrete impact;
- third-party SDK vulnerabilities that are not reachable from this app (report them upstream as well);
- social engineering.

## Disclosure

We aim to acknowledge reports within a few days and will coordinate a fix and disclosure timeline with the reporter. Please give us a reasonable window before publishing details.