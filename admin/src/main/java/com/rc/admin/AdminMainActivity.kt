package com.rc.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.rc.admin.data.AdminAuthGateScreen
import com.rc.admin.data.authStateFlow
import com.rc.admin.data.signOutAdmin
import com.rc.admin.ui.AdminCredentialsScreen
import com.rc.admin.ui.AdminDashboardScreen
import com.rc.admin.ui.theme.AdminTheme
import com.rc.admin.viewmodel.AdminLockStage
import com.rc.admin.viewmodel.AdminViewModel

class AdminMainActivity : ComponentActivity() {

    private val viewModel: AdminViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            AdminTheme {
                val context = LocalContext.current
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }
                val authUser by remember { Firebase.auth.authStateFlow() }
                    .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
                var directAuthUser by remember { mutableStateOf(Firebase.auth.currentUser) }
                LaunchedEffect(authUser) {
                    directAuthUser = authUser
                }

                val activeUser = authUser ?: directAuthUser
                if (activeUser == null) {
                    DisposableEffect(Unit) {
                        viewModel.stopObserving()
                        onDispose {}
                    }
                    AdminAuthGateScreen(onAuthSuccess = {
                        directAuthUser = Firebase.auth.currentUser
                    })
                } else {
                    key(activeUser.uid) {
                        val uiState by viewModel.uiState.collectAsStateWithLifecycle()

                        LaunchedEffect(activeUser.uid) {
                            viewModel.startObservingAgents(activeUser.uid)
                        }

                        when (uiState.lockStage) {
                            AdminLockStage.LOADING,
                            AdminLockStage.SETUP_REQUIRED,
                            AdminLockStage.LOCKED -> {
                                val isSetup = uiState.lockStage == AdminLockStage.SETUP_REQUIRED
                                AdminCredentialsScreen(
                                    isSetupMode = isSetup,
                                    isLoadingStage = uiState.lockStage == AdminLockStage.LOADING,
                                    adminEmail = activeUser.email ?: activeUser.displayName ?: activeUser.uid,
                                    isWorking = uiState.authActionWorking,
                                    errorMessage = uiState.authError,
                                    onClearError = { viewModel.clearAuthError() },
                                    onSubmitCredentials = { username, password ->
                                        if (isSetup) {
                                            viewModel.claimAdminCredentials(activeUser.uid, username, password)
                                        } else {
                                            viewModel.verifyAdminLogin(username, password)
                                        }
                                    },
                                    onSignOutGoogle = {
                                        viewModel.stopObserving()
                                        signOutAdmin(credentialManager, scope) {
                                            directAuthUser = null
                                        }
                                    }
                                )
                            }

                            AdminLockStage.UNLOCKED -> {
                                AdminDashboardScreen(
                                    adminEmail = activeUser.email ?: activeUser.displayName ?: activeUser.uid,
                                    adminUsername = uiState.storedCredentials?.username ?: "",
                                    uiState = uiState,
                                    onLockPanel = { viewModel.lockPanel() },
                                    onChangeCredentials = { curPwd, newUser, newPwd, done ->
                                        viewModel.changeAdminCredentials(
                                            adminUid = activeUser.uid,
                                            currentPassword = curPwd,
                                            newUsername = newUser,
                                            newPassword = newPwd,
                                            onComplete = done
                                        )
                                    },
                                    onSignOut = {
                                        viewModel.stopObserving()
                                        signOutAdmin(credentialManager, scope) {
                                            directAuthUser = null
                                        }
                                    },
                                    onCreateAgent = { name, stex, mk, sl, arzen, done ->
                                        viewModel.createAndDownloadAgentApk(
                                            adminUid = activeUser.uid,
                                            agentName = name,
                                            stexApiKey = stex,
                                            mkApiKey = mk,
                                            slApiKey = sl,
                                            arzenApiKey = arzen,
                                            onComplete = done
                                        )
                                    },
                                    onUpdateAgent = { agentId, name, stex, mk, sl, arzen, done ->
                                        viewModel.updateAgentAndDownload(
                                            adminUid = activeUser.uid,
                                            agentId = agentId,
                                            agentName = name,
                                            stexApiKey = stex,
                                            mkApiKey = mk,
                                            slApiKey = sl,
                                            arzenApiKey = arzen,
                                            onComplete = done
                                        )
                                    },
                                    onDownloadAgentApk = { agent ->
                                        viewModel.downloadApkForAgent(agent)
                                    },
                                    onToggleBlock = { agent ->
                                        viewModel.toggleBlockAgent(activeUser.uid, agent)
                                    },
                                    onRemoveAgent = { agent ->
                                        viewModel.removeAgent(activeUser.uid, agent)
                                    },
                                    onClearBanner = { viewModel.clearBanner() },
                                    onDismissBuiltApk = { viewModel.dismissBuiltApkSheet() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
