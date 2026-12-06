package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.data.repository.PortalRepository
import com.example.ui.TeacherPortalApp
import com.example.ui.theme.PortalSekolahTheme
import com.example.ui.viewmodel.TeacherPortalViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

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
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser
    val sessionKey = user?.uid ?: "local_preview"

    key(sessionKey) {
        val viewModel: TeacherPortalViewModel = viewModel(
            key = sessionKey,
            factory = viewModelFactory {
                initializer {
                    val app = checkNotNull(this[APPLICATION_KEY]) {
                        "APPLICATION_KEY missing from CreationExtras"
                    }
                    if (user != null) {
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        TeacherPortalViewModel(
                            repository = PortalRepository(db, auth),
                            currentUserId = user.uid,
                            initialDisplayName = user.displayName ?: "Ibu Ratna Wijaya, S.Pd.",
                            initialEmail = user.email
                        )
                    } else {
                        TeacherPortalViewModel(
                            repository = null,
                            currentUserId = null,
                            initialDisplayName = "Ibu Ratna Wijaya, S.Pd.",
                            initialEmail = null
                        )
                    }
                }
            }
        )
        TeacherPortalApp(
            viewModel = viewModel,
            isAuthenticated = user != null,
            onSignedOut = {}
        )
    }
}
