package com.rc.admin.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AdminAgentDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val agentName: String = "",
    val stexApiKey: String = "",
    val mkApiKey: String = "",
    val slApiKey: String = "",
    val arzenApiKey: String = "",
    val status: String = STATUS_ACTIVE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isActive: Boolean
        get() = status.equals(STATUS_ACTIVE, ignoreCase = true)

    fun activePanels(): List<String> = buildList {
        if (stexApiKey.isNotBlank()) add("STEX")
        if (mkApiKey.isNotBlank()) add("MK Network")
        if (slApiKey.isNotBlank()) add("SL Virtual")
        if (arzenApiKey.isNotBlank()) add("ArzenSms")
    }

    companion object {
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_BLOCKED = "BLOCKED"
    }
}

@Keep
@IgnoreExtraProperties
data class AdminCredentialsDoc(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val username: String = "",
    val passwordSalt: String = "",
    val passwordHash: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

