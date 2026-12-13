package com.rc.admin

import com.rc.admin.apk.AgentApkBuilder
import com.rc.admin.apk.ApkV2Signer
import com.rc.admin.apk.X509SelfSignedCert
import com.rc.admin.data.AdminAgentDoc
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ApkSignerTest {

    @Test
    fun payloadEncodeAndDecodeMatchesAgentContract() {
        val agentId = "ag_1234567890"
        val encoded = AgentApkBuilder.encodePayload(
            stex = "stex_secret_1",
            mk = "mk_secret_2",
            sl = "sl_secret_3",
            arzen = "arzen_secret_4",
            agentId = agentId
        )

        val cipherBytes = Base64.getDecoder().decode(encoded)
        val keyBytes = "rc_agent_lock_$agentId".toByteArray(Charsets.UTF_8)
        val out = ByteArray(cipherBytes.size)
        for (i in cipherBytes.indices) {
            val k = keyBytes[i % keyBytes.size].toInt() and 0xFF
            val mix = (i * 41 + 0x5D) and 0xFF
            out[i] = ((cipherBytes[i].toInt() and 0xFF) xor k xor mix).toByte()
        }
        val decoded = String(out, Charsets.UTF_8)
        assertTrue(decoded.contains("stex_secret_1"))
        assertTrue(decoded.contains("mk_secret_2"))
        assertTrue(decoded.contains("sl_secret_3"))
        assertTrue(decoded.contains("arzen_secret_4"))
    }

    @Test
    fun v2SignedApkPassesAndroidSdkApksignerVerify() {
        val apksigner = File("/opt/android/sdk/build-tools/36.0.0/apksigner")
        if (!apksigner.exists()) return

        val baseOut = ByteArrayOutputStream()
        ZipOutputStream(baseOut).use { zos ->
            zos.putNextEntry(ZipEntry("AndroidManifest.xml"))
            zos.write("manifest-placeholder".toByteArray())
            zos.closeEntry()

            val arscData = "resources-placeholder".toByteArray()
            val arscEntry = ZipEntry("resources.arsc").apply {
                method = ZipEntry.STORED
                size = arscData.size.toLong()
                compressedSize = arscData.size.toLong()
                crc = java.util.zip.CRC32().apply { update(arscData) }.value
            }
            zos.putNextEntry(arscEntry)
            zos.write(arscData)
            zos.closeEntry()
        }

        val doc = AdminAgentDoc(
            id = "ag_unit_test_1",
            adminUid = "admin_1",
            agentName = "Rahim Agent",
            stexApiKey = "k1",
            mkApiKey = "k2",
            slApiKey = "k3",
            arzenApiKey = "k4"
        )
        val lockBytes = AgentApkBuilder.buildAgentLockJsonBytes(doc)
        val identity = X509SelfSignedCert.generateInMemory("CN=UnitTestSigner")

        val tempApk = File.createTempFile("agent_signed_test_", ".apk")
        try {
            tempApk.outputStream().use { out ->
                ApkV2Signer.repackageAndSign(
                    baseApkStream = ByteArrayInputStream(baseOut.toByteArray()),
                    extraEntries = mapOf(AgentApkBuilder.AGENT_LOCK_ENTRY to lockBytes),
                    identity = identity,
                    output = out
                )
            }

            val proc = ProcessBuilder(
                apksigner.absolutePath,
                "verify",
                "--min-sdk-version", "24",
                "--verbose",
                tempApk.absolutePath
            ).redirectErrorStream(true).start()

            val output = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            assertEquals("apksigner verify failed:\n$output", 0, code)
            assertTrue(output.contains("Verified using v2 scheme (APK Signature Scheme v2): true"))

            ZipInputStream(tempApk.inputStream()).use { zis ->
                var foundLock = false
                var e = zis.nextEntry
                while (e != null) {
                    if (e.name == AgentApkBuilder.AGENT_LOCK_ENTRY) {
                        val content = String(zis.readBytes(), Charsets.UTF_8)
                        assertTrue(content.contains("Rahim Agent"))
                        foundLock = true
                    }
                    zis.closeEntry()
                    e = zis.nextEntry
                }
                assertTrue(foundLock)
            }
        } finally {
            tempApk.delete()
        }
    }

    @Test
    fun realAgentBaseApkRepackagePassesApksignerVerify() {
        val apksigner = File("/opt/android/sdk/build-tools/36.0.0/apksigner")
        val baseApk = File("src/main/assets/agent_base.apk")
        if (!apksigner.exists() || !baseApk.exists()) return

        val doc = AdminAgentDoc(
            id = "ag_real_base_test",
            adminUid = "admin_real",
            agentName = "Real Agent Test",
            stexApiKey = "stex-key-123",
            mkApiKey = "mk-key-456",
            slApiKey = "",
            arzenApiKey = "arzen-key-789"
        )
        val lockBytes = AgentApkBuilder.buildAgentLockJsonBytes(doc)
        val identity = X509SelfSignedCert.generateInMemory("CN=RealBaseSigner")

        val tempApk = File.createTempFile("real_agent_signed_", ".apk")
        try {
            baseApk.inputStream().buffered().use { baseIn ->
                tempApk.outputStream().buffered().use { out ->
                    ApkV2Signer.repackageAndSign(
                        baseApkStream = baseIn,
                        extraEntries = mapOf(AgentApkBuilder.AGENT_LOCK_ENTRY to lockBytes),
                        identity = identity,
                        output = out
                    )
                }
            }

            val proc = ProcessBuilder(
                apksigner.absolutePath,
                "verify",
                "--min-sdk-version", "24",
                "--verbose",
                tempApk.absolutePath
            ).redirectErrorStream(true).start()

            val output = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            assertEquals("Real agent APK apksigner verify failed:\n$output", 0, code)
            assertTrue(output.contains("Verified using v2 scheme (APK Signature Scheme v2): true"))
        } finally {
            tempApk.delete()
        }
    }

    @Test
    fun passwordHasherVerifiesValidAndRejectsInvalidPasswords() {
        val hashed = com.rc.admin.data.PasswordHasher.hashNewPassword("TestPass@123")
        assertTrue(hashed.saltBase64.length >= 16)
        assertTrue(hashed.hashBase64.length >= 32)
        assertTrue(
            com.rc.admin.data.PasswordHasher.verifyPassword(
                "TestPass@123",
                hashed.saltBase64,
                hashed.hashBase64
            )
        )
        org.junit.Assert.assertFalse(
            com.rc.admin.data.PasswordHasher.verifyPassword(
                "WrongPass@123",
                hashed.saltBase64,
                hashed.hashBase64
            )
        )
    }
}
