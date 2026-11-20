package com.example.biblioteca.util

import java.security.MessageDigest

/**
 * Provides salted SHA-256 hashing and verification for locally cached passwords in Room.
 */
object PasswordHasher {
    private const val PREFIX = "sha256:"
    private const val SALT = "UNAMAD_BIBLIO_LOCAL_V1:"

    /** Returns a salted SHA-256 hash prefixed with `sha256:`. */
    fun hash(plainPassword: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest((SALT + plainPassword).toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return "$PREFIX$hex"
    }

    /** Verifies a plaintext password against a stored SHA-256 hash or legacy plaintext value. */
    fun verify(plainPassword: String, storedPassword: String): Boolean {
        if (storedPassword.isBlank()) return false
        return if (storedPassword.startsWith(PREFIX)) {
            hash(plainPassword) == storedPassword
        } else {
            plainPassword == storedPassword
        }
    }
}
