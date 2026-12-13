package com.rc.admin.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rc.admin.data.AdminAgentDoc
import com.rc.admin.ui.theme.AdminAmber
import com.rc.admin.ui.theme.AdminEmerald
import com.rc.admin.ui.theme.AdminSurfaceDark
import com.rc.admin.ui.theme.AdminSurfaceElevated
import com.rc.admin.ui.theme.AdminTextMuted

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditAgentSheet(
    editingAgent: AdminAgentDoc?,
    isWorking: Boolean,
    onDismiss: () -> Unit,
    onSubmitAndDownload: (
        agentName: String,
        stexKey: String,
        mkKey: String,
        slKey: String,
        arzenKey: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var agentName by remember(editingAgent) { mutableStateOf(editingAgent?.agentName ?: "") }
    var stexKey by remember(editingAgent) { mutableStateOf(editingAgent?.stexApiKey ?: "") }
    var mkKey by remember(editingAgent) { mutableStateOf(editingAgent?.mkApiKey ?: "") }
    var slKey by remember(editingAgent) { mutableStateOf(editingAgent?.slApiKey ?: "") }
    var arzenKey by remember(editingAgent) { mutableStateOf(editingAgent?.arzenApiKey ?: "") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = AdminEmerald,
        unfocusedBorderColor = Color(0xFF334155),
        focusedLabelColor = AdminEmerald,
        unfocusedLabelColor = AdminTextMuted,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        cursorColor = AdminEmerald,
        focusedContainerColor = AdminSurfaceElevated.copy(alpha = 0.6f),
        unfocusedContainerColor = AdminSurfaceElevated.copy(alpha = 0.35f)
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isWorking) onDismiss() },
        sheetState = sheetState,
        containerColor = AdminSurfaceDark,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AdminEmerald.copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        tint = AdminEmerald,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = if (editingAgent == null) "Add Ajent" else "Edit Ajent & Rebuild APK",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "নাম ও API কী পার্মানেন্ট লক হয়ে APK তৈরি হবে",
                        color = AdminTextMuted,
                        fontSize = 12.sp
                    )
                }
            }

            Surface(
                color = AdminAmber.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, AdminAmber.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = AdminAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "এজেন্ট অ্যাপের মেনু হেডারে \"Ajent: নাম\" থাকবে এবং ইউজার কোনো API পরিবর্তন করতে পারবে না।",
                        color = AdminAmber,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }

            OutlinedTextField(
                value = agentName,
                onValueChange = {
                    agentName = it
                    validationError = null
                },
                label = { Text("Ajent Name * (2-40 chars)") },
                placeholder = { Text("e.g. Rahim Vai") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("agent_name_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            Text(
                text = "Panel API Keys (যেই প্যানেলগুলো দিতে চান সেগুলো দিন)",
                color = AdminTextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = stexKey,
                onValueChange = {
                    stexKey = it
                    validationError = null
                },
                label = { Text("STEX API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stex_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = mkKey,
                onValueChange = {
                    mkKey = it
                    validationError = null
                },
                label = { Text("MK Network API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mk_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = slKey,
                onValueChange = {
                    slKey = it
                    validationError = null
                },
                label = { Text("SL Virtual API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sl_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            OutlinedTextField(
                value = arzenKey,
                onValueChange = {
                    arzenKey = it
                    validationError = null
                },
                label = { Text("ArzenSms API Key") },
                leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null, tint = AdminTextMuted) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("arzen_api_input"),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors
            )

            if (!validationError.isNullOrBlank()) {
                Text(
                    text = validationError!!,
                    color = Color(0xFFFCA5A5),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !isWorking,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("cancel_agent_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("বাতিল", color = AdminTextMuted)
                }

                Button(
                    onClick = {
                        val trimmedName = agentName.trim()
                        if (trimmedName.length !in 2..40) {
                            validationError = "এজেন্টের নাম কমপক্ষে ২ অক্ষর এবং সর্বোচ্চ ৪০ অক্ষরের হতে হবে।"
                            return@Button
                        }
                        if (stexKey.isBlank() && mkKey.isBlank() && slKey.isBlank() && arzenKey.isBlank()) {
                            validationError = "কমপক্ষে যেকোনো একটি প্যানেলের API Key প্রদান করুন।"
                            return@Button
                        }
                        onSubmitAndDownload(
                            trimmedName,
                            stexKey.trim(),
                            mkKey.trim(),
                            slKey.trim(),
                            arzenKey.trim()
                        )
                    },
                    enabled = !isWorking,
                    modifier = Modifier
                        .weight(1.6f)
                        .height(48.dp)
                        .testTag("download_agent_apk_button"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AdminEmerald)
                ) {
                    if (isWorking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF042F2E),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Download Locked APK",
                            tint = Color(0xFF042F2E),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Download APK",
                            color = Color(0xFF042F2E),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}
