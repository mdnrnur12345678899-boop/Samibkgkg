package com.example.data

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        Firebase.auth.currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class UsedPhotoDoc(
    @DocumentId val id: String = "",
    val photoKey: String = "",
    val category: String = "male",
    val photoIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AppControlStatus(
    val isEnabled: Boolean = true,
    val noticeMessage: String = FirebaseConfig.DEFAULT_OFF_NOTICE,
    val telegramUrl: String = FirebaseConfig.DEFAULT_TELEGRAM_URL
)

object FirebaseManager {

    private const val PREF_CACHE = "FBToolFirebaseCache"
    private const val KEY_APP_ENABLED = "app_control_enabled"
    private const val KEY_OFF_NOTICE = "app_control_notice"
    private const val KEY_TELEGRAM_URL = "app_control_telegram"

    fun getFirestore(context: Context): FirebaseFirestore {
        val appCtx = context.applicationContext
        if (FirebaseApp.getApps(appCtx).isEmpty()) {
            FirebaseApp.initializeApp(appCtx)
        }
        val dbId = appCtx.getString(R.string.firestore_database_id)
        return FirebaseFirestore.getInstance(dbId)
    }

    private fun currentUserIdOrNull(): String? = try {
        Firebase.auth.currentUser?.uid?.takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    fun getCachedAppControlStatus(context: Context): AppControlStatus {
        val sp = context.getSharedPreferences(PREF_CACHE, Context.MODE_PRIVATE)
        val lock = AgentLockManager.getConfig(context)
        val cachedEnabled = if (lock.isLocked) sp.getBoolean(KEY_APP_ENABLED, true) else true
        return AppControlStatus(
            isEnabled = cachedEnabled,
            noticeMessage = (sp.getString(KEY_OFF_NOTICE, FirebaseConfig.DEFAULT_OFF_NOTICE)
                ?: FirebaseConfig.DEFAULT_OFF_NOTICE).ifBlank { FirebaseConfig.DEFAULT_OFF_NOTICE },
            telegramUrl = (sp.getString(KEY_TELEGRAM_URL, FirebaseConfig.DEFAULT_TELEGRAM_URL)
                ?: FirebaseConfig.DEFAULT_TELEGRAM_URL).ifBlank { FirebaseConfig.DEFAULT_TELEGRAM_URL }
        )
    }

    suspend fun fetchAppControlStatus(context: Context): AppControlStatus = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val lock = AgentLockManager.getConfig(appCtx)
        if (!lock.isLocked) {
            appCtx.getSharedPreferences(PREF_CACHE, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_APP_ENABLED, true)
                .apply()
            return@withContext AppControlStatus(
                isEnabled = true,
                noticeMessage = FirebaseConfig.DEFAULT_OFF_NOTICE,
                telegramUrl = FirebaseConfig.DEFAULT_TELEGRAM_URL
            )
        }

        val path = "agent_locks/${lock.agentId}"
        try {
            val db = getFirestore(appCtx)
            val snap = db.collection("agent_locks").document(lock.agentId).get().await()
            val enabled = if (!snap.exists()) {
                false
            } else {
                val doc = snap.toObject(
                    AgentLockDoc::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                doc?.status?.equals("ACTIVE", ignoreCase = true) == true
            }
            val notice = if (!snap.exists()) {
                "অ্যাডমিন এই এজেন্ট অ্যাকাউন্টটি রিমুভ করেছেন। আপনার API ও অ্যাপ ব্যবহারের অ্যাক্সেস বন্ধ করা হয়েছে।"
            } else if (!enabled) {
                "অ্যাডমিন সাময়িকভাবে আপনার এজেন্ট অ্যাক্সেস ও API ব্লক করেছেন।"
            } else {
                FirebaseConfig.DEFAULT_OFF_NOTICE
            }
            appCtx.getSharedPreferences(PREF_CACHE, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_APP_ENABLED, enabled)
                .putString(KEY_OFF_NOTICE, notice)
                .apply()
            return@withContext AppControlStatus(
                isEnabled = enabled,
                noticeMessage = notice,
                telegramUrl = FirebaseConfig.DEFAULT_TELEGRAM_URL
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "$path (agentId=${lock.agentId})")
        }
        getCachedAppControlStatus(appCtx)
    }

    enum class PhotoClaimStatus {
        CLAIMED,
        ALREADY_CLAIMED,
        ERROR_LOCAL_ONLY
    }

    suspend fun syncAllClaimedPhotoKeys(context: Context): Map<String, Set<Int>> = withContext(Dispatchers.IO) {
        val uid = currentUserIdOrNull() ?: return@withContext emptyMap()
        val path = "users/$uid/used_photos"
        try {
            val db = getFirestore(context)
            val snap = db.collection("users").document(uid).collection("used_photos").get().await()
            val grouped = mutableMapOf<String, MutableSet<Int>>()
            val items = snap.toObjects(UsedPhotoDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            for (item in items) {
                val cat = item.category.lowercase()
                val idx = item.photoIndex.toInt()
                if (cat.isNotEmpty() && idx in 0 until PpCategory.TOTAL_BUILTIN_PHOTOS) {
                    grouped.getOrPut(cat) { mutableSetOf() }.add(idx)
                }
            }
            return@withContext grouped
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            emptyMap()
        }
    }

    suspend fun releaseUnclaimedPhotoKey(context: Context, photoKey: String) = withContext(Dispatchers.IO) {
        val cleanKey = photoKey.trim()
        val uid = currentUserIdOrNull() ?: return@withContext
        if (cleanKey.isEmpty()) return@withContext
        val path = "users/$uid/used_photos/$cleanKey"
        try {
            getFirestore(context).collection("users").document(uid)
                .collection("used_photos").document(cleanKey)
                .delete()
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
        }
    }

    suspend fun syncClaimedPhotoIndices(context: Context, categoryPrefix: String): Set<Int> {
        val prefix = categoryPrefix.trim().lowercase()
        if (prefix.isEmpty()) return emptySet()
        return syncAllClaimedPhotoKeys(context)[prefix] ?: emptySet()
    }

    suspend fun claimPhotoAtomically(context: Context, photoKey: String): PhotoClaimStatus = withContext(Dispatchers.IO) {
        val cleanKey = photoKey.trim()
        val uid = currentUserIdOrNull() ?: return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        val sep = cleanKey.lastIndexOf('_')
        if (sep <= 0 || sep >= cleanKey.length - 1) return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        val cat = cleanKey.substring(0, sep).lowercase()
        val idx = cleanKey.substring(sep + 1).toIntOrNull() ?: return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        if (cat !in setOf("male", "female", "nature") || idx !in 0 until PpCategory.TOTAL_BUILTIN_PHOTOS) {
            return@withContext PhotoClaimStatus.ERROR_LOCAL_ONLY
        }
        val path = "users/$uid/used_photos/$cleanKey"
        try {
            val docRef = getFirestore(context).collection("users").document(uid)
                .collection("used_photos").document(cleanKey)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                return@withContext PhotoClaimStatus.ALREADY_CLAIMED
            }
            val payload = mapOf(
                "photoKey" to cleanKey,
                "category" to cat,
                "photoIndex" to idx.toLong(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            PhotoClaimStatus.CLAIMED
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            PhotoClaimStatus.ERROR_LOCAL_ONLY
        }
    }

    suspend fun isPhotoClaimed(context: Context, photoKey: String): Boolean = withContext(Dispatchers.IO) {
        val cleanKey = photoKey.trim()
        val uid = currentUserIdOrNull() ?: return@withContext false
        if (cleanKey.isEmpty()) return@withContext false
        val path = "users/$uid/used_photos/$cleanKey"
        try {
            getFirestore(context).collection("users").document(uid)
                .collection("used_photos").document(cleanKey)
                .get().await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            false
        }
    }

    suspend fun markPhotoClaimed(context: Context, photoKey: String) {
        claimPhotoAtomically(context, photoKey)
    }
}
