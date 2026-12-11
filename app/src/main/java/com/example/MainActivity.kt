package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOut
import com.example.data.DrawingRepository
import com.example.data.UiState
import com.example.ui.AppRoute
import com.example.ui.DrawingViewModel
import com.example.ui.HomeScreen
import com.example.ui.StudentLoginScreen
import com.example.ui.StudentRegisterScreen
import com.example.ui.StudentWorkspaceScreen
import com.example.ui.TeacherDashboardScreen
import com.example.ui.TeacherGateScreen
import com.example.ui.theme.EduDrawingTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                EduDrawingTheme {
                    AppContent()
                }
            }
        }
    }
}

@Composable
fun AppContent() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: DrawingViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        DrawingViewModel(
                            repository = DrawingRepository(db),
                            currentUserId = uid,
                            userEmail = user.email,
                            userDisplayName = user.displayName
                        )
                    }
                }
            )

            AuthenticatedApp(
                viewModel = viewModel,
                onSignOut = {
                    signOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = { currentUser = null }
                    )
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedApp(
    viewModel: DrawingViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val currentRoute by viewModel.currentRoute.collectAsStateWithLifecycle()
    val studentProfileState by viewModel.studentProfileState.collectAsStateWithLifecycle()
    val studentDrawingsState by viewModel.studentDrawingsState.collectAsStateWithLifecycle()
    val teacherStudentsState by viewModel.teacherStudentsState.collectAsStateWithLifecycle()
    val teacherDrawingsState by viewModel.teacherDrawingsState.collectAsStateWithLifecycle()
    val teacherFilter by viewModel.teacherFilter.collectAsStateWithLifecycle()
    val isTeacherChecking by viewModel.isTeacherChecking.collectAsStateWithLifecycle()
    val previewImageBase64 by viewModel.previewImageBase64.collectAsStateWithLifecycle()
    val isProcessingImage by viewModel.isProcessingImage.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val feedbackBanner by viewModel.feedbackBanner.collectAsStateWithLifecycle()

    val currentStudent = (studentProfileState as? UiState.Success)?.data

    Crossfade(targetState = currentRoute, label = "route_transition") { route ->
        when (route) {
            AppRoute.Home -> HomeScreen(
                userEmail = viewModel.userEmail,
                userDisplayName = viewModel.userDisplayName,
                studentState = studentProfileState,
                onNavigate = { viewModel.navigateTo(it) },
                onSignOut = onSignOut
            )

            AppRoute.StudentRegister -> StudentRegisterScreen(
                existingStudent = currentStudent,
                isSubmitting = isSubmitting,
                feedbackBanner = feedbackBanner,
                onClearFeedback = { viewModel.clearFeedback() },
                onRegister = { first, last, cls ->
                    viewModel.registerOrUpdateStudent(first, last, cls)
                },
                onOpenWorkspace = { viewModel.navigateTo(AppRoute.StudentWorkspace) },
                onBack = { viewModel.navigateTo(AppRoute.Home) }
            )

            AppRoute.StudentLogin -> StudentLoginScreen(
                existingStudent = currentStudent,
                feedbackBanner = feedbackBanner,
                onClearFeedback = { viewModel.clearFeedback() },
                onVerifyLogin = { first, code ->
                    viewModel.verifyStudentLogin(first, code, currentStudent)
                },
                onGoToRegister = { viewModel.navigateTo(AppRoute.StudentRegister) },
                onQuickEnter = { viewModel.navigateTo(AppRoute.StudentWorkspace) },
                onBack = { viewModel.navigateTo(AppRoute.Home) }
            )

            AppRoute.StudentWorkspace -> StudentWorkspaceScreen(
                student = currentStudent,
                drawingsState = studentDrawingsState,
                previewImageBase64 = previewImageBase64,
                isProcessingImage = isProcessingImage,
                isSubmitting = isSubmitting,
                feedbackBanner = feedbackBanner,
                onClearFeedback = { viewModel.clearFeedback() },
                onImageUriPicked = { uri -> viewModel.processSelectedImage(context, uri) },
                onClearPreview = { viewModel.clearPreviewImage() },
                onUploadDrawing = { title -> viewModel.uploadDrawing(currentStudent, title) },
                onDeletePendingDrawing = { drawing -> viewModel.deletePendingDrawing(drawing) },
                onBack = { viewModel.navigateTo(AppRoute.Home) }
            )

            AppRoute.TeacherGate -> TeacherGateScreen(
                isChecking = isTeacherChecking,
                feedbackBanner = feedbackBanner,
                onClearFeedback = { viewModel.clearFeedback() },
                onUnlockTeacher = { password -> viewModel.enterTeacherDashboard(password) },
                onBack = { viewModel.navigateTo(AppRoute.Home) }
            )

            AppRoute.TeacherDashboard -> TeacherDashboardScreen(
                studentsState = teacherStudentsState,
                drawingsState = teacherDrawingsState,
                selectedFilter = teacherFilter,
                isSubmitting = isSubmitting,
                feedbackBanner = feedbackBanner,
                onClearFeedback = { viewModel.clearFeedback() },
                onSelectFilter = { viewModel.setTeacherFilter(it) },
                onGradeDrawing = { drawingId, grade, comment ->
                    viewModel.gradeDrawing(drawingId, grade, comment)
                },
                onLockTeacher = { viewModel.lockTeacherSession() }
            )
        }
    }
}
