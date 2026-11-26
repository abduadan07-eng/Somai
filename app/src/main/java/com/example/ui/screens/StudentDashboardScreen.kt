package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.localization.AppStrings
import com.example.model.*
import com.example.pdf.ReportCardPdfGenerator
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.PortalRoute
import com.example.viewmodel.SchoolViewModel

@Composable
fun StudentDashboardScreen(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    students: List<Student>,
    examFolders: List<ExamFolder>,
    examResults: List<ExamResult>,
    isOnline: Boolean,
    pendingCount: Int
) {
    BackHandler {
        viewModel.navigateTo(PortalRoute.WELCOME)
    }

    val context = LocalContext.current
    var codeInput by remember { mutableStateOf("") }
    var selectedFolderId by remember { mutableStateOf<String?>(null) }
    var searchedStudent by remember { mutableStateOf<Student?>(null) }
    var searchAttempted by remember { mutableStateOf(false) }
    var previewResult by remember { mutableStateOf<ExamResult?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .systemBarsPadding()
    ) {
        SubScreenBackBar(
            title = strings.studentPortalTitle,
            subtitle = schoolConfig.name,
            onBack = { viewModel.navigateTo(PortalRoute.WELCOME) },
            trailingContent = {
                OnlineStatusPill(isOnline = isOnline, pendingCount = pendingCount, strings = strings)
                Spacer(Modifier.width(6.dp))
                LanguageTogglePill(langCode = strings.langCode, onToggle = { viewModel.toggleLanguage() })
            }
        )

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderSoft),
                    shadowElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.studentPortalSubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it },
                            label = { Text(strings.enterStudentCodeOrId) },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("student_code_input")
                        )

                        Text(strings.selectExamSeason, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedFolderId == null,
                                onClick = { selectedFolderId = null },
                                label = { Text(strings.allSeasons) }
                            )
                            examFolders.forEach { folder ->
                                FilterChip(
                                    selected = selectedFolderId == folder.id,
                                    onClick = { selectedFolderId = folder.id },
                                    label = { Text(folder.name) }
                                )
                            }
                        }

                        VibrantGradientButton(
                            text = strings.search,
                            icon = Icons.Default.Search,
                            enabled = codeInput.isNotBlank(),
                            onClick = {
                                val clean = codeInput.trim()
                                searchedStudent = students.firstOrNull { st ->
                                    st.linkingCode == clean || st.id.equals(clean, ignoreCase = true)
                                }
                                searchAttempted = true
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "student_search_button"
                        )
                    }
                }
            }

            if (searchAttempted && searchedStudent == null) {
                item {
                    EmptyStateCard(icon = Icons.Default.SearchOff, message = strings.noMatchingStudent)
                }
            }

            searchedStudent?.let { st ->
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = GreenBackground,
                        border = BorderStroke(1.dp, GreenAccent.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarImage(photoBase64 = st.photoUrl, fallbackName = st.fullName, size = 52.dp, accentColor = GreenAccent)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${st.id} • ${st.className}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            StatusBadge(text = strings.verifiedStudent, textColor = GreenAccent, backgroundColor = SurfaceWhite)
                        }
                    }
                }

                val matchedResults = examResults.filter { res ->
                    res.studentId == st.id &&
                        res.isPublished &&
                        (selectedFolderId == null || res.folderId == selectedFolderId)
                }

                if (matchedResults.isEmpty()) {
                    item { EmptyStateCard(icon = Icons.Default.Assessment, message = strings.noResultsYet) }
                } else {
                    items(matchedResults, key = { it.id }) { res ->
                        StudentResultSummaryCard(
                            result = res,
                            strings = strings,
                            onPreview = { previewResult = res },
                            onDownloadPdf = {
                                ReportCardPdfGenerator.savePdfToDownloads(context, schoolConfig, st, res, strings)
                            },
                            onPrint = {
                                ReportCardPdfGenerator.printReportCard(context, schoolConfig, st, res, strings)
                            }
                        )
                    }
                }
            }
        }
    }

    val activeStudent = searchedStudent
    val activeResult = previewResult
    if (activeStudent != null && activeResult != null) {
        StudentReportPreviewDialog(
            school = schoolConfig,
            student = activeStudent,
            result = activeResult,
            strings = strings,
            onDismiss = { previewResult = null }
        )
    }
}
