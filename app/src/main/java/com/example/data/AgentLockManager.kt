package com.example.data

import android.content.Context
import android.util.Base64
import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONObject

@Keep
@IgnoreExtraProperties
data class AgentLockDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val agentName: String = "",
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AgentLockConfig(
    val isLocked: Boolean = false,
    val agentId: String = "",
    val agentName: String = "",
    val adminUid: String = "",
    val stexApiKey: String = "",
    val mkApiKey: String = "",
    val slApiKey: String = "",
    val arzenApiKey: String = ""
)

sealed interface AgentLockStatus {
    data object Unlocked : AgentLockStatus
    data class Active(val agentName: String) : AgentLockStatus
    data class Blocked(val reason: String) : AgentLockStatus
}

object AgentLockManager {
    private const val TAG = "AgentLockManager"
    const val ASSET_LOCK_FILE = "agent_lock.json"

    @Volatile
    private var cachedConfig: AgentLockConfig? = null

    fun getConfig(context: Context): AgentLockConfig {
        cachedConfig?.let { return it }
        val loaded = readFromAssets(context.applicationContext)
        cachedConfig = loaded
        return loaded
    }

    private fun readFromAssets(context: Context): AgentLockConfig {
        return try {
            val raw = context.assets.open(ASSET_LOCK_FILE).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(raw)
            val locked = json.optBoolean("locked", false)
            val agentId = json.optString("agentId", "").trim()
            val agentName = json.optString("agentName", "").trim()
            val adminUid = json.optString("adminUid", "").trim()
            val payloadEncoded = json.optString("payload", "").trim()

            if (!locked || agentId.isEmpty() || agentName.isEmpty()) {
                return AgentLockConfig(isLocked = false)
            }

            val keysJson = if (payloadEncoded.isNotEmpty()) {
                JSONObject(decodePayload(payloadEncoded, agentId))
            } else {
                JSONObject()
            }

            AgentLockConfig(
                isLocked = true,
                agentId = agentId,
                agentName = agentName,
                adminUid = adminUid,
                stexApiKey = keysJson.optString("stex", "").trim(),
                mkApiKey = keysJson.optString("mk", "").trim(),
                slApiKey = keysJson.optString("sl", "").trim(),
                arzenApiKey = keysJson.optString("arzen", "").trim()
            )
        } catch (_: Exception) {
            AgentLockConfig(isLocked = false)
        }
    }

    private fun decodePayload(encodedBase64: String, agentId: String): String {
        val cipherBytes = Base64.decode(encodedBase64, Base64.DEFAULT)
        val keyBytes = ("rc_agent_lock_$agentId").toByteArray(Charsets.UTF_8)
        val out = ByteArray(cipherBytes.size)
        for (i in cipherBytes.indices) {
            val k = keyBytes[i % keyBytes.size].toInt() and 0xFF
            val mix = (i * 41 + 0x5D) and 0xFF
            out[i] = ((cipherBytes[i].toInt() and 0xFF) xor k xor mix).toByte()
        }
        return String(out, Charsets.UTF_8)
    }

    fun observeAgentLockStatus(
        db: FirebaseFirestore,
        agentId: String
    ): Flow<AgentLockStatus> {
        val docRef = db.collection("agent_locks").document(agentId)
        return docRef.snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) {
                    AgentLockStatus.Blocked(
                        "অ্যাডমিন এই এজেন্ট অ্যাকাউন্টটি রিমুভ করেছেন। আপনার API ও অ্যাপ ব্যবহারের অ্যাক্সেস স্থায়ীভাবে বন্ধ করা হয়েছে।"
                    )
                } else {
                    val doc = snapshot.toObject(
                        AgentLockDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    val status = doc?.status?.trim()?.uppercase() ?: "BLOCKED"
                    if (status == "ACTIVE") {
                        AgentLockStatus.Active(doc?.agentName?.ifBlank { "Agent" } ?: "Agent")
                    } else {
                        AgentLockStatus.Blocked(
                            "অ্যাডমিন সাময়িকভাবে আপনার এজেন্ট অ্যাক্সেস ও API ব্লক করেছেন। অনুগ্রহ করে অ্যাডমিনের সাথে যোগাযোগ করুন।"
                        )
                    }
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                handleFirestoreError(root, OperationType.GET, "agent_locks/$agentId")
                Log.w(TAG, "Error observing agent lock for $agentId", root)
                if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    emit(
                        AgentLockStatus.Blocked(
                            "আপনার এজেন্ট লাইসেন্স যাচাই করা যায়নি অথবা অ্যাডমিন কর্তৃক অ্যাক্সেস বন্ধ করা হয়েছে।"
                        )
                    )
                }
            }
    }
}
