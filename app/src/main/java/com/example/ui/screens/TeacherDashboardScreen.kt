package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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

private enum class TeacherTab {
    DASHBOARD, STUDENTS, ATTENDANCE, EXAMS, FEES
}

@Composable
fun TeacherDashboardScreen(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    classes: List<ClassRoom>,
    students: List<Student>,
    attendanceRecords: List<DailyAttendance>,
    examFolders: List<ExamFolder>,
    examinations: List<Examination>,
    examResults: List<ExamResult>,
    fees: List<Fee>,
    feePayments: List<FeePayment>,
    isPortalUnlocked: Boolean,
    unlockedClassIds: Set<String>,
    selectedClassId: String?,
    isOnline: Boolean,
    pendingCount: Int
) {
    BackHandler {
        viewModel.navigateTo(PortalRoute.WELCOME)
    }

    if (!isPortalUnlocked) {
        TeacherPortalPasswordGateScreen(
            strings = strings,
            onBack = { viewModel.navigateTo(PortalRoute.WELCOME) },
            onToggleLanguage = { viewModel.toggleLanguage() },
            onVerify = { passcode, callback ->
                viewModel.verifyTeacherPortalPasscode(passcode, callback)
            }
        )
        return
    }

    val activeClass = classes.firstOrNull { it.id == selectedClassId && it.id in unlockedClassIds }
    if (activeClass == null) {
        ClassPasswordGateScreen(
            strings = strings,
            classes = classes,
            unlockedClassIds = unlockedClassIds,
            onBack = { viewModel.navigateTo(PortalRoute.WELCOME) },
            onSelectUnlockedClass = { viewModel.selectTeacherClass(it) },
            onVerifyClassCode = { classId, code, cb ->
                viewModel.verifyClassAccessCode(classId, code, cb)
            }
        )
        return
    }

    var currentTab by remember { mutableStateOf(TeacherTab.DASHBOARD) }
    var gateModalClass by remember { mutableStateOf<ClassRoom?>(null) }
    val classStudents = remember(students, activeClass.id) {
        students.filter { it.classId == activeClass.id }.sortedBy { it.id }
    }

    Scaffold(
        containerColor = BackgroundLight,
        topBar = {
            Column(modifier = Modifier.background(SurfaceWhite)) {
                SubScreenBackBar(
                    title = "${strings.teacherRoleTitle} • ${activeClass.name}",
                    subtitle = activeClass.classTeacherName.ifBlank { schoolConfig.name },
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
                // Horizontal unlocked/locked class chips shown only after step 1 is unlocked
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    classes.forEach { cls ->
                        val unlocked = cls.id in unlockedClassIds
                        FilterChip(
                            selected = cls.id == activeClass.id,
                            onClick = {
                                if (unlocked) {
                                    viewModel.selectTeacherClass(cls.id)
                                } else {
                                    gateModalClass = cls
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (unlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(cls.name) }
                        )
                    }
                }
                HorizontalDivider(color = BorderSoft)
            }
        },
        bottomBar = {
            NavigationBar(containerColor = SurfaceWhite, tonalElevation = 4.dp) {
                val items = listOf(
                    Triple(TeacherTab.DASHBOARD, strings.dashboardTab, Icons.Default.Dashboard),
                    Triple(TeacherTab.STUDENTS, strings.studentsTab, Icons.Default.Groups),
                    Triple(TeacherTab.ATTENDANCE, strings.attendanceTab, Icons.Default.FactCheck),
                    Triple(TeacherTab.EXAMS, strings.examsTab, Icons.Default.Grading),
                    Triple(TeacherTab.FEES, strings.feesTab, Icons.Default.Payments)
                )
                items.forEach { (tab, label, icon) ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = GreenAccent,
                            selectedTextColor = GreenAccent,
                            indicatorColor = GreenBackground
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (currentTab) {
                TeacherTab.DASHBOARD -> TeacherOverviewTab(
                    strings = strings,
                    activeClass = activeClass,
                    classStudents = classStudents,
                    attendanceRecords = attendanceRecords,
                    examinations = examinations,
                    onSwitchTab = { currentTab = it }
                )
                TeacherTab.STUDENTS -> TeacherStudentsTab(
                    viewModel = viewModel,
                    strings = strings,
                    activeClass = activeClass,
                    classStudents = classStudents
                )
                TeacherTab.ATTENDANCE -> TeacherAttendanceTab(
                    viewModel = viewModel,
                    strings = strings,
                    activeClass = activeClass,
                    classStudents = classStudents,
                    attendanceRecords = attendanceRecords
                )
                TeacherTab.EXAMS -> TeacherExamsTab(
                    viewModel = viewModel,
                    strings = strings,
                    schoolConfig = schoolConfig,
                    activeClass = activeClass,
                    classStudents = classStudents,
                    examFolders = examFolders,
                    examinations = examinations,
                    examResults = examResults
                )
                TeacherTab.FEES -> TeacherFeesTab(
                    viewModel = viewModel,
                    strings = strings,
                    schoolConfig = schoolConfig,
                    activeClass = activeClass,
                    classStudents = classStudents,
                    fees = fees,
                    feePayments = feePayments
                )
            }
        }
    }

    gateModalClass?.let { cls ->
        var code by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { gateModalClass = null },
            title = { Text("${strings.classGateTitle}: ${cls.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it; err = null },
                        label = { Text(strings.accessCodeLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (err != null) Text(err!!, color = RedDanger, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.verifyClassAccessCode(cls.id, code) { ok ->
                        if (ok) gateModalClass = null else err = strings.incorrectPasscode
                    }
                }) { Text(strings.unlock) }
            },
            dismissButton = {
                TextButton(onClick = { gateModalClass = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun TeacherPortalPasswordGateScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onToggleLanguage: () -> Unit,
    onVerify: (String, (Boolean) -> Unit) -> Unit
) {
    var passcode by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .systemBarsPadding()
    ) {
        SubScreenBackBar(
            title = strings.teacherRoleTitle,
            onBack = onBack,
            trailingContent = {
                LanguageTogglePill(langCode = strings.langCode, onToggle = onToggleLanguage)
            }
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = SurfaceWhite,
                shadowElevation = 4.dp,
                border = BorderStroke(1.dp, BorderSoft),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(GreenBackground),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.LockPerson, contentDescription = null, tint = GreenAccent, modifier = Modifier.size(34.dp))
                    }
                    Text(strings.teacherGateTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(strings.teacherGateSubtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it; errorMsg = null },
                        label = { Text(strings.passcodeLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("teacher_portal_passcode_input")
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg!!, color = RedDanger, style = MaterialTheme.typography.bodySmall)
                    }
                    VibrantGradientButton(
                        text = strings.unlock,
                        icon = Icons.Default.LockOpen,
                        colors = listOf(GreenAccent, GreenLight),
                        onClick = {
                            onVerify(passcode) { ok ->
                                if (!ok) errorMsg = strings.incorrectPasscode
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "teacher_portal_unlock_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassPasswordGateScreen(
    strings: AppStrings,
    classes: List<ClassRoom>,
    unlockedClassIds: Set<String>,
    onBack: () -> Unit,
    onSelectUnlockedClass: (String) -> Unit,
    onVerifyClassCode: (String, String, (Boolean) -> Unit) -> Unit
) {
    var selectedClass by remember(classes) { mutableStateOf(classes.firstOrNull()) }
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundLight)
            .systemBarsPadding()
    ) {
        SubScreenBackBar(title = strings.classGateTitle, onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(strings.classGateSubtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            if (classes.isEmpty()) {
                EmptyStateCard(icon = Icons.Default.MeetingRoom, message = strings.noClassesYet)
            } else {
                Text(strings.selectYourClass, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                classes.forEach { cls ->
                    val unlocked = cls.id in unlockedClassIds
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selectedClass?.id == cls.id) BlueSurface else SurfaceWhite,
                        border = BorderStroke(1.5.dp, if (selectedClass?.id == cls.id) NavyPrimary else BorderSoft),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (unlocked) {
                                    onSelectUnlockedClass(cls.id)
                                } else {
                                    selectedClass = cls
                                    err = null
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(cls.name, fontWeight = FontWeight.Bold)
                                Text(cls.classTeacherName, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            StatusBadge(
                                text = if (unlocked) strings.unlockedLabel else strings.lockedLabel,
                                textColor = if (unlocked) GreenAccent else AmberDark,
                                backgroundColor = if (unlocked) GreenBackground else AmberBackground
                            )
                        }
                    }
                }

                selectedClass?.let { cls ->
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it; err = null },
                        label = { Text("${strings.accessCodeLabel} (${cls.name})") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("class_access_code_input")
                    )
                    if (err != null) Text(err!!, color = RedDanger, style = MaterialTheme.typography.bodySmall)
                    VibrantGradientButton(
                        text = strings.unlock,
                        icon = Icons.Default.LockOpen,
                        onClick = {
                            onVerifyClassCode(cls.id, code) { ok ->
                                if (!ok) err = strings.incorrectPasscode
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "class_unlock_button"
                    )
                }
            }
        }
    }
}

@Composable
private fun TeacherOverviewTab(
    strings: AppStrings,
    activeClass: ClassRoom,
    classStudents: List<Student>,
    attendanceRecords: List<DailyAttendance>,
    examinations: List<Examination>,
    onSwitchTab: (TeacherTab) -> Unit
) {
    val today = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val todayAtt = attendanceRecords.firstOrNull { it.classId == activeClass.id && it.date == today }
    val classExams = examinations.count { it.classId == activeClass.id }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.classStudents,
                    value = classStudents.size.toString(),
                    accentColor = NavyPrimary,
                    icon = Icons.Default.Groups,
                    onClick = { onSwitchTab(TeacherTab.STUDENTS) },
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.examsTab,
                    value = classExams.toString(),
                    accentColor = VioletAccent,
                    icon = Icons.Default.Grading,
                    onClick = { onSwitchTab(TeacherTab.EXAMS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.presentToday,
                    value = (todayAtt?.presentCount ?: 0L).toString(),
                    accentColor = GreenAccent,
                    icon = Icons.Default.CheckCircle,
                    onClick = { onSwitchTab(TeacherTab.ATTENDANCE) },
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.absentToday,
                    value = (todayAtt?.absentCount ?: 0L).toString(),
                    accentColor = RedDanger,
                    icon = Icons.Default.Cancel,
                    onClick = { onSwitchTab(TeacherTab.ATTENDANCE) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TeacherStudentsTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    activeClass: ClassRoom,
    classStudents: List<Student>
) {
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var remarkStudent by remember { mutableStateOf<Student?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        VibrantGradientButton(
            text = strings.addStudent,
            icon = Icons.Default.PersonAddAlt1,
            onClick = {
                editingStudent = null
                showForm = true
            },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        if (classStudents.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.Groups, message = strings.noStudentsYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(classStudents, key = { it.id }) { st ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarImage(photoBase64 = st.photoUrl, fallbackName = st.fullName)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${st.id} • ${st.fullName}", fontWeight = FontWeight.Bold)
                                Text("${strings.linkingCode}: ${st.linkingCode}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                            }
                            IconButton(onClick = { remarkStudent = st }) {
                                Icon(Icons.Default.RateReview, contentDescription = strings.writeRemark, tint = VioletAccent)
                            }
                            IconButton(onClick = {
                                editingStudent = st
                                showForm = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = NavyPrimary)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        StudentFormDialog(
            strings = strings,
            existing = editingStudent,
            classes = listOf(activeClass),
            lockedClass = activeClass,
            onDismiss = { showForm = false },
            onSave = { name, father, mother, phone, gender, cls, photo ->
                viewModel.saveStudent(editingStudent, name, father, mother, phone, gender, cls, photo)
                showForm = false
            }
        )
    }

    remarkStudent?.let { st ->
        var category by remember { mutableStateOf("GOOD_PERFORMANCE") }
        var message by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { remarkStudent = null },
            title = { Text("${strings.writeRemark} • ${st.fullName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("GOOD_PERFORMANCE", "EXCELLENT_BEHAVIOR", "NEEDS_IMPROVEMENT").forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(strings.remarkCategoryLabel(cat)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it },
                        label = { Text(strings.remarkMessage) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(enabled = message.isNotBlank(), onClick = {
                    viewModel.addStudentRemark(st, activeClass.classTeacherName, category, message)
                    remarkStudent = null
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { remarkStudent = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun TeacherAttendanceTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    activeClass: ClassRoom,
    classStudents: List<Student>,
    attendanceRecords: List<DailyAttendance>
) {
    var selectedDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
    val existingAtt = remember(attendanceRecords, activeClass.id, selectedDate) {
        attendanceRecords.firstOrNull { it.classId == activeClass.id && it.date == selectedDate }
    }
    val statusMap = remember(activeClass.id, selectedDate, existingAtt, classStudents) {
        mutableStateMapOf<String, String>().apply {
            classStudents.forEach { st ->
                val prev = existingAtt?.records?.firstOrNull { it.studentId == st.id }?.status ?: "PRESENT"
                put(st.id, prev)
            }
        }
    }

    val total = classStudents.size.coerceAtLeast(1)
    val presentPct = (statusMap.values.count { it == "PRESENT" } * 100) / total
    val absentPct = (statusMap.values.count { it == "ABSENT" } * 100) / total

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = selectedDate,
                onValueChange = { selectedDate = it },
                label = { Text(strings.attendanceDate) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            VibrantTintedButton(
                text = strings.markAllPresent,
                icon = Icons.Default.DoneAll,
                tintColor = GreenAccent,
                containerColor = GreenBackground,
                onClick = {
                    classStudents.forEach { statusMap[it.id] = "PRESENT" }
                }
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusBadge("${strings.present}: $presentPct%", GreenAccent, GreenBackground)
            StatusBadge("${strings.absent}: $absentPct%", RedDanger, RedBackground)
        }

        if (classStudents.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.FactCheck, message = strings.noStudentsYet)
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(classStudents, key = { it.id }) { st ->
                    val current = statusMap[st.id] ?: "PRESENT"
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.fullName, fontWeight = FontWeight.SemiBold)
                                Text(st.id, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf(
                                    Triple("PRESENT", "P", GreenAccent),
                                    Triple("ABSENT", "A", RedDanger),
                                    Triple("LATE", "L", AmberDark),
                                    Triple("EXCUSED", "E", BlueSecondary)
                                ).forEach { (code, letter, color) ->
                                    val selected = current == code
                                    Surface(
                                        onClick = { statusMap[st.id] = code },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) color else SurfaceSubtle,
                                        border = BorderStroke(1.dp, if (selected) color else BorderSoft),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = letter,
                                                color = if (selected) Color.White else TextSecondary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            VibrantGradientButton(
                text = strings.saveAttendance,
                icon = Icons.Default.Save,
                colors = listOf(GreenAccent, GreenLight),
                onClick = {
                    viewModel.saveAttendance(activeClass, selectedDate, statusMap.toMap())
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun TeacherExamsTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    activeClass: ClassRoom,
    classStudents: List<Student>,
    examFolders: List<ExamFolder>,
    examinations: List<Examination>,
    examResults: List<ExamResult>
) {
    val context = LocalContext.current
    var showCreateExam by remember { mutableStateOf(false) }
    var marksExam by remember { mutableStateOf<Examination?>(null) }
    var browseReportsExam by remember { mutableStateOf<Examination?>(null) }
    var previewTuple by remember { mutableStateOf<Pair<Student, ExamResult>?>(null) }

    val classExams = remember(examinations, activeClass.id) {
        examinations.filter { it.classId == activeClass.id }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        VibrantGradientButton(
            text = strings.createClassExam,
            icon = Icons.Default.PostAdd,
            enabled = examFolders.isNotEmpty(),
            onClick = { showCreateExam = true },
            modifier = Modifier.fillMaxWidth()
        )
        if (examFolders.isEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(strings.noExamFolders, style = MaterialTheme.typography.bodySmall, color = AmberDark)
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(classExams, key = { it.id }) { exam ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.dp, BorderSoft)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("${exam.folderName} • ${exam.subjects.joinToString { it.name }}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            StatusBadge(
                                text = strings.examStatusLabel(exam.status),
                                textColor = NavyPrimary,
                                backgroundColor = BlueSurface
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (exam.status != "LOCKED") {
                                VibrantGradientButton(
                                    text = strings.enterMarks,
                                    icon = Icons.Default.EditNote,
                                    onClick = { marksExam = exam },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            VibrantTintedButton(
                                text = strings.reportCards,
                                icon = Icons.Default.Article,
                                onClick = { browseReportsExam = exam },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (exam.status == "OPEN" || exam.status == "DRAFT") {
                            VibrantTintedButton(
                                text = strings.submitToAdmin,
                                icon = Icons.Default.Send,
                                tintColor = GreenAccent,
                                containerColor = GreenBackground,
                                onClick = { viewModel.updateExamStatus(exam, "SUBMITTED") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateExam && examFolders.isNotEmpty()) {
        var selectedFolder by remember { mutableStateOf(examFolders.first()) }
        var examName by remember { mutableStateOf("") }
        var subjectsRaw by remember { mutableStateOf("Somali, Arabic, English, Math, Science") }
        var folderDropdown by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showCreateExam = false },
            title = { Text(strings.createClassExam) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box {
                        OutlinedTextField(
                            value = selectedFolder.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.folderName) },
                            trailingIcon = {
                                IconButton(onClick = { folderDropdown = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            },
                            modifier = Modifier.fillMaxWidth().clickable { folderDropdown = true }
                        )
                        DropdownMenu(expanded = folderDropdown, onDismissRequest = { folderDropdown = false }) {
                            examFolders.forEach { f ->
                                DropdownMenuItem(text = { Text(f.name) }, onClick = { selectedFolder = f; folderDropdown = false })
                            }
                        }
                    }
                    OutlinedTextField(value = examName, onValueChange = { examName = it }, label = { Text(strings.examTitle) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subjectsRaw, onValueChange = { subjectsRaw = it }, label = { Text(strings.subjectsCommaHint) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(enabled = examName.isNotBlank() && subjectsRaw.isNotBlank(), onClick = {
                    viewModel.createClassExam(selectedFolder, activeClass, examName, subjectsRaw)
                    showCreateExam = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateExam = false }) { Text(strings.cancel) }
            }
        )
    }

    marksExam?.let { exam ->
        EnterMarksDialog(
            strings = strings,
            exam = exam,
            students = classStudents,
            existingResults = examResults.filter { it.examId == exam.id },
            onDismiss = { marksExam = null },
            onSave = { marksMap, remarksMap ->
                viewModel.saveExamMarksAndRank(exam, marksMap, remarksMap)
                marksExam = null
            }
        )
    }

    browseReportsExam?.let { exam ->
        val results = examResults.filter { it.examId == exam.id }.sortedBy { it.position }
        AlertDialog(
            onDismissRequest = { browseReportsExam = null },
            title = { Text("${strings.reportCards} • ${exam.name}") },
            text = {
                if (results.isEmpty()) {
                    Text(strings.noResultsYet)
                } else {
                    Column(
                        modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        results.forEach { res ->
                            val st = classStudents.firstOrNull { it.id == res.studentId }
                                ?: Student(id = res.studentId, fullName = res.studentName, className = res.className)
                            StudentResultSummaryCard(
                                result = res,
                                strings = strings,
                                onPreview = { previewTuple = st to res },
                                onDownloadPdf = { ReportCardPdfGenerator.savePdfToDownloads(context, schoolConfig, st, res, strings) },
                                onPrint = { ReportCardPdfGenerator.printReportCard(context, schoolConfig, st, res, strings) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { browseReportsExam = null }) { Text(strings.close) }
            }
        )
    }

    previewTuple?.let { (st, res) ->
        StudentReportPreviewDialog(
            school = schoolConfig,
            student = st,
            result = res,
            strings = strings,
            onDismiss = { previewTuple = null }
        )
    }
}

@Composable
private fun EnterMarksDialog(
    strings: AppStrings,
    exam: Examination,
    students: List<Student>,
    existingResults: List<ExamResult>,
    onDismiss: () -> Unit,
    onSave: (Map<String, Map<String, Double>>, Map<String, String>) -> Unit
) {
    val marksState = remember(exam.id, students) {
        mutableStateMapOf<String, MutableMap<String, String>>().apply {
            students.forEach { st ->
                val prev = existingResults.firstOrNull { it.studentId == st.id }
                val subMap = mutableStateMapOf<String, String>()
                exam.subjects.forEach { sub ->
                    val v = prev?.subjectMarks?.get(sub.name)
                    subMap[sub.name] = if (v != null) v.toInt().toString() else ""
                }
                put(st.id, subMap)
            }
        }
    }
    val remarksState = remember(exam.id, students) {
        mutableStateMapOf<String, String>().apply {
            students.forEach { st ->
                val prev = existingResults.firstOrNull { it.studentId == st.id }
                put(st.id, prev?.teacherRemarks.orEmpty())
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.enterMarks} • ${exam.name}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                students.forEach { st ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SurfaceSubtle,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${st.id} - ${st.fullName}", fontWeight = FontWeight.Bold, color = NavyPrimary)
                            exam.subjects.forEach { sub ->
                                val subMap = marksState[st.id]!!
                                OutlinedTextField(
                                    value = subMap[sub.name] ?: "",
                                    onValueChange = { subMap[sub.name] = it },
                                    label = { Text("${sub.name} (/ ${sub.maxMarks.toInt()})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            OutlinedTextField(
                                value = remarksState[st.id] ?: "",
                                onValueChange = { remarksState[st.id] = it },
                                label = { Text("${strings.teacherRemarksLabel} (${strings.autoRemarks})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsedMarks = marksState.mapValues { (_, subMap) ->
                    subMap.mapValues { (_, txt) -> txt.toDoubleOrNull() ?: 0.0 }
                }
                onSave(parsedMarks, remarksState.toMap())
            }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun TeacherFeesTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    activeClass: ClassRoom,
    classStudents: List<Student>,
    fees: List<Fee>,
    feePayments: List<FeePayment>
) {
    var showCreateFee by remember { mutableStateOf(false) }
    var activeFolderFee by remember { mutableStateOf<Fee?>(null) }
    var receiptPreview by remember { mutableStateOf<FeePayment?>(null) }

    val classFees = remember(fees, activeClass.id) {
        fees.filter { it.classId == activeClass.id }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        VibrantGradientButton(
            text = strings.createFeeFolder,
            icon = Icons.Default.AddCard,
            onClick = { showCreateFee = true },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        if (classFees.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.Payments, message = strings.noFeesYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(classFees, key = { it.id }) { fee ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderSoft),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeFolderFee = fee }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.FolderShared, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(fee.feeName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("$${String.format(Locale.US, "%.2f", fee.amount)} • ${fee.dueDate}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            StatusBadge(
                                text = if (fee.isPublished) strings.statusPublished else strings.statusDraft,
                                textColor = if (fee.isPublished) GreenAccent else AmberDark,
                                backgroundColor = if (fee.isPublished) GreenBackground else AmberBackground
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateFee) {
        var feeName by remember { mutableStateOf("") }
        var amountStr by remember { mutableStateOf("") }
        var dueDate by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())) }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFee = false },
            title = { Text(strings.createFeeFolder) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = feeName, onValueChange = { feeName = it }, label = { Text(strings.feeName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text(strings.feeAmount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text(strings.dueDate) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(strings.description) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                val amt = amountStr.toDoubleOrNull() ?: 0.0
                Button(enabled = feeName.isNotBlank() && amt > 0.0, onClick = {
                    viewModel.createFeeFolder(feeName, activeClass, amt, dueDate, desc)
                    showCreateFee = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFee = false }) { Text(strings.cancel) }
            }
        )
    }

    activeFolderFee?.let { fee ->
        val currentFee = fees.firstOrNull { it.id == fee.id } ?: fee
        val paymentsMap = feePayments.filter { it.feeId == fee.id }.associateBy { it.studentId }
        AlertDialog(
            onDismissRequest = { activeFolderFee = null },
            title = { Text("${currentFee.feeName} ($${String.format(Locale.US, "%.2f", currentFee.amount)})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VibrantGradientButton(
                        text = strings.submitFeeToParents,
                        icon = Icons.Default.Send,
                        onClick = { viewModel.submitFeeToParents(currentFee) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        classStudents.forEach { st ->
                            val pay = paymentsMap[st.id]
                            val isPaid = pay?.status == "PAID"
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceSubtle)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${st.id} - ${st.fullName}", fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text = pay?.let { strings.paymentStatusLabel(it.status) } ?: strings.statusUnpaid,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isPaid) GreenAccent else AmberDark
                                    )
                                }
                                if (isPaid && pay != null) {
                                    TextButton(onClick = { receiptPreview = pay }) {
                                        Text(strings.viewReceipt)
                                    }
                                } else {
                                    Button(
                                        onClick = {
                                            viewModel.recordFeePayment(currentFee, st, currentFee.amount) { rec ->
                                                receiptPreview = rec
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = GreenAccent)
                                    ) {
                                        Text(strings.paidButton)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { activeFolderFee = null }) { Text(strings.close) }
            }
        )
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
