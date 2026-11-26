package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.cloud.AuthManager
import com.example.localization.AppStrings
import com.example.model.SchoolConfig
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.PortalRoute
import com.example.viewmodel.SchoolViewModel
import com.google.firebase.auth.FirebaseUser

@Composable
fun WelcomePortalScreen(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    currentUser: FirebaseUser?,
    isOnline: Boolean,
    pendingCount: Int
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showAdminPassDialog by remember { mutableStateOf(false) }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(NavyDark, NavyPrimary, Color(0xFF172554))
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Bar: Online/Offline + Language Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OnlineStatusPill(
                    isOnline = isOnline,
                    pendingCount = pendingCount,
                    strings = strings,
                    darkMode = true,
                    onSyncClick = { viewModel.syncNow() }
                )
                LanguageTogglePill(
                    langCode = strings.langCode,
                    onToggle = { viewModel.toggleLanguage() },
                    darkMode = true
                )
            }

            Spacer(Modifier.height(20.dp))

            // Halo-Ringed School Logo
            Box(
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(2.dp, AmberWarning.copy(alpha = 0.65f), CircleShape)
                    .padding(7.dp),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.school_logo),
                    contentDescription = schoolConfig.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(2.dp, Color.White, CircleShape)
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = schoolConfig.name,
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = schoolConfig.motto,
                style = MaterialTheme.typography.bodyMedium,
                color = BlueSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            StatusBadge(
                text = "${strings.academicYear}: ${schoolConfig.academicYear}",
                textColor = AmberWarning,
                backgroundColor = Color.White.copy(alpha = 0.12f)
            )

            Spacer(Modifier.height(18.dp))

            // Cloud Google Sign-In / Offline-First Banner
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.1f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (currentUser != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = GreenLight,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = strings.signedInAs,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BlueSurface
                                    )
                                    Text(
                                        text = currentUser.email ?: currentUser.displayName ?: currentUser.uid.take(8),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    AuthManager.signOut(
                                        credentialManager = credentialManager,
                                        scope = scope,
                                        onBeforeAuthSignOut = { viewModel.prepareSignOut() }
                                    )
                                }
                            ) {
                                Text(strings.signOut, color = AmberWarning)
                            }
                        }
                    } else {
                        Button(
                            onClick = {
                                authError = null
                                authLoading = true
                                AuthManager.onGoogleSignInClicked(
                                    context = context,
                                    credentialManager = credentialManager,
                                    onAuthSuccess = {
                                        authLoading = false
                                    },
                                    onAuthError = { msg ->
                                        authLoading = false
                                        authError = msg
                                    },
                                    scope = scope,
                                    onAuthCancelled = {
                                        authLoading = false
                                    }
                                )
                            },
                            enabled = !authLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = NavyDark
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("google_signin_button")
                        ) {
                            if (authLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = NavyPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AccountCircle,
                                    contentDescription = null,
                                    tint = NavyPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = strings.signInGoogle,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                viewModel.showMessage(strings.offlineNotice)
                            },
                            border = BorderStroke(1.dp, BlueLight.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BlueSurface),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("continue_offline_button")
                        ) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.continueOffline, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    if (!authError.isNullOrBlank()) {
                        Text(
                            text = authError!!,
                            color = Color(0xFFFCA5A5),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = strings.choosePortal,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            )
            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                RolePortalCard(
                    title = strings.adminRoleTitle,
                    subtitle = strings.adminRoleSubtitle,
                    icon = Icons.Default.AdminPanelSettings,
                    accentColor = NavyLight,
                    onClick = {
                        if (viewModel.isAdminUnlocked.value) {
                            viewModel.navigateTo(PortalRoute.ADMIN)
                        } else {
                            showAdminPassDialog = true
                        }
                    },
                    testTag = "role_card_admin"
                )

                RolePortalCard(
                    title = strings.teacherRoleTitle,
                    subtitle = strings.teacherRoleSubtitle,
                    icon = Icons.Default.School,
                    accentColor = GreenAccent,
                    onClick = { viewModel.navigateTo(PortalRoute.TEACHER) },
                    testTag = "role_card_teacher"
                )

                RolePortalCard(
                    title = strings.parentRoleTitle,
                    subtitle = strings.parentRoleSubtitle,
                    icon = Icons.Default.FamilyRestroom,
                    accentColor = BlueSecondary,
                    onClick = { viewModel.navigateTo(PortalRoute.PARENT) },
                    testTag = "role_card_parent"
                )

                RolePortalCard(
                    title = strings.studentRoleTitle,
                    subtitle = strings.studentRoleSubtitle,
                    icon = Icons.Default.Badge,
                    accentColor = AmberWarning,
                    onClick = { viewModel.navigateTo(PortalRoute.STUDENT) },
                    testTag = "role_card_student"
                )
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAdminPassDialog) {
        var passcodeInput by remember { mutableStateOf("") }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAdminPassDialog = false },
            title = { Text(strings.enterAdminPasscode) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = passcodeInput,
                        onValueChange = {
                            passcodeInput = it
                            errorMsg = null
                        },
                        label = { Text(strings.passcodeLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_passcode_input")
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg!!, color = RedDanger, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.verifyAdminPasscode(passcodeInput) { ok ->
                            if (ok) {
                                showAdminPassDialog = false
                            } else {
                                errorMsg = strings.incorrectPasscode
                            }
                        }
                    },
                    modifier = Modifier.testTag("admin_unlock_button")
                ) {
                    Text(strings.unlock)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAdminPassDialog = false }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun RolePortalCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = SurfaceWhite,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(28.dp)
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = accentColor
            )
        }
    }
}
