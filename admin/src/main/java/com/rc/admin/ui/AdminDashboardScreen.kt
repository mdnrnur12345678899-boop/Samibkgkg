package com.rc.admin.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.admin.apk.BuiltAgentApk
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminBgDark
import com.rc.admin.ui.theme.AdminCyan
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminRed
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted
import com.rc.admin.viewmodel.AdminUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminDashboardScreen(
    adminEmail: String,
    adminUsername: String,
    uiState: AdminUiState,
    onLockPanel: () -> Unit,
    onChangeCredentials: (currentPassword: String, newUsername: String, newPassword: String, done: (Boolean, String?) -> Unit) -> Unit,
    onSignOut: () -> Unit,
    onCreateAgent: (name: String, stex: String, mk: String, sl: String, arzen: String, done: (Boolean) -> Unit) -> Unit,
    onUpdateAgent: (agentId: String, name: String, stex: String, mk: String, sl: String, arzen: String, done: (Boolean) -> Unit) -> Unit,
    onDownloadAgentApk: (AdminAgentDoc) -> Unit,
    onToggleBlock: (AdminAgentDoc) -> Unit,
    onRemoveAgent: (AdminAgentDoc) -> Unit,
    onClearBanner: () -> Unit,
    onDismissBuiltApk: () -> Unit
) {
    val context = LocalContext.current
    var showFormSheet by remember { mutableStateOf(false) }
    var showCredentialsDialog by remember { mutableStateOf(false) }
    var editingAgent by remember { mutableStateOf<AdminAgentDoc?>(null) }
    var pendingDeleteAgent by remember { mutableStateOf<AdminAgentDoc?>(null) }

    val activeCount = remember(uiState.agents) { uiState.agents.count { it.isActive } }
    val blockedCount = uiState.agents.size - activeCount

    Scaffold(
        containerColor = AdminBgDark,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AdminSurfaceDark),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.linearGradient(listOf(AdminEmerald, Color(0xFF059669)))
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AdminPanelSettings,
                                contentDescription = "Admin",
                                tint = Color(0xFF042F2E),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "RC Admin Panel",
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp
                            )
                            Text(
                                text = adminUsername.ifBlank { adminEmail }.ifBlank { "Admin" },
                                color = AdminTextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showCredentialsDialog = true },
                        modifier = Modifier.testTag("change_admin_creds_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Change Login Credentials",
                            tint = AdminCyan
                        )
                    }
                    IconButton(
                        onClick = onLockPanel,
                        modifier = Modifier.testTag("lock_admin_panel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockOpen,
                            contentDescription = "Lock Panel",
                            tint = AdminAmber
                        )
                    }
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("admin_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign Out",
                            tint = AdminTextMuted
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingAgent = null
                    showFormSheet = true
                },
                containerColor = AdminEmerald,
                contentColor = Color(0xFF042F2E),
                modifier = Modifier.testTag("add_ajent_fab"),
                icon = {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = "Add Ajent"
                    )
                },
                text = {
                    Text(
                        text = "Add Ajent",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatTile(
                            modifier = Modifier.weight(1f),
                            label = "মোট এজেন্ট",
                            value = uiState.agents.size.toString(),
                            accent = AdminCyan
                        )
                        StatTile(
                            modifier = Modifier.weight(1f),
                            label = "অ্যাক্টিভ",
                            value = activeCount.toString(),
                            accent = AdminEmerald
                        )
                        StatTile(
                            modifier = Modifier.weight(1f),
                            label = "ব্লকড",
                            value = blockedCount.toString(),
                            accent = AdminRed
                        )
                    }
                }

                if (!uiState.statusBanner.isNullOrBlank()) {
                    item {
                        val borderCol = if (uiState.isErrorBanner) AdminRed else AdminEmerald
                        val bgCol = borderCol.copy(alpha = 0.14f)
                        Surface(
                            color = bgCol,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, borderCol.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = uiState.statusBanner,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearBanner) {
                                    Text("OK", color = borderCol, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                if (uiState.isLoadingList) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AdminEmerald)
                        }
                    }
                } else if (uiState.agents.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, Color(0xFF1E293B)),
                            colors = CardDefaults.cardColors(containerColor = AdminSurfaceDark)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonAdd,
                                    contentDescription = null,
                                    tint = AdminEmerald,
                                    modifier = Modifier.size(44.dp)
                                )
                                Text(
                                    text = "এখনো কোনো Ajent তৈরি হয়নি",
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "নিচের Add Ajent বাটনে চাপ দিয়ে এজেন্টের নাম এবং প্যানেলের API দিন, তারপর সরাসরি লকড APK ডাউনলোড করুন।",
                                    color = AdminTextMuted,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                )
                                Button(
                                    onClick = {
                                        editingAgent = null
                                        showFormSheet = true
                                    },
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .height(48.dp)
                                        .testTag("empty_add_ajent_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PersonAdd,
                                        contentDescription = null,
                                        tint = Color(0xFF042F2E)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Add Ajent",
                                        color = Color(0xFF042F2E),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(uiState.agents, key = { it.id }) { agent ->
                        AgentCard(
                            agent = agent,
                            isDownloading = uiState.buildingAgentId == agent.id,
                            onDownloadApk = { onDownloadAgentApk(agent) },
                            onEdit = {
                                editingAgent = agent
                                showFormSheet = true
                            },
                            onToggleBlock = { onToggleBlock(agent) },
                            onRemove = { pendingDeleteAgent = agent }
                        )
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        AddOrEditAgentSheet(
            editingAgent = editingAgent,
            isWorking = uiState.isWorking,
            onDismiss = { showFormSheet = false },
            onSubmitAndDownload = { name, stex, mk, sl, arzen ->
                val currentEditing = editingAgent
                if (currentEditing == null) {
                    onCreateAgent(name, stex, mk, sl, arzen) { ok ->
                        if (ok) showFormSheet = false
                    }
                } else {
                    onUpdateAgent(currentEditing.id, name, stex, mk, sl, arzen) { ok ->
                        if (ok) showFormSheet = false
                    }
                }
            }
        )
    }

    uiState.lastBuiltApk?.let { built ->
        BuiltApkReadyDialog(
            builtApk = built,
            onDismiss = onDismissBuiltApk,
            onShare = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/vnd.android.package-archive"
                    putExtra(Intent.EXTRA_STREAM, built.shareUri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                try {
                    context.startActivity(Intent.createChooser(shareIntent, "Share Agent APK"))
                } catch (_: Exception) {
                }
            },
            onInstall = {
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(built.shareUri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                try {
                    context.startActivity(installIntent)
                } catch (_: Exception) {
                }
            }
        )
    }

    pendingDeleteAgent?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAgent = null },
            containerColor = AdminSurfaceDark,
            title = {
                Text(
                    text = "রিমুভ এজেন্ট?",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "\"${target.agentName}\" রিমুভ করলে এই এজেন্টের APK ও সব API সাথে সাথে পার্মানেন্ট ব্লক হয়ে যাবে।",
                    color = AdminTextMuted,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveAgent(target)
                        pendingDeleteAgent = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AdminRed)
                ) {
                    Text("রিমুভ ও ব্লক করুন", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAgent = null }) {
                    Text("বাতিল", color = AdminTextMuted)
                }
            }
        )
    }

    if (showCredentialsDialog) {
        ChangeCredentialsDialog(
            initialUsername = adminUsername,
            isWorking = uiState.isWorking,
            onDismiss = { showCredentialsDialog = false },
            onSave = { currentPassword, newUsername, newPassword, onError ->
                onChangeCredentials(currentPassword, newUsername, newPassword) { ok, errMsg ->
                    if (ok) {
                        showCredentialsDialog = false
                    } else {
                        onError(errMsg ?: "আপডেট ব্যর্থ হয়েছে।")
                    }
                }
            }
        )
    }
}

@Composable
private fun StatTile(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        modifier = modifier,
        color = AdminSurfaceDark,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                color = accent,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = label,
                color = AdminTextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AgentCard(
    agent: AdminAgentDoc,
    isDownloading: Boolean,
    onDownloadApk: () -> Unit,
    onEdit: () -> Unit,
    onToggleBlock: () -> Unit,
    onRemove: () -> Unit
) {
    val statusColor = if (agent.isActive) AdminEmerald else AdminRed
    val panels = remember(agent) { agent.activePanels() }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("agent_card_${agent.id}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
        colors = CardDefaults.cardColors(containerColor = AdminSurfaceDark)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(AdminAmber.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = AdminAmber,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Ajent: ${agent.agentName}",
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "ID: ${agent.id}",
                            color = AdminTextMuted,
                            fontSize = 11.sp
                        )
                    }
                }

                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = if (agent.isActive) "ACTIVE" else "BLOCKED",
                        color = statusColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (panels.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    panels.forEach { panelName ->
                        Surface(
                            color = AdminSurfaceElevated,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "🔒 $panelName",
                                color = Color(0xFFE2E8F0),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onDownloadApk,
                    enabled = !isDownloading,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp)
                        .testTag("download_apk_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = Color(0xFF042F2E),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download APK",
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "APK",
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                    }
                }

                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("edit_agent_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFF334155))
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit Agent",
                        tint = AdminCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }

                OutlinedButton(
                    onClick = onToggleBlock,
                    modifier = Modifier
                        .weight(1.1f)
                        .height(48.dp)
                        .testTag("toggle_block_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(
                        1.dp,
                        if (agent.isActive) AdminAmber.copy(alpha = 0.55f) else AdminEmerald.copy(alpha = 0.55f)
                    )
                ) {
                    Icon(
                        imageVector = if (agent.isActive) Icons.Filled.Block else Icons.Filled.LockOpen,
                        contentDescription = if (agent.isActive) "Block Agent" else "Unblock Agent",
                        tint = if (agent.isActive) AdminAmber else AdminEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (agent.isActive) "Block" else "Active",
                        color = if (agent.isActive) AdminAmber else AdminEmerald,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }

                OutlinedButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("remove_agent_${agent.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, AdminRed.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteForever,
                        contentDescription = "Remove Agent",
                        tint = AdminRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltApkReadyDialog(
    builtApk: BuiltAgentApk,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onInstall: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AdminSurfaceDark,
        icon = {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = AdminEmerald,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Agent APK প্রস্তুত!",
                color = Color.White,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ফাইল: ${builtApk.fileName}",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "সেভ লোকেশন: ${builtApk.downloadsDisplayPath}",
                    color = AdminEmerald,
                    fontSize = 12.sp
                )
                Text(
                    text = "এই APK-তে এজেন্টের নাম ও API কী পার্মানেন্ট লক করা হয়েছে। এখনই শেয়ার বা ইনস্টল করতে পারেন।",
                    color = AdminTextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onShare()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = null,
                    tint = Color(0xFF042F2E),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share APK", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onInstall) {
                    Icon(
                        imageVector = Icons.Filled.InstallMobile,
                        contentDescription = null,
                        tint = AdminCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Install", color = AdminCyan)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = AdminTextMuted)
                }
            }
        }
    )
}

@Composable
private fun ChangeCredentialsDialog(
    initialUsername: String,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSave: (currentPassword: String, newUsername: String, newPassword: String, onError: (String) -> Unit) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newUsername by remember(initialUsername) { mutableStateOf(initialUsername) }
    var newPassword by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminEmerald,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminEmerald,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminEmerald
    )

    AlertDialog(
        onDismissRequest = { if (!isWorking) onDismiss() },
        containerColor = AdminSurfaceDark,
        title = {
            Text(
                text = "Admin Login পরিবর্তন",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it; errorMsg = null },
                    label = { Text("বর্তমান Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = newUsername,
                    onValueChange = { newUsername = it; errorMsg = null },
                    label = { Text("নতুন Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it; errorMsg = null },
                    label = { Text("নতুন Password (6+ chars)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = fieldColors
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        color = Color(0xFFFCA5A5),
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val userTrim = newUsername.trim()
                    if (userTrim.length !in 2..40) {
                        errorMsg = "ইউজারনেম ২ থেকে ৪০ অক্ষরের হতে হবে।"
                        return@Button
                    }
                    if (newPassword.length < 6) {
                        errorMsg = "নতুন পাসওয়ার্ড কমপক্ষে ৬ অক্ষরের হতে হবে।"
                        return@Button
                    }
                    onSave(currentPassword, userTrim, newPassword) { msg ->
                        errorMsg = msg
                    }
                },
                enabled = !isWorking,
                colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
            ) {
                Text("Update", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isWorking) {
                Text("বাতিল", color = AdminTextMuted)
            }
        }
    )
}

