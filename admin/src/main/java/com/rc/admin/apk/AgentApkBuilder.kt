package com.rc.admin.apk

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.rc.admin.data.AdminAgentDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class BuiltAgentApk(
    val fileName: String,
    val cacheFile: File,
    val shareUri: Uri,
    val downloadsDisplayPath: String
)

object AgentApkBuilder {

    const val BASE_APK_ASSET = "agent_base.apk"
    const val AGENT_LOCK_ENTRY = "assets/agent_lock.json"

    private fun jsonEscape(value: String): String = buildString(value.length + 4) {
        append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch < ' ') {
                    append(String.format("\\u%04x", ch.code))
                } else {
                    append(ch)
                }
            }
        }
        append('"')
    }

    fun buildAgentLockJsonBytes(agent: AdminAgentDoc): ByteArray {
        val encodedPayload = encodePayload(
            stex = agent.stexApiKey,
            mk = agent.mkApiKey,
            sl = agent.slApiKey,
            arzen = agent.arzenApiKey,
            agentId = agent.id
        )
        val json = buildString {
            append('{')
            append("\"locked\":true,")
            append("\"agentId\":").append(jsonEscape(agent.id)).append(',')
            append("\"agentName\":").append(jsonEscape(agent.agentName)).append(',')
            append("\"adminUid\":").append(jsonEscape(agent.adminUid)).append(',')
            append("\"payload\":").append(jsonEscape(encodedPayload))
            append('}')
        }
        return json.toByteArray(Charsets.UTF_8)
    }

    fun encodePayload(
        stex: String,
        mk: String,
        sl: String,
        arzen: String,
        agentId: String
    ): String {
        val plain = buildString {
            append('{')
            append("\"stex\":").append(jsonEscape(stex.trim())).append(',')
            append("\"mk\":").append(jsonEscape(mk.trim())).append(',')
            append("\"sl\":").append(jsonEscape(sl.trim())).append(',')
            append("\"arzen\":").append(jsonEscape(arzen.trim()))
            append('}')
        }.toByteArray(Charsets.UTF_8)

        val keyBytes = ("rc_agent_lock_$agentId").toByteArray(Charsets.UTF_8)
        val out = ByteArray(plain.size)
        for (i in plain.indices) {
            val k = keyBytes[i % keyBytes.size].toInt() and 0xFF
            val mix = (i * 41 + 0x5D) and 0xFF
            out[i] = ((plain[i].toInt() and 0xFF) xor k xor mix).toByte()
        }
        return encodeBase64(out)
    }

    private fun encodeBase64(bytes: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0
            val triple = (b0 shl 16) or (b1 shl 8) or b2

            sb.append(alphabet[(triple ushr 18) and 0x3F])
            sb.append(alphabet[(triple ushr 12) and 0x3F])
            sb.append(if (hasB1) alphabet[(triple ushr 6) and 0x3F] else '=')
            sb.append(if (hasB2) alphabet[triple and 0x3F] else '=')
            i += 3
        }
        return sb.toString()
    }

    suspend fun buildAndExportAgentApk(
        context: Context,
        agent: AdminAgentDoc
    ): Result<BuiltAgentApk> = withContext(Dispatchers.IO) {
        try {
            val appCtx = context.applicationContext
            val safeName = agent.agentName.trim()
                .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
                .trim('_')
                .ifBlank { "agent" }
                .take(28)
            val shortId = agent.id.takeLast(6)
            val fileName = "RCcreateFB_Agent_${safeName}_$shortId.apk"

            val outDir = File(appCtx.cacheDir, "apks").apply { mkdirs() }
            val outFile = File(outDir, fileName)

            val lockBytes = buildAgentLockJsonBytes(agent)
            val identity = X509SelfSignedCert.loadOrCreate(appCtx)

            appCtx.assets.open(BASE_APK_ASSET).use { baseIn ->
                outFile.outputStream().buffered().use { apkOut ->
                    ApkV2Signer.repackageAndSign(
                        baseApkStream = baseIn,
                        extraEntries = mapOf(AGENT_LOCK_ENTRY to lockBytes),
                        identity = identity,
                        output = apkOut
                    )
                }
            }

            val downloadsPath = saveToDownloads(appCtx, outFile, fileName)
            val shareUri = FileProvider.getUriForFile(
                appCtx,
                "${appCtx.packageName}.fileprovider",
                outFile
            )

            Result.success(
                BuiltAgentApk(
                    fileName = fileName,
                    cacheFile = outFile,
                    shareUri = shareUri,
                    downloadsDisplayPath = downloadsPath
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Suppress("DEPRECATION")
    private fun saveToDownloads(context: Context, sourceFile: File, fileName: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    resolver.openOutputStream(uri)?.use { dst ->
                        sourceFile.inputStream().use { src -> src.copyTo(dst) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    "Download/$fileName"
                } else {
                    sourceFile.name
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloadsDir.exists()) downloadsDir.mkdirs()
                val dst = File(downloadsDir, fileName)
                sourceFile.copyTo(dst, overwrite = true)
                "Download/$fileName"
            }
        } catch (_: Exception) {
            sourceFile.name
        }
    }
}
