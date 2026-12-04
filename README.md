# PassVaultCLI

A lightweight, offline Android command-line password manager powered by AES-256-GCM encryption, session auto-locking, and auto-expiring clipboard hygiene.

## Features

- **AES-256-GCM Encryption:** All stored entries and raw ciphertexts are encrypted using 256-bit AES in Galois/Counter Mode with a random 96-bit IV per operation and SHA-256 key derivation.
- **Session Management & Auto-Lock:** Master keys are cached in memory only while unlocked and are automatically wiped when locking (`lock`) or backgrounding the app (`onStop`).
- **Console Masking:** Decrypted and generated passwords are hidden (`••••••••••••`) in the terminal by default and copied directly to the clipboard—pass `--show` to reveal them on screen.
- **Auto-Expiring Clipboard:** Copied secrets are flagged with `IS_SENSITIVE` (Android 13+) and automatically cleared from the system clipboard after 30 seconds.
- **Redacted Command History:** Keeps a 20-command session log (`history`) with sensitive arguments stripped (`[REDACTED]`) and `!!` support to repeat the last command.
- **Portable Encrypted Backups:** Export and restore your entire encrypted vault as a single Base64-encoded JSON blob (`export` / `import`).

## Commands

| Command | Description |
| :--- | :--- |
| `unlock <master_key>` | Derive and cache the session encryption key in memory |
| `lock` | Wipe the active session key from memory |
| `status` | Display vault lock state and stored entry count |
| `save <name> <password>` | Encrypt and store a labeled credential |
| `get <name> [--show]` | Decrypt and copy a credential to clipboard (30s); `--show` prints it |
| `list` | List all saved credential labels |
| `delete <name>` | Remove a saved entry from the vault |
| `export` | Bundle and copy all encrypted entries as a Base64 backup blob |
| `import <backup_blob>` | Restore encrypted entries from a Base64 backup blob |
| `gen [length] [--show]` | Generate a random password (8–64 chars, default 16) and copy (30s) |
| `check <password>` | Score password strength (`WEAK`, `MODERATE`, `STRONG`) |
| `encrypt <text>` | Encrypt arbitrary text using the active session key |
| `decrypt <base64_cipher>` | Decrypt an AES-256-GCM Base64 ciphertext |
| `history` | View sanitized recent commands (`!!` reruns the last command) |
| `clear` | Clear the terminal console output |
| `help` | Display the built-in command reference |

## Tech Stack

- **Language:** Kotlin
- **Cryptography:** `javax.crypto` (`AES/GCM/NoPadding`), `java.security.SecureRandom`, `MessageDigest` (`SHA-256`)
- **Storage & System:** Android `SharedPreferences` (private mode), `ClipboardManager`, `AppCompat`

## Getting Started

1. Clone the repository:
   ```bash
   git clone [https://github.com/](https://github.com/)<avromostaficse-commits>
