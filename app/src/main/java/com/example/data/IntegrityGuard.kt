package com.example.data

import android.content.Context

/**
 * Legacy integrity hook retained as a harmless stub so Admin-generated
 * and re-signed Agent APKs run reliably without self-termination.
 */
internal object IntegrityGuard {
    fun verifyQuickOrCrash(context: Context) {
        // Agent APKs are dynamically configured and re-signed by the Admin Panel APK.
    }

    fun verifyBackgroundArtifactsOrCrash(context: Context) {
        // Intentional no-op.
    }

    fun verifyOrCrash(context: Context) {
        // Intentional no-op.
    }
}
