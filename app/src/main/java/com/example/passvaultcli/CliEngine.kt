package com.example.passvaultcli

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PersistableBundle
import android.util.Base64
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class CliEngine(private val context: Context) {

    private val prefs = context.getSharedPreferences("passvault_store", Context.MODE_PRIVATE)
    private val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private var clearClipboardRunnable: Runnable? = null

    private var sessionKey: SecretKeySpec? = null
    private val commandHistory = mutableListOf<String>()

    fun execute(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        val effectiveInput = if (trimmed == "!!") {
            commandHistory.lastOrNull() ?: return "History is empty."
        } else {
            trimmed
        }

        val parts = effectiveInput.split("\\s+".toRegex())
        val cmd = parts[0].lowercase()

        // Record command safely (redact sensitive arguments)
        if (cmd != "history") {
            val safeEntry = when (cmd) {
                "unlock", "encrypt", "save", "import" -> "$cmd [REDACTED]"
                "check" -> "check [REDACTED]"
                else -> effectiveInput
            }
            commandHistory.add(safeEntry)
            if (commandHistory.size > 20) commandHistory.removeAt(0)
        }

        return when (cmd) {
            "help" -> """
                === PassVaultCLI Commands ===
                Session:
                  unlock <master_key>       - Unlock vault for this session
                  lock                      - Clear master key from memory
                  status                    - Check vault lock state

                Vault Storage (requires unlock):
                  save <name> <password>    - Encrypt & store a credential
                  get <name> [--show]       - Copy password (30s); --show reveals
                  list                      - List all saved entry names
                  delete <name>             - Remove a saved entry
                  export                    - Copy encrypted backup blob
                  import <backup_blob>      - Restore entries from backup blob

                Crypto & Utilities:
                  gen [length] [--show]     - Generate & copy (30s); --show reveals
                  check <password>          - Analyze password strength
                  encrypt <text>            - Encrypt using session key
                  decrypt <base64_cipher>   - Decrypt using session key
                  history                   - Show recent commands (!! reruns last)
                  clear                     - Clear terminal output
            """.trimIndent()

            "unlock" -> {
                val key = parts.drop(1).joinToString(" ")
                if (key.isEmpty()) "Usage: unlock <master_key>"
                else {
                    sessionKey = deriveKey(key)
                    "Vault UNLOCKED. Session key cached in memory."
                }
            }

            "lock" -> {
                lockSession()
                "Vault LOCKED. Session key wiped from memory."
            }

            "status" -> {
                val state = if (sessionKey != null) "UNLOCKED" else "LOCKED"
                val count = prefs.all.size
                "Status: $state | Stored entries: $count"
            }

            "save" -> {
                val key = sessionKey ?: return "Vault is LOCKED. Run 'unlock <master_key>' first."
                if (parts.size < 3) "Usage: save <label> <password>"
                else {
                    val label = parts[1].lowercase()
                    val secret = parts.drop(2).joinToString(" ")
                    val encrypted = encryptAes(key, secret)
                    prefs.edit().putString(label, encrypted).apply()
                    "Saved encrypted entry '$label'."
                }
            }

            "get" -> {
                val key = sessionKey ?: return "Vault is LOCKED. Run 'unlock <master_key>' first."
                if (parts.size < 2) "Usage: get <label> [--show]"
                else {
                    val label = parts[1].lowercase()
                    val showPlain = parts.any { it.equals("--show", ignoreCase = true) }
                    val stored = prefs.getString(label, null)
                        ?: return "No entry found for '$label'."
                    val plain = decryptAes(key, stored)
                    if (plain.startsWith("ERROR:")) {
                        "Decryption failed. Wrong master key used for '$label'?"
                    } else {
                        copyWithAutoClear(label, plain)
                        if (showPlain) {
                            "[$label]: $plain\n(Copied to clipboard — auto-clears in 30s)"
                        } else {
                            "[$label]: •••••••••••• (hidden — pass '--show' to reveal)\n(Copied to clipboard — auto-clears in 30s)"
                        }
                    }
                }
            }

            "list" -> {
                val keys = prefs.all.keys.sorted()
                if (keys.isEmpty()) "Vault is empty. Use 'save <name> <password>' to add entries."
                else "Saved entries (${keys.size}):\n" + keys.joinToString("\n") { "  • $it" }
            }

            "delete" -> {
                if (parts.size < 2) "Usage: delete <label>"
                else {
                    val label = parts[1].lowercase()
                    if (!prefs.contains(label)) "Entry '$label' not found."
                    else {
                        prefs.edit().remove(label).apply()
                        "Deleted entry '$label'."
                    }
                }
            }

            "export" -> {
                if (sessionKey == null) return "Vault is LOCKED. Run 'unlock <master_key>' first."
                val allEntries = prefs.all
                if (allEntries.isEmpty()) "Vault is empty. Nothing to export."
                else {
                    val json = JSONObject()
                    for ((k, v) in allEntries) {
                        if (v is String) json.put(k, v)
                    }
                    val blob = Base64.encodeToString(
                        json.toString().toByteArray(Charsets.UTF_8),
                        Base64.NO_WRAP
                    )
                    copyWithAutoClear("passvault_backup", blob)
                    "Exported ${allEntries.size} encrypted entries.\nBackup Blob: $blob\n(Copied to clipboard — auto-clears in 30s)"
                }
            }

            "import" -> {
                if (sessionKey == null) return "Vault is LOCKED. Run 'unlock <master_key>' first."
                if (parts.size < 2) "Usage: import <base64_backup_blob>"
                else {
                    try {
                        val decoded = String(Base64.decode(parts[1], Base64.NO_WRAP), Charsets.UTF_8)
                        val json = JSONObject(decoded)
                        val editor = prefs.edit()
                        var count = 0
                        val keys = json.keys()
                        while (keys.hasNext()) {
                            val k = keys.next().lowercase()
                            val cipherVal = json.getString(k)
                            editor.putString(k, cipherVal)
                            count++
                        }
                        editor.apply()
                        "Imported $count encrypted entries into vault."
                    } catch (e: Exception) {
                        "ERROR: Invalid or corrupted backup blob."
                    }
                }
            }

            "gen" -> {
                val showPlain = parts.any { it.equals("--show", ignoreCase = true) }
                val lenArg = parts.drop(1).firstOrNull { !it.startsWith("--") }
                val len = lenArg?.toIntOrNull()?.coerceIn(8, 64) ?: 16
                val pwd = generatePassword(len)
                copyWithAutoClear("generated_password", pwd)
                if (showPlain) {
                    "Generated ($len chars): $pwd\n(Copied to clipboard — auto-clears in 30s)"
                } else {
                    "Generated ($len chars): •••••••••••• (hidden — pass '--show' to reveal)\n(Copied to clipboard — auto-clears in 30s)"
                }
            }

            "check" -> {
                val pwd = parts.drop(1).joinToString(" ")
                if (pwd.isEmpty()) "Usage: check <password>" else checkStrength(pwd)
            }

            "encrypt" -> {
                val key = sessionKey ?: return "Vault is LOCKED. Run 'unlock <master_key>' first."
                val plain = parts.drop(1).joinToString(" ")
                if (plain.isEmpty()) "Usage: encrypt <secret_text>"
                else "Ciphertext: ${encryptAes(key, plain)}"
            }

            "decrypt" -> {
                val key = sessionKey ?: return "Vault is LOCKED. Run 'unlock <master_key>' first."
                if (parts.size < 2) "Usage: decrypt <base64_cipher>"
                else "Decrypted: ${decryptAes(key, parts[1])}"
            }

            "history" -> {
                if (commandHistory.isEmpty()) "No commands recorded yet."
                else commandHistory.mapIndexed { idx, item -> "  ${idx + 1}. $item" }.joinToString("\n")
            }

            "clear" -> null

            else -> "Unknown command: '$cmd'. Type 'help' for options."
        }
    }

    fun lockSession() {
        sessionKey = null
    }

    private fun copyWithAutoClear(label: String, secret: String) {
        clearClipboardRunnable?.let { mainHandler.removeCallbacks(it) }

        val clip = ClipData.newPlainText(label, secret).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                description.extras = PersistableBundle().apply {
                    putBoolean("android.content.extra.IS_SENSITIVE", true)
                }
            }
        }
        clipboard.setPrimaryClip(clip)

        val wipeTask = Runnable {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboard.clearPrimaryClip()
            } else {
                clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
            }
        }
        clearClipboardRunnable = wipeTask
        mainHandler.postDelayed(wipeTask, 30_000L)
    }

    private fun generatePassword(length: Int): String {
        val chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!@#$%^&*()-_=+"
        val random = SecureRandom()
        return (1..length).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    private fun checkStrength(pwd: String): String {
        var score = 0
        if (pwd.length >= 12) score += 2 else if (pwd.length >= 8) score += 1
        if (pwd.any { it.isUpperCase() }) score++
        if (pwd.any { it.isLowerCase() }) score++
        if (pwd.any { it.isDigit() }) score++
        if (pwd.any { !it.isLetterOrDigit() }) score++

        val rating = when {
            score >= 5 -> "STRONG"
            score >= 3 -> "MODERATE"
            else -> "WEAK"
        }
        return "Strength: $rating (Score: $score/6, Length: ${pwd.length})"
    }

    private fun deriveKey(masterKey: String): SecretKeySpec {
        val digest = MessageDigest.getInstance("SHA-256")
        return SecretKeySpec(digest.digest(masterKey.toByteArray(Charsets.UTF_8)), "AES")
    }

    private fun encryptAes(key: SecretKeySpec, plainText: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    private fun decryptAes(key: SecretKeySpec, base64Data: String): String {
        return try {
            val raw = Base64.decode(base64Data, Base64.NO_WRAP)
            val iv = raw.copyOfRange(0, 12)
            val cipherBytes = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (e: Exception) {
            "ERROR: Invalid key or corrupted ciphertext."
        }
    }
}