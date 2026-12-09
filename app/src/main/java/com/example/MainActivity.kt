package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.ForceChangePasswordScreen
import com.example.auth.PortalAuthScreen
import com.example.data.model.PortalRole
import com.example.data.pocketbase.PocketBaseClient
import com.example.data.repository.PortalRepository
import com.example.ui.TeacherPortalApp
import com.example.ui.screens.ParentScreen
import com.example.ui.screens.SchoolAdminScreen
import com.example.ui.screens.SuperadminScreen
import com.example.ui.theme.PortalSekolahTheme
import com.example.ui.viewmodel.TeacherPortalViewModel
import com.example.update.AppUpdateHost

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PortalSekolahTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val pbClient = remember(context) { PocketBaseClient(context) }

    LaunchedEffect(pbClient) {
        pbClient.refreshSessionIfPresent()
    }

    AppUpdateHost(pbClient = pbClient) {
        AppSessionRouter(pbClient = pbClient)
    }
}

@Composable
private fun AppSessionRouter(pbClient: PocketBaseClient) {
    val session by pbClient.session.collectAsStateWithLifecycle()
    var useLocalTeacherPreview by rememberSaveable { mutableStateOf(false) }

    val activeSession = session
    if (activeSession == null && !useLocalTeacherPreview) {
        PortalAuthScreen(
            pbClient = pbClient,
            onLoginSuccess = { useLocalTeacherPreview = false },
            onEnterLocalPreview = { useLocalTeacherPreview = true }
        )
        return
    }

    val role = if (activeSession != null) {
        PortalRole.fromRawOrNull(activeSession.role)
    } else {
        PortalRole.TEACHER
    }

    val isSuperadminAlias = activeSession?.email
        ?.equals(PocketBaseClient.SUPERADMIN_EMAIL_ALIAS, ignoreCase = true) == true
    if (activeSession != null && (role == null || (isSuperadminAlias && role != PortalRole.SUPERADMIN))) {
        LaunchedEffect(activeSession.userId, activeSession.role) {
            pbClient.refreshSessionIfPresent()
            val refreshed = pbClient.session.value
            val refreshedRole = refreshed?.role?.let { PortalRole.fromRawOrNull(it) }
            val stillInvalid = refreshed == null ||
                refreshedRole == null ||
                (isSuperadminAlias && refreshedRole != PortalRole.SUPERADMIN)
            if (stillInvalid) {
                pbClient.signOut()
                useLocalTeacherPreview = false
            }
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val resolvedRole = role ?: return

    if (activeSession != null && activeSession.mustChangePassword && resolvedRole != PortalRole.SUPERADMIN) {
        ForceChangePasswordScreen(
            pbClient = pbClient,
            session = activeSession,
            onPasswordChanged = { useLocalTeacherPreview = false },
            onSignedOut = {
                pbClient.signOut()
                useLocalTeacherPreview = false
            }
        )
        return
    }

    val sessionKey = "${activeSession?.userId ?: "local_preview"}_${resolvedRole.raw}"

    when (resolvedRole) {
        PortalRole.SUPERADMIN -> {
            val currentSession = activeSession ?: return
            key(sessionKey) {
                SuperadminScreen(
                    pbClient = pbClient,
                    session = currentSession,
                    onSignedOut = {
                        pbClient.signOut()
                        useLocalTeacherPreview = false
                    }
                )
            }
        }

        PortalRole.SCHOOL_ADMIN -> {
            val currentSession = activeSession ?: return
            key(sessionKey) {
                SchoolAdminScreen(
                    pbClient = pbClient,
                    session = currentSession,
                    onSignedOut = {
                        pbClient.signOut()
                        useLocalTeacherPreview = false
                    }
                )
            }
        }

        PortalRole.PARENT -> {
            val currentSession = activeSession ?: return
            key(sessionKey) {
                ParentScreen(
                    pbClient = pbClient,
                    session = currentSession,
                    onSignedOut = {
                        pbClient.signOut()
                        useLocalTeacherPreview = false
                    }
                )
            }
        }

        PortalRole.TEACHER -> {
            key(sessionKey) {
                val repository = remember(pbClient, sessionKey) { PortalRepository(pbClient) }
                val viewModel: TeacherPortalViewModel = viewModel(
                    key = sessionKey,
                    factory = viewModelFactory {
                        initializer {
                            TeacherPortalViewModel(
                                repository = repository,
                                currentUserId = activeSession?.userId,
                                initialDisplayName = activeSession?.displayName?.ifBlank { null } ?: "Ibu Ratna Wijaya, S.Pd.",
                                initialEmail = activeSession?.email
                            )
                        }
                    }
                )
                TeacherPortalApp(
                    viewModel = viewModel,
                    pbClient = pbClient,
                    isAuthenticated = activeSession != null,
                    userEmail = activeSession?.email,
                    onSignedOut = {
                        pbClient.signOut()
                        useLocalTeacherPreview = false
                    }
                )
            }
        }
    }
}
