package com.rc.admin.data

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import com.rc.admin.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AdminOpType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(exception: Throwable, operationType: AdminOpType, path: String?): String {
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
    Log.e("AdminFirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

class AdminRepository(private val context: Context) {

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))

    fun observeAgents(adminUid: String): Flow<Result<List<AdminAgentDoc>>> {
        val path = "admins/$adminUid/agents"
        return flow {
            emitAll(
                db.collection("admins")
                    .document(adminUid)
                    .collection("agents")
                    .orderBy("updatedAt", Query.Direction.DESCENDING)
                    .snapshots()
                    .map { snapshot ->
                        val list = snapshot.toObjects(
                            AdminAgentDoc::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        Result.success(list)
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.LIST, path)
            emit(Result.failure(root))
        }
    }

    suspend fun createAgent(
        adminUid: String,
        agentName: String,
        stexApiKey: String,
        mkApiKey: String,
        slApiKey: String,
        arzenApiKey: String
    ): Result<AdminAgentDoc> = withContext(Dispatchers.IO) {
        val cleanName = agentName.trim()
        if (cleanName.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্টের নাম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val cleanStex = stexApiKey.trim()
        val cleanMk = mkApiKey.trim()
        val cleanSl = slApiKey.trim()
        val cleanArzen = arzenApiKey.trim()

        val agentId = "ag_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            val agentPayload = mapOf(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "stexApiKey" to cleanStex,
                "mkApiKey" to cleanMk,
                "slApiKey" to cleanSl,
                "arzenApiKey" to cleanArzen,
                "status" to AdminAgentDoc.STATUS_ACTIVE,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val lockPayload = mapOf(
                "adminUid" to adminUid,
                "agentName" to cleanName,
                "status" to AdminAgentDoc.STATUS_ACTIVE,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            db.runBatch { batch ->
                batch.set(agentRef, agentPayload)
                batch.set(lockRef, lockPayload)
            }.await()

            Result.success(
                AdminAgentDoc(
                    id = agentId,
                    adminUid = adminUid,
                    agentName = cleanName,
                    stexApiKey = cleanStex,
                    mkApiKey = cleanMk,
                    slApiKey = cleanSl,
                    arzenApiKey = cleanArzen,
                    status = AdminAgentDoc.STATUS_ACTIVE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.CREATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun updateAgent(
        adminUid: String,
        agentId: String,
        agentName: String,
        stexApiKey: String,
        mkApiKey: String,
        slApiKey: String,
        arzenApiKey: String
    ): Result<AdminAgentDoc> = withContext(Dispatchers.IO) {
        val cleanName = agentName.trim()
        if (cleanName.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("এজেন্টের নাম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        val cleanStex = stexApiKey.trim()
        val cleanMk = mkApiKey.trim()
        val cleanSl = slApiKey.trim()
        val cleanArzen = arzenApiKey.trim()
        val agentPath = "admins/$adminUid/agents/$agentId"

        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            db.runBatch { batch ->
                batch.update(
                    agentRef,
                    mapOf(
                        "agentName" to cleanName,
                        "stexApiKey" to cleanStex,
                        "mkApiKey" to cleanMk,
                        "slApiKey" to cleanSl,
                        "arzenApiKey" to cleanArzen,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    lockRef,
                    mapOf(
                        "agentName" to cleanName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(
                AdminAgentDoc(
                    id = agentId,
                    adminUid = adminUid,
                    agentName = cleanName,
                    stexApiKey = cleanStex,
                    mkApiKey = cleanMk,
                    slApiKey = cleanSl,
                    arzenApiKey = cleanArzen,
                    status = AdminAgentDoc.STATUS_ACTIVE
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun setAgentBlocked(
        adminUid: String,
        agentId: String,
        blocked: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val newStatus = if (blocked) AdminAgentDoc.STATUS_BLOCKED else AdminAgentDoc.STATUS_ACTIVE
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            db.runBatch { batch ->
                batch.update(
                    agentRef,
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    lockRef,
                    mapOf(
                        "status" to newStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, agentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAgent(
        adminUid: String,
        agentId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val agentPath = "admins/$adminUid/agents/$agentId"
        try {
            val agentRef = db.collection("admins").document(adminUid)
                .collection("agents").document(agentId)
            val lockRef = db.collection("agent_locks").document(agentId)

            db.runBatch { batch ->
                batch.delete(agentRef)
                batch.delete(lockRef)
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.DELETE, agentPath)
            Result.failure(e)
        }
    }

    fun observeAdminCredentials(adminUid: String): Flow<Result<AdminCredentialsDoc?>> {
        val path = "admins/$adminUid/security/credentials"
        return flow {
            emitAll(
                db.collection("admins")
                    .document(adminUid)
                    .collection("security")
                    .document("credentials")
                    .snapshots()
                    .map { snapshot ->
                        if (!snapshot.exists()) {
                            Result.success(null)
                        } else {
                            val doc = snapshot.toObject(
                                AdminCredentialsDoc::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            Result.success(doc)
                        }
                    }
            )
        }.catch { e ->
            val firestoreError = generateSequence(e) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && e is CancellationException) throw e
            val root = firestoreError ?: e
            handleFirestoreError(root, AdminOpType.GET, path)
            emit(Result.failure(root))
        }
    }

    suspend fun claimAdminCredentials(
        adminUid: String,
        username: String,
        password: String
    ): Result<AdminCredentialsDoc> = withContext(Dispatchers.IO) {
        val cleanUser = username.trim()
        if (cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (password.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"))
        }

        val path = "admins/$adminUid/security/credentials"
        try {
            val docRef = db.collection("admins").document(adminUid)
                .collection("security").document("credentials")
            val existing = docRef.get().await()
            if (existing.exists()) {
                return@withContext Result.failure(IllegalStateException("এই অ্যাডমিন অ্যাকাউন্টে ইতিমধ্যেই লগইন পাসওয়ার্ড সেট করা আছে।"))
            }

            val hashed = PasswordHasher.hashNewPassword(password)
            val payload = mapOf(
                "adminUid" to adminUid,
                "username" to cleanUser,
                "passwordSalt" to hashed.saltBase64,
                "passwordHash" to hashed.hashBase64,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                AdminCredentialsDoc(
                    id = "credentials",
                    adminUid = adminUid,
                    username = cleanUser,
                    passwordSalt = hashed.saltBase64,
                    passwordHash = hashed.hashBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAdminCredentials(
        adminUid: String,
        newUsername: String,
        newPassword: String
    ): Result<AdminCredentialsDoc> = withContext(Dispatchers.IO) {
        val cleanUser = newUsername.trim()
        if (cleanUser.length !in 2..40) {
            return@withContext Result.failure(IllegalArgumentException("ইউজারনেম ২ থেকে ৪০ অক্ষরের মধ্যে হতে হবে।"))
        }
        if (newPassword.length < 6) {
            return@withContext Result.failure(IllegalArgumentException("নতুন পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"))
        }

        val path = "admins/$adminUid/security/credentials"
        try {
            val docRef = db.collection("admins").document(adminUid)
                .collection("security").document("credentials")
            val hashed = PasswordHasher.hashNewPassword(newPassword)
            docRef.update(
                mapOf(
                    "username" to cleanUser,
                    "passwordSalt" to hashed.saltBase64,
                    "passwordHash" to hashed.hashBase64,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                AdminCredentialsDoc(
                    id = "credentials",
                    adminUid = adminUid,
                    username = cleanUser,
                    passwordSalt = hashed.saltBase64,
                    passwordHash = hashed.hashBase64
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, AdminOpType.UPDATE, path)
            Result.failure(e)
        }
    }
}

