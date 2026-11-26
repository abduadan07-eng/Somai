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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppStrings
import com.example.model.*
import com.example.pdf.ReportCardPdfGenerator
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.PortalRoute
import com.example.viewmodel.SchoolViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ParentTab {
    RESULTS, ATTENDANCE, FEES, REMARKS
}

@Composable
fun ParentDashboardScreen(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    parents: List<ParentProfile>,
    activeParentId: String?,
    students: List<Student>,
    attendanceRecords: List<DailyAttendance>,
    examResults: List<ExamResult>,
    feePayments: List<FeePayment>,
    remarks: List<StudentRemark>,
    notifications: List<SchoolNotification>,
    isOnline: Boolean,
    pendingCount: Int
) {
    BackHandler {
        viewModel.navigateTo(PortalRoute.WELCOME)
    }

    val activeParent = remember(parents, activeParentId) {
        parents.firstOrNull { it.id == activeParentId } ?: parents.firstOrNull()
    }

    if (activeParent == null) {
        CreateParentRoomScreen(
            strings = strings,
            onBack = { viewModel.navigateTo(PortalRoute.WELCOME) },
            onToggleLanguage = { viewModel.toggleLanguage() },
            onCreate = { name, phone ->
                viewModel.createOrSelectParentProfile(name, phone)
            }
        )
        return
    }

    val linkedChildren = remember(students, activeParent.linkedStudentIds) {
        students.filter { it.id in activeParent.linkedStudentIds }.sortedBy { it.id }
    }
    var selectedChildId by remember(linkedChildren) { mutableStateOf(linkedChildren.firstOrNull()?.id) }
    val selectedChild = remember(linkedChildren, selectedChildId) {
        linkedChildren.firstOrNull { it.id == selectedChildId } ?: linkedChildren.firstOrNull()
    }

    var currentTab by remember { mutableStateOf(ParentTab.RESULTS) }
    var showAddChildDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BackgroundLight,
        topBar = {
            Column(modifier = Modifier.background(SurfaceWhite)) {
                SubScreenBackBar(
                    title = activeParent.fullName,
                    subtitle = strings.parentRoleTitle,
                    onBack = { viewModel.navigateTo(PortalRoute.WELCOME) },
                    trailingContent = {
                        OnlineStatusPill(
                            isOnline = isOnline,
                            pendingCount = pendingCount,
                            strings = strings,
                            onSyncClick = { viewModel.syncNow() }
                        )
                        Spacer(Modifier.width(6.dp))
                        LanguageTogglePill(langCode = strings.langCode, onToggle = { viewModel.toggleLanguage() })
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    linkedChildren.forEach { child ->
                        FilterChip(
                            selected = child.id == selectedChild?.id,
                            onClick = { selectedChildId = child.id },
                            leadingIcon = { AvatarImage(photoBase64 = child.photoUrl, fallbackName = child.fullName, size = 22.dp) },
                            label = { Text("${child.fullName} (${child.id})") }
                        )
                    }
                    VibrantTintedButton(
                        text = strings.addChildButton,
                        icon = Icons.Default.PersonAdd,
                        tintColor = BlueSecondary,
                        containerColor = BlueSurface,
                        onClick = { showAddChildDialog = true },
                        testTag = "parent_add_child_button"
                    )
                }
                HorizontalDivider(color = BorderSoft)
            }
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceWhite, tonalElevation = 4.dp) {
                val tabs = listOf(
                    Triple(ParentTab.RESULTS, strings.resultsTab, Icons.Default.Assessment),
                    Triple(ParentTab.ATTENDANCE, strings.attendanceTab, Icons.Default.FactCheck),
                    Triple(ParentTab.FEES, strings.feesTab, Icons.Default.Payments),
                    Triple(ParentTab.REMARKS, strings.remarksTab, Icons.Default.RateReview)
                )
                tabs.forEach { (tab, label, icon) ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BlueSecondary,
                            selectedTextColor = BlueSecondary,
                            indicatorColor = BlueSurface
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (selectedChild == null) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        EmptyStateCard(icon = Icons.Default.FamilyRestroom, message = strings.noLinkedChildren)
                        VibrantGradientButton(
                            text = strings.addChildButton,
                            icon = Icons.Default.PersonAdd,
                            onClick = { showAddChildDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else {
                when (currentTab) {
                    ParentTab.RESULTS -> ParentResultsTab(
                        strings = strings,
                        schoolConfig = schoolConfig,
                        child = selectedChild,
                        examResults = examResults
                    )
                    ParentTab.ATTENDANCE -> ParentAttendanceTab(
                        strings = strings,
                        child = selectedChild,
                        attendanceRecords = attendanceRecords
                    )
                    ParentTab.FEES -> ParentFeesTab(
                        strings = strings,
                        schoolConfig = schoolConfig,
                        child = selectedChild,
                        feePayments = feePayments,
                        notifications = notifications
                    )
                    ParentTab.REMARKS -> ParentRemarksTab(
                        strings = strings,
                        child = selectedChild,
                        remarks = remarks
                    )
                }
            }
        }
    }

    if (showAddChildDialog) {
        var studentIdInput by remember { mutableStateOf("") }
        var linkingCodeInput by remember { mutableStateOf("") }
        var feedback by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddChildDialog = false },
            title = { Text(strings.linkChildTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.enterLinkingCodeHint, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    OutlinedTextField(
                        value = studentIdInput,
                        onValueChange = { studentIdInput = it; feedback = null },
                        label = { Text(strings.studentIdLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = linkingCodeInput,
                        onValueChange = { linkingCodeInput = it; feedback = null },
                        label = { Text(strings.linkingCode) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (feedback != null) {
                        Text(feedback!!, color = RedDanger, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = linkingCodeInput.isNotBlank(),
                    onClick = {
                        viewModel.linkStudentToParent(activeParent, studentIdInput, linkingCodeInput) { ok, msg ->
                            if (ok) {
                                viewModel.showMessage(msg)
                                showAddChildDialog = false
                            } else {
                                feedback = msg
                            }
                        }
                    }
                ) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { showAddChildDialog = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun CreateParentRoomScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onCreate: (String, String) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().background(BackgroundLight).systemBarsPadding()) {
        SubScreenBackBar(
            title = strings.parentRoleTitle,
            onBack = onBack,
            trailingContent = {
                LanguageTogglePill(langCode = strings.langCode, onToggle = onToggleLanguage)
            }
        )
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, BorderSoft),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(strings.createParentRoom, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(strings.parentRoomSubtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(strings.parentName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text(strings.phone) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    VibrantGradientButton(
                        text = strings.confirm,
                        icon = Icons.Default.Check,
                        enabled = fullName.isNotBlank(),
                        onClick = { onCreate(fullName, phone) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun ParentResultsTab(
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    child: Student,
    examResults: List<ExamResult>
) {
    val context = LocalContext.current
    val childResults = remember(examResults, child.id) {
        examResults.filter { it.studentId == child.id && it.isPublished }
    }
    var previewResult by remember { mutableStateOf<ExamResult?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (childResults.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.Assessment, message = strings.noResultsYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(childResults, key = { it.id }) { res ->
                    StudentResultSummaryCard(
                        result = res,
                        strings = strings,
                        onPreview = { previewResult = res },
                        onDownloadPdf = { ReportCardPdfGenerator.savePdfToDownloads(context, schoolConfig, child, res, strings) },
                        onPrint = { ReportCardPdfGenerator.printReportCard(context, schoolConfig, child, res, strings) }
                    )
                }
            }
        }
    }

    previewResult?.let { res ->
        StudentReportPreviewDialog(
            school = schoolConfig,
            student = child,
            result = res,
            strings = strings,
            onDismiss = { previewResult = null }
        )
    }
}

@Composable
private fun ParentAttendanceTab(
    strings: AppStrings,
    child: Student,
    attendanceRecords: List<DailyAttendance>
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val history = remember(attendanceRecords, child.id) {
        attendanceRecords.mapNotNull { att ->
            val rec = att.records.firstOrNull { it.studentId == child.id } ?: return@mapNotNull null
            att.date to rec.status
        }.sortedByDescending { it.first }
    }
    val todayStatus = history.firstOrNull { it.first == todayIso }?.second

    val presentDates = remember(history) { history.filter { it.second == "PRESENT" }.map { it.first } }
    val absentDates = remember(history) { history.filter { it.second == "ABSENT" }.map { it.first } }
    val lateDates = remember(history) { history.filter { it.second == "LATE" }.map { it.first } }
    val excusedDates = remember(history) { history.filter { it.second == "EXCUSED" }.map { it.first } }

    var expandedCategory by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SurfaceWhite,
                border = BorderStroke(1.dp, BorderSoft)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.todayStatus, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusBadge(
                        text = todayStatus?.let { strings.attendanceStatusLabel(it) } ?: "-",
                        textColor = when (todayStatus) {
                            "PRESENT" -> GreenAccent
                            "ABSENT" -> RedDanger
                            "LATE" -> AmberDark
                            else -> NavyPrimary
                        },
                        backgroundColor = when (todayStatus) {
                            "PRESENT" -> GreenBackground
                            "ABSENT" -> RedBackground
                            "LATE" -> AmberBackground
                            else -> BlueSurface
                        }
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.present,
                    value = presentDates.size.toString(),
                    accentColor = GreenAccent,
                    icon = Icons.Default.CheckCircle,
                    onClick = { expandedCategory = if (expandedCategory == "PRESENT") null else "PRESENT" },
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.absent,
                    value = absentDates.size.toString(),
                    accentColor = RedDanger,
                    icon = Icons.Default.Cancel,
                    onClick = { expandedCategory = if (expandedCategory == "ABSENT") null else "ABSENT" },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.late,
                    value = lateDates.size.toString(),
                    accentColor = AmberWarning,
                    icon = Icons.Default.Schedule,
                    onClick = { expandedCategory = if (expandedCategory == "LATE") null else "LATE" },
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.excused,
                    value = excusedDates.size.toString(),
                    accentColor = BlueSecondary,
                    icon = Icons.Default.EventNote,
                    onClick = { expandedCategory = if (expandedCategory == "EXCUSED") null else "EXCUSED" },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        val expandedDates = when (expandedCategory) {
            "PRESENT" -> presentDates
            "ABSENT" -> absentDates
            "LATE" -> lateDates
            "EXCUSED" -> excusedDates
            else -> emptyList()
        }

        if (expandedCategory != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderSoft)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${strings.attendanceStatusLabel(expandedCategory!!)} (${expandedDates.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        if (expandedDates.isEmpty()) {
                            Text("-", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        } else {
                            expandedDates.forEachIndexed { idx, iso ->
                                Text(
                                    text = "${idx + 1}. ${strings.formatWeekdayDate(iso)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ParentFeesTab(
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    child: Student,
    feePayments: List<FeePayment>,
    notifications: List<SchoolNotification>
) {
    val childPayments = remember(feePayments, child.id) {
        feePayments.filter { it.studentId == child.id && it.isPublished }
    }
    val childNotifs = remember(notifications, child.id) {
        notifications.filter { it.targetStudentId == child.id }
    }
    val totalBilled = childPayments.sumOf { it.amount }
    val totalPaid = childPayments.sumOf { it.amountPaid }
    val balance = childPayments.sumOf { it.balance }
    var receiptPreview by remember { mutableStateOf<FeePayment?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (balance > 0.0) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AmberBackground,
                    border = BorderStroke(1.dp, AmberWarning)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = AmberDark)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.unpaidFeesWarning, color = AmberDark, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.totalBilled,
                    value = "$${String.format(Locale.US, "%.0f", totalBilled)}",
                    accentColor = NavyPrimary,
                    icon = Icons.Default.Receipt,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.totalPaid,
                    value = "$${String.format(Locale.US, "%.0f", totalPaid)}",
                    accentColor = GreenAccent,
                    icon = Icons.Default.CheckCircle,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.outstandingBalance,
                    value = "$${String.format(Locale.US, "%.0f", balance)}",
                    accentColor = if (balance > 0) RedDanger else GreenAccent,
                    icon = Icons.Default.AccountBalanceWallet,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (childPayments.isEmpty()) {
            item { EmptyStateCard(icon = Icons.Default.Payments, message = strings.noFeesYet) }
        } else {
            items(childPayments, key = { it.id }) { pay ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderSoft)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(pay.feeName, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${strings.totalBilled}: $${String.format(Locale.US, "%.2f", pay.amount)} • ${strings.balanceLabel}: $${String.format(Locale.US, "%.2f", pay.balance)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            if (pay.receiptNo.isNotBlank()) {
                                Text("${strings.receiptNo}: ${pay.receiptNo}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                            }
                        }
                        if (pay.receiptNo.isNotBlank()) {
                            VibrantTintedButton(
                                text = strings.viewReceipt,
                                icon = Icons.Default.ReceiptLong,
                                onClick = { receiptPreview = pay }
                            )
                        } else {
                            StatusBadge(
                                text = strings.paymentStatusLabel(pay.status),
                                textColor = AmberDark,
                                backgroundColor = AmberBackground
                            )
                        }
                    }
                }
            }
        }

        if (childNotifs.isNotEmpty()) {
            items(childNotifs, key = { it.id }) { n ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = BlueSurface.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, BlueLight.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(n.title, fontWeight = FontWeight.Bold, color = NavyPrimary)
                        Text(n.message, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
            }
        }
    }

    receiptPreview?.let { rec ->
        FeeReceiptPreviewDialog(
            school = schoolConfig,
            payment = rec,
            strings = strings,
            onDismiss = { receiptPreview = null }
        )
    }
}

@Composable
private fun ParentRemarksTab(
    strings: AppStrings,
    child: Student,
    remarks: List<StudentRemark>
) {
    val childRemarks = remember(remarks, child.id) {
        remarks.filter { it.studentId == child.id }
    }
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (childRemarks.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.RateReview, message = strings.noRemarksYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(childRemarks, key = { it.id }) { rem ->
                    val (fg, bg) = when (rem.category) {
                        "EXCELLENT_BEHAVIOR" -> VioletAccent to VioletBackground
                        "NEEDS_IMPROVEMENT" -> AmberDark to AmberBackground
                        else -> GreenAccent to GreenBackground
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, fg.copy(alpha = 0.35f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(text = strings.remarkCategoryLabel(rem.category), textColor = fg, backgroundColor = bg)
                                Text(rem.date, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Text(rem.message, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                            Text("— ${rem.teacherName}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        }
                    }
                }
            }
        }
    }
}
