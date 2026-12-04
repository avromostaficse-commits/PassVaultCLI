# Security Policy

## Supported Versions

Only the latest release of **PassVaultCLI** receives active security updates and cryptographic patches.

| Version | Supported          |
| ------- | ------------------ |
| 1.0.x   | :white_check_mark: |
| < 1.0   | :x:                |

## Security Architecture & Scope

PassVaultCLI is an offline-first Android password manager built with local AES-256-GCM encryption (`AES/GCM/NoPadding`), SHA-256 key derivation, in-memory session key caching, and Android 13+ sensitive clipboard auto-expiration.

**In-Scope Vulnerabilities:**
- Weaknesses in AES-256-GCM key derivation, IV/nonce reuse, or ciphertext integrity.
- Memory leaks or persistence bugs that leave derived master keys or plaintext credentials exposed after `lock` or `onStop`.
- Intent, broadcast, or storage misconfigurations that allow unauthorized local apps to read `SharedPreferences` vault data or bypass clipboard redaction.

**Out-of-Scope:**
- Physical attacks on rooted or unlocked devices where an attacker already has full ADB/root access to app memory.
- Weak user-chosen master passwords.

## Reporting a Vulnerability

**Please do not report security vulnerabilities through public GitHub issues.**

Instead, report them privately using one of the following methods:
1. **GitHub Private Vulnerability Reporting (Preferred):** Go to the **Security** tab of `avromostaficse-commits/PassVaultCLI` and click **Report a vulnerability** to open a private security advisory.
2. **Direct Contact:** Reach out directly to `@avromostaficse-commits` with the subject line `[SECURITY] PassVaultCLI Vulnerability`.

### What to Include
- Description of the vulnerability and potential impact.
- Step-by-step instructions or a proof-of-concept to reproduce the issue.
- Android OS version and device model used during testing.

### Response Timeline
- **Acknowledgment:** Within **48 hours** of receiving your report.
- **Triage & Update:** You will receive a status update within **5 business days** confirming whether the issue is accepted or declined, along with an estimated patch timeline.
- **Disclosure:** Once a fix is released, we will coordinate public disclosure and credit you in the release notes (unless you prefer to remain anonymous).
