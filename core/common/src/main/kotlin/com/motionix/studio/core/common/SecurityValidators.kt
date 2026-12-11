package com.motionix.studio.core.common

import java.io.File
import java.security.MessageDigest

object SecurityValidators {
    const val MAX_ARCHIVE_ENTRIES = 2048
    const val MAX_ARCHIVE_UNCOMPRESSED_BYTES = 2L * 1024L * 1024L * 1024L // 2 GiB safety limit

    private val secretPatterns = listOf(
        Regex("AIza[0-9A-Za-z\\-_]{20,}"),
        Regex("Bearer\\s+[A-Za-z0-9\\-._~+/]+=*", RegexOption.IGNORE_CASE),
        Regex("(?i)(password|secret|token|api_key|apikey)\\s*[:=]\\s*\\S+"),
        Regex("/storage/emulated/\\d+/[^\\s]+"),
        Regex("content://[^\\s]+")
    )

    /**
     * Prevents Zip-Slip directory traversal by enforcing canonical path containment inside [targetDir].
     */
    fun validateZipEntryPath(targetDir: File, entryName: String): File {
        require(!entryName.contains('\u0000')) { "Null byte in zip entry name" }
        val normalized = entryName.replace('\\', '/')
        require(!normalized.startsWith("/")) { "Absolute zip entry rejected: $entryName" }
        val destCanonical = targetDir.canonicalFile
        val resolved = File(destCanonical, normalized).canonicalFile
        val prefix = destCanonical.path.let { if (it.endsWith(File.separator)) it else it + File.separator }
        if (resolved.path != destCanonical.path && !resolved.path.startsWith(prefix)) {
            throw SecurityException("Zip-Slip traversal attempt blocked: $entryName")
        }
        return resolved
    }

    fun redactSensitiveText(input: String): String {
        var result = input
        for (pattern in secretPatterns) {
            result = pattern.replace(result, "[REDACTED]")
        }
        return result
    }

    fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
