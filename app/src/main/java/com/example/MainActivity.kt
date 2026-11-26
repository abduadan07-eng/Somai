package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cloud.AuthManager
import com.example.data.SchoolRepository
import com.example.ui.components.TenantSuspendedScreen
import com.example.ui.screens.*
import com.example.ui.theme.IftinSchoolTheme
import com.example.viewmodel.PortalRoute
import com.example.viewmodel.SchoolViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IftinSchoolApp()
        }
    }
}

@Composable
fun IftinSchoolApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: SchoolViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val repository = SchoolRepository(app)
                SchoolViewModel(repository)
            }
        }
    )

    // Silent Google auto-sign-in attempt on startup without blocking offline usage
    LaunchedEffect(Unit) {
        AuthManager.attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    val strings by viewModel.strings.collectAsStateWithLifecycle()
    val currentPortal by viewModel.currentPortal.collectAsStateWithLifecycle()
    val schoolConfig by viewModel.schoolConfig.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val tenantStatus by viewModel.tenantStatus.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val teachers by viewModel.teachers.collectAsStateWithLifecycle()
    val classes by viewModel.classes.collectAsStateWithLifecycle()
    val students by viewModel.students.collectAsStateWithLifecycle()
    val parents by viewModel.parents.collectAsStateWithLifecycle()
    val activeParentId by viewModel.activeParentId.collectAsStateWithLifecycle()
    val attendanceRecords by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val examFolders by viewModel.examFolders.collectAsStateWithLifecycle()
    val examinations by viewModel.examinations.collectAsStateWithLifecycle()
    val examResults by viewModel.examResults.collectAsStateWithLifecycle()
    val fees by viewModel.fees.collectAsStateWithLifecycle()
    val feePayments by viewModel.feePayments.collectAsStateWithLifecycle()
    val remarks by viewModel.remarks.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()

    val isTeacherPortalUnlocked by viewModel.isTeacherPortalUnlocked.collectAsStateWithLifecycle()
    val unlockedClassIds by viewModel.unlockedClassIds.collectAsStateWithLifecycle()
    val selectedTeacherClassId by viewModel.selectedTeacherClassId.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    IftinSchoolTheme(darkStatusBarIcons = currentPortal != PortalRoute.WELCOME) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                if (tenantStatus.isBlocked) {
                    TenantSuspendedScreen(
                        status = tenantStatus,
                        strings = strings,
                        onRetry = { viewModel.refreshTenantStatus() }
                    )
                } else {
                    when (currentPortal) {
                        PortalRoute.WELCOME -> WelcomePortalScreen(
                            viewModel = viewModel,
                            strings = strings,
                            schoolConfig = schoolConfig,
                            currentUser = currentUser,
                            isOnline = isOnline,
                            pendingCount = pendingCount
                        )
                        PortalRoute.ADMIN -> AdminDashboardScreen(
                            viewModel = viewModel,
                            strings = strings,
                            schoolConfig = schoolConfig,
                            teachers = teachers,
                            classes = classes,
                            students = students,
                            attendanceRecords = attendanceRecords,
                            examFolders = examFolders,
                            examinations = examinations,
                            examResults = examResults,
                            fees = fees,
                            feePayments = feePayments,
                            isOnline = isOnline,
                            pendingCount = pendingCount
                        )
                        PortalRoute.TEACHER -> TeacherDashboardScreen(
                            viewModel = viewModel,
                            strings = strings,
                            schoolConfig = schoolConfig,
                            classes = classes,
                            students = students,
                            attendanceRecords = attendanceRecords,
                            examFolders = examFolders,
                            examinations = examinations,
                            examResults = examResults,
                            fees = fees,
                            feePayments = feePayments,
                            isPortalUnlocked = isTeacherPortalUnlocked,
                            unlockedClassIds = unlockedClassIds,
                            selectedClassId = selectedTeacherClassId,
                            isOnline = isOnline,
                            pendingCount = pendingCount
                        )
                        PortalRoute.PARENT -> ParentDashboardScreen(
                            viewModel = viewModel,
                            strings = strings,
                            schoolConfig = schoolConfig,
                            parents = parents,
                            activeParentId = activeParentId,
                            students = students,
                            attendanceRecords = attendanceRecords,
                            examResults = examResults,
                            feePayments = feePayments,
                            remarks = remarks,
                            notifications = notifications,
                            isOnline = isOnline,
                            pendingCount = pendingCount
                        )
                        PortalRoute.STUDENT -> StudentDashboardScreen(
                            viewModel = viewModel,
                            strings = strings,
                            schoolConfig = schoolConfig,
                            students = students,
                            examFolders = examFolders,
                            examResults = examResults,
                            isOnline = isOnline,
                            pendingCount = pendingCount
                        )
                    }
                }
            }
        }
    }
}
