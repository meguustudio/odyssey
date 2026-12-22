# Security Policy

This policy covers Odyssey (`tech.meguustudio.odyssey`) and repositories published under `github.com/meguustudio`.

## Reporting a Vulnerability

Please do not report security vulnerabilities through public GitHub Issues or pull requests.

Report issues privately through either channel:

1. GitHub Private Vulnerability Reporting (preferred): open Security > Advisories > Report a vulnerability on this repository.
2. Email: send a report to `security@meguustudio.tech`.

Include:
- The Odyssey version or tag, plus the Android API level or device model.
- Reproduction steps or a minimal proof of concept (for example, a crafted `.odysseypack` archive).
- Expected impact and any suggested fix if you have one.

## Response Targets

Meguustudio is a small independent studio. Typical response times:
- Acknowledgment within 72 hours.
- Initial triage and severity assessment within 7 days.
- Fix and coordinated disclosure scheduled by severity. Reporters can be credited under their preferred handle on disclosure.

## Offline Security Model and Release Integrity

- Odyssey does not declare the `INTERNET` permission and includes no trackers, analytics, or proprietary SDKs.
- `.odysseypack` imports are read through Android's Storage Access Framework (`OpenDocument`) with zip-slip path checks, a `10 MB` uncompressed size cap, a `5 MB` per-entry cap, and a `64` entry limit.
- Official APK releases on GitHub include a `SHA256SUMS.txt` manifest and are signed with the Meguustudio Android release key:
  - Subject / Issuer: `CN=Meguustudio, O=Meguustudio`
  - Certificate SHA-256: `81:4F:D4:02:76:BB:F5:B7:37:5D:C8:B3:70:AA:F6:F5:DE:8D:34:C1:D3:ED:67:6E:15:56:71:09:63:B5:DF:3C`
