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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

private enum class AdminTab {
    DASHBOARD, TEACHERS, CLASSES, STUDENTS, EXAMS, FEES, REPORTS
}

@Composable
fun AdminDashboardScreen(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    teachers: List<Teacher>,
    classes: List<ClassRoom>,
    students: List<Student>,
    attendanceRecords: List<DailyAttendance>,
    examFolders: List<ExamFolder>,
    examinations: List<Examination>,
    examResults: List<ExamResult>,
    fees: List<Fee>,
    feePayments: List<FeePayment>,
    isOnline: Boolean,
    pendingCount: Int
) {
    BackHandler {
        viewModel.navigateTo(PortalRoute.WELCOME)
    }

    var currentTab by remember { mutableStateOf(AdminTab.DASHBOARD) }
    var showSettingsDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = BackgroundLight,
        topBar = {
            SubScreenBackBar(
                title = strings.adminPortal,
                subtitle = schoolConfig.name,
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
                    IconButton(onClick = { showSettingsDialog = true }) {
                        Icon(Icons.Default.Settings, contentDescription = strings.schoolSettings, tint = NavyPrimary)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceWhite,
                tonalElevation = 4.dp
            ) {
                val navItems = listOf(
                    Triple(AdminTab.DASHBOARD, strings.dashboardTab, Icons.Default.Dashboard),
                    Triple(AdminTab.TEACHERS, strings.teachersTab, Icons.Default.Person),
                    Triple(AdminTab.CLASSES, strings.classesTab, Icons.Default.MeetingRoom),
                    Triple(AdminTab.STUDENTS, strings.studentsTab, Icons.Default.Groups),
                    Triple(AdminTab.EXAMS, strings.examsTab, Icons.Default.FolderSpecial),
                    Triple(AdminTab.FEES, strings.feesTab, Icons.Default.Payments)
                )
                navItems.forEach { (tab, label, icon) ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NavyPrimary,
                            selectedTextColor = NavyPrimary,
                            indicatorColor = BlueSurface
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                AdminTab.DASHBOARD -> AdminOverviewTab(
                    strings = strings,
                    schoolConfig = schoolConfig,
                    students = students,
                    teachers = teachers,
                    classes = classes,
                    examinations = examinations,
                    attendanceRecords = attendanceRecords,
                    feePayments = feePayments,
                    onNavigateTab = { currentTab = it },
                    onOpenSettings = { showSettingsDialog = true }
                )
                AdminTab.TEACHERS -> AdminTeachersTab(viewModel, strings, teachers)
                AdminTab.CLASSES -> AdminClassesTab(viewModel, strings, classes, teachers, students)
                AdminTab.STUDENTS -> AdminStudentsTab(viewModel, strings, students, classes)
                AdminTab.EXAMS -> AdminExamsTab(
                    viewModel = viewModel,
                    strings = strings,
                    schoolConfig = schoolConfig,
                    examFolders = examFolders,
                    examinations = examinations,
                    examResults = examResults,
                    students = students
                )
                AdminTab.FEES -> AdminFeesTab(
                    viewModel = viewModel,
                    strings = strings,
                    schoolConfig = schoolConfig,
                    fees = fees,
                    feePayments = feePayments,
                    students = students
                )
                AdminTab.REPORTS -> AdminReportsTab(
                    strings = strings,
                    schoolConfig = schoolConfig,
                    examResults = examResults,
                    students = students
                )
            }
        }
    }

    if (showSettingsDialog) {
        AdminSettingsDialog(
            schoolConfig = schoolConfig,
            strings = strings,
            onDismiss = { showSettingsDialog = false },
            onSave = {
                viewModel.saveSchoolConfig(it)
                showSettingsDialog = false
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    students: List<Student>,
    teachers: List<Teacher>,
    classes: List<ClassRoom>,
    examinations: List<Examination>,
    attendanceRecords: List<DailyAttendance>,
    feePayments: List<FeePayment>,
    onNavigateTab: (AdminTab) -> Unit,
    onOpenSettings: () -> Unit
) {
    val todayIso = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val todayAttendances = remember(attendanceRecords, todayIso) {
        attendanceRecords.filter { it.date == todayIso }
    }
    val presentTodayList = remember(todayAttendances) {
        todayAttendances.flatMap { it.records }.filter { it.status == "PRESENT" }
    }
    val absentTodayList = remember(todayAttendances) {
        todayAttendances.flatMap { it.records }.filter { it.status == "ABSENT" }
    }
    val publishedCount = remember(examinations) {
        examinations.count { it.status == "PUBLISHED" || it.status == "LOCKED" }
    }
    val unpaidFeesCount = remember(feePayments) {
        feePayments.count { it.status != "PAID" }
    }

    var attendanceDialogTitle by remember { mutableStateOf<String?>(null) }
    var attendanceDialogRecords by remember { mutableStateOf<List<AttendanceRecordItem>>(emptyList()) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.horizontalGradient(listOf(NavyDark, NavyPrimary, BlueSecondary)))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = schoolConfig.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${schoolConfig.motto} • ${schoolConfig.academicYear}",
                        style = MaterialTheme.typography.bodySmall,
                        color = BlueSurface
                    )
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.totalStudents,
                    value = students.size.toString(),
                    accentColor = NavyPrimary,
                    icon = Icons.Default.Groups,
                    onClick = { onNavigateTab(AdminTab.STUDENTS) },
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.totalTeachers,
                    value = teachers.size.toString(),
                    accentColor = GreenAccent,
                    icon = Icons.Default.Person,
                    onClick = { onNavigateTab(AdminTab.TEACHERS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.totalClasses,
                    value = classes.size.toString(),
                    accentColor = BlueSecondary,
                    icon = Icons.Default.MeetingRoom,
                    onClick = { onNavigateTab(AdminTab.CLASSES) },
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.publishedExams,
                    value = publishedCount.toString(),
                    accentColor = VioletAccent,
                    icon = Icons.Default.AssignmentTurnedIn,
                    onClick = { onNavigateTab(AdminTab.EXAMS) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatCard(
                    title = strings.presentToday,
                    value = presentTodayList.size.toString(),
                    accentColor = GreenAccent,
                    icon = Icons.Default.CheckCircle,
                    onClick = {
                        attendanceDialogTitle = strings.presentStudentsToday
                        attendanceDialogRecords = presentTodayList
                    },
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    title = strings.absentToday,
                    value = absentTodayList.size.toString(),
                    accentColor = RedDanger,
                    icon = Icons.Default.Cancel,
                    onClick = {
                        attendanceDialogTitle = strings.absentStudentsToday
                        attendanceDialogRecords = absentTodayList
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            StatCard(
                title = strings.unpaidFees,
                value = unpaidFeesCount.toString(),
                accentColor = AmberWarning,
                icon = Icons.Default.ReceiptLong,
                onClick = { onNavigateTab(AdminTab.FEES) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Text(
                text = strings.quickActions,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                VibrantTintedButton(
                    text = strings.reportsTab,
                    icon = Icons.Default.Assessment,
                    onClick = { onNavigateTab(AdminTab.REPORTS) },
                    modifier = Modifier.weight(1f)
                )
                VibrantTintedButton(
                    text = strings.schoolSettings,
                    icon = Icons.Default.Settings,
                    tintColor = VioletAccent,
                    containerColor = VioletBackground,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (attendanceDialogTitle != null) {
        AlertDialog(
            onDismissRequest = { attendanceDialogTitle = null },
            title = { Text(attendanceDialogTitle!!) },
            text = {
                if (attendanceDialogRecords.isEmpty()) {
                    Text(strings.noAttendanceToday, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        attendanceDialogRecords.forEachIndexed { idx, rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceSubtle)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${idx + 1}. ${rec.studentName}", fontWeight = FontWeight.Medium)
                                Text(rec.studentId, color = TextMuted, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { attendanceDialogTitle = null }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun AdminTeachersTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    teachers: List<Teacher>
) {
    var editingTeacher by remember { mutableStateOf<Teacher?>(null) }
    var showForm by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        VibrantGradientButton(
            text = strings.addTeacher,
            icon = Icons.Default.PersonAdd,
            onClick = {
                editingTeacher = null
                showForm = true
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "add_teacher_button"
        )
        Spacer(Modifier.height(12.dp))
        if (teachers.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.Person, message = strings.noTeachersYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(teachers, key = { it.id }) { teacher ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarImage(photoBase64 = teacher.photoUrl, fallbackName = teacher.fullName, accentColor = GreenAccent)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(teacher.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                if (teacher.phone.isNotBlank()) {
                                    Text(teacher.phone, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                if (teacher.email.isNotBlank()) {
                                    Text(teacher.email, style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                            }
                            IconButton(onClick = {
                                editingTeacher = teacher
                                showForm = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = NavyPrimary)
                            }
                            IconButton(onClick = { viewModel.deleteTeacher(teacher.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = RedDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var name by remember { mutableStateOf(editingTeacher?.fullName.orEmpty()) }
        var phone by remember { mutableStateOf(editingTeacher?.phone.orEmpty()) }
        var email by remember { mutableStateOf(editingTeacher?.email.orEmpty()) }
        var photo by remember { mutableStateOf(editingTeacher?.photoUrl) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editingTeacher == null) strings.addTeacher else strings.editTeacher) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PhotoPickerSection(photoBase64 = photo, onPhotoChanged = { photo = it }, strings = strings, fallbackName = name)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.fullName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(strings.email) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.saveTeacher(editingTeacher, name, phone, email, photo)
                        showForm = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showForm = false }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
private fun AdminClassesTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    classes: List<ClassRoom>,
    teachers: List<Teacher>,
    students: List<Student>
) {
    var editingClass by remember { mutableStateOf<ClassRoom?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var previewClass by remember { mutableStateOf<ClassRoom?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        VibrantGradientButton(
            text = strings.addClass,
            icon = Icons.Default.AddBusiness,
            onClick = {
                editingClass = null
                showForm = true
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "add_class_button"
        )
        Spacer(Modifier.height(12.dp))
        if (classes.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.MeetingRoom, message = strings.noClassesYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(classes, key = { it.id }) { room ->
                    val count = students.count { it.classId == room.id }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderSoft),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { previewClass = room }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(BlueSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.MeetingRoom, contentDescription = null, tint = NavyPrimary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(room.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "${strings.classTeacher}: ${room.classTeacherName.ifBlank { "-" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatusBadge(
                                        text = "${strings.accessCodeLabel}: ${room.accessCode}",
                                        textColor = AmberDark,
                                        backgroundColor = AmberBackground
                                    )
                                    StatusBadge(
                                        text = "$count ${strings.studentsTab}",
                                        textColor = NavyPrimary,
                                        backgroundColor = BlueSurface
                                    )
                                }
                            }
                            IconButton(onClick = {
                                editingClass = room
                                showForm = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = NavyPrimary)
                            }
                            IconButton(onClick = { viewModel.deleteClassRoom(room.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = RedDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        var name by remember { mutableStateOf(editingClass?.name.orEmpty()) }
        var accessCode by remember { mutableStateOf(editingClass?.accessCode ?: (1000..9999).random().toString()) }
        var selectedTeacher by remember {
            mutableStateOf(teachers.firstOrNull { it.id == editingClass?.classTeacherId } ?: teachers.firstOrNull())
        }
        var teacherExpanded by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showForm = false },
            title = { Text(if (editingClass == null) strings.addClass else strings.editClass) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.className) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = accessCode,
                        onValueChange = { accessCode = it },
                        label = { Text(strings.accessCodeLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Box {
                        OutlinedTextField(
                            value = selectedTeacher?.fullName ?: strings.selectTeacher,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.classTeacher) },
                            trailingIcon = {
                                IconButton(onClick = { teacherExpanded = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { teacherExpanded = true }
                        )
                        DropdownMenu(expanded = teacherExpanded, onDismissRequest = { teacherExpanded = false }) {
                            teachers.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t.fullName) },
                                    onClick = {
                                        selectedTeacher = t
                                        teacherExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        viewModel.saveClassRoom(editingClass, name, selectedTeacher, accessCode)
                        showForm = false
                    }
                ) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showForm = false }) { Text(strings.cancel) }
            }
        )
    }

    if (previewClass != null) {
        val classStudents = students.filter { it.classId == previewClass!!.id }.sortedBy { it.id }
        AlertDialog(
            onDismissRequest = { previewClass = null },
            title = { Text("${previewClass!!.name} • ${strings.classStudents}") },
            text = {
                if (classStudents.isEmpty()) {
                    Text(strings.noStudentsYet)
                } else {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 340.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        classStudents.forEach { st ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SurfaceSubtle)
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarImage(photoBase64 = st.photoUrl, fallbackName = st.fullName, size = 36.dp)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${st.id} - ${st.fullName}", fontWeight = FontWeight.SemiBold)
                                    Text("${strings.linkingCode}: ${st.linkingCode}", style = MaterialTheme.typography.labelSmall, color = NavyPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewClass = null }) { Text(strings.close) }
            }
        )
    }
}

@Composable
private fun AdminStudentsTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    students: List<Student>,
    classes: List<ClassRoom>
) {
    var search by remember { mutableStateOf("") }
    var selectedClassFilter by remember { mutableStateOf<String?>(null) }
    var editingStudent by remember { mutableStateOf<Student?>(null) }
    var showForm by remember { mutableStateOf(false) }

    val filtered = remember(students, search, selectedClassFilter) {
        students.filter { st ->
            val matchesClass = selectedClassFilter == null || st.classId == selectedClassFilter
            val matchesQuery = search.isBlank() ||
                st.fullName.contains(search, ignoreCase = true) ||
                st.id.contains(search, ignoreCase = true)
            matchesClass && matchesQuery
        }.sortedBy { it.id }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        VibrantGradientButton(
            text = strings.addStudent,
            icon = Icons.Default.PersonAddAlt1,
            enabled = classes.isNotEmpty(),
            onClick = {
                editingStudent = null
                showForm = true
            },
            modifier = Modifier.fillMaxWidth(),
            testTag = "add_student_button"
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text(strings.searchStudentsHint) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedClassFilter == null,
                onClick = { selectedClassFilter = null },
                label = { Text(strings.all) }
            )
            classes.forEach { cls ->
                FilterChip(
                    selected = selectedClassFilter == cls.id,
                    onClick = { selectedClassFilter = cls.id },
                    label = { Text(cls.name) }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (filtered.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.Groups, message = strings.noStudentsYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { st ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, BorderSoft)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarImage(photoBase64 = st.photoUrl, fallbackName = st.fullName)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${st.id} • ${st.fullName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${st.className} • ${st.parentPhone}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                Spacer(Modifier.height(4.dp))
                                StatusBadge(
                                    text = "${strings.linkingCode}: ${st.linkingCode}",
                                    textColor = NavyPrimary,
                                    backgroundColor = BlueSurface
                                )
                            }
                            IconButton(onClick = {
                                editingStudent = st
                                showForm = true
                            }) {
                                Icon(Icons.Default.Edit, contentDescription = strings.edit, tint = NavyPrimary)
                            }
                            IconButton(onClick = { viewModel.deleteStudent(st) }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = RedDanger)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm && classes.isNotEmpty()) {
        StudentFormDialog(
            strings = strings,
            existing = editingStudent,
            classes = classes,
            lockedClass = null,
            onDismiss = { showForm = false },
            onSave = { name, father, mother, phone, gender, cls, photo ->
                viewModel.saveStudent(editingStudent, name, father, mother, phone, gender, cls, photo)
                showForm = false
            }
        )
    }
}

@Composable
fun StudentFormDialog(
    strings: AppStrings,
    existing: Student?,
    classes: List<ClassRoom>,
    lockedClass: ClassRoom?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, ClassRoom, String?) -> Unit
) {
    var fullName by remember { mutableStateOf(existing?.fullName.orEmpty()) }
    var fatherName by remember { mutableStateOf(existing?.fatherName.orEmpty()) }
    var motherName by remember { mutableStateOf(existing?.motherName.orEmpty()) }
    var parentPhone by remember { mutableStateOf(existing?.parentPhone.orEmpty()) }
    var gender by remember { mutableStateOf(existing?.gender ?: "Male") }
    var selectedClass by remember {
        mutableStateOf(
            lockedClass ?: classes.firstOrNull { it.id == existing?.classId } ?: classes.first()
        )
    }
    var photo by remember { mutableStateOf(existing?.photoUrl) }
    var classDropdown by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) strings.addStudent else strings.editStudent) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PhotoPickerSection(photoBase64 = photo, onPhotoChanged = { photo = it }, strings = strings, fallbackName = fullName)
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text(strings.fullName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fatherName, onValueChange = { fatherName = it }, label = { Text(strings.fatherName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = motherName, onValueChange = { motherName = it }, label = { Text(strings.motherName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = parentPhone,
                    onValueChange = { parentPhone = it },
                    label = { Text(strings.parentPhone) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = gender == "Male", onClick = { gender = "Male" }, label = { Text(strings.male) })
                    FilterChip(selected = gender == "Female", onClick = { gender = "Female" }, label = { Text(strings.female) })
                }
                if (lockedClass == null) {
                    Box {
                        OutlinedTextField(
                            value = selectedClass.name,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.selectClass) },
                            trailingIcon = {
                                IconButton(onClick = { classDropdown = true }) {
                                    Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { classDropdown = true }
                        )
                        DropdownMenu(expanded = classDropdown, onDismissRequest = { classDropdown = false }) {
                            classes.forEach { cls ->
                                DropdownMenuItem(
                                    text = { Text(cls.name) },
                                    onClick = {
                                        selectedClass = cls
                                        classDropdown = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = fullName.isNotBlank(),
                onClick = {
                    onSave(fullName, fatherName, motherName, parentPhone, gender, selectedClass, photo)
                }
            ) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}

@Composable
private fun AdminExamsTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    examFolders: List<ExamFolder>,
    examinations: List<Examination>,
    examResults: List<ExamResult>,
    students: List<Student>
) {
    var showCreateFolder by remember { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf<ExamFolder?>(null) }
    var inspectingExam by remember { mutableStateOf<Examination?>(null) }
    var previewTuple by remember { mutableStateOf<Pair<Student, ExamResult>?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (selectedFolder == null) {
            VibrantGradientButton(
                text = strings.createExamFolder,
                icon = Icons.Default.CreateNewFolder,
                onClick = { showCreateFolder = true },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            if (examFolders.isEmpty()) {
                EmptyStateCard(icon = Icons.Default.FolderSpecial, message = strings.noExamFolders)
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(examFolders, key = { it.id }) { folder ->
                        val count = examinations.count { it.folderId == folder.id }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = SurfaceWhite,
                            border = BorderStroke(1.dp, BorderSoft),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFolder = folder }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${strings.examTypeLabel(folder.examType)} • $count ${strings.examsTab}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                IconButton(onClick = { viewModel.deleteExamFolder(folder.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = RedDanger)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val folderExams = examinations.filter { it.folderId == selectedFolder!!.id }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedFolder = null }) {
                    Text("← ${selectedFolder!!.name}", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(folderExams, key = { it.id }) { exam ->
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
                                    Text("${exam.name} (${exam.className})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("${exam.subjects.size} ${strings.subjectLabel}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                                StatusBadge(
                                    text = strings.examStatusLabel(exam.status),
                                    textColor = if (exam.status == "PUBLISHED") GreenAccent else NavyPrimary,
                                    backgroundColor = if (exam.status == "PUBLISHED") GreenBackground else BlueSurface
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                VibrantTintedButton(
                                    text = strings.previewReport,
                                    icon = Icons.Default.Visibility,
                                    onClick = { inspectingExam = exam },
                                    modifier = Modifier.weight(1f)
                                )
                                if (exam.status != "PUBLISHED" && exam.status != "LOCKED") {
                                    VibrantGradientButton(
                                        text = strings.publishResults,
                                        icon = Icons.Default.Publish,
                                        colors = listOf(GreenAccent, GreenLight),
                                        onClick = { viewModel.updateExamStatus(exam, "PUBLISHED") },
                                        modifier = Modifier.weight(1f)
                                    )
                                } else if (exam.status == "PUBLISHED") {
                                    VibrantTintedButton(
                                        text = strings.lockExam,
                                        icon = Icons.Default.Lock,
                                        tintColor = AmberDark,
                                        containerColor = AmberBackground,
                                        onClick = { viewModel.updateExamStatus(exam, "LOCKED") },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFolder) {
        var name by remember { mutableStateOf("") }
        var examType by remember { mutableStateOf("MONTHLY") }
        var desc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            title = { Text(strings.createExamFolder) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.folderName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MONTHLY", "MIDTERM", "FINAL").forEach { t ->
                            FilterChip(
                                selected = examType == t,
                                onClick = { examType = t },
                                label = { Text(strings.examTypeLabel(t)) }
                            )
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(strings.description) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = {
                    viewModel.createExamFolder(name, examType, desc)
                    showCreateFolder = false
                }) { Text(strings.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolder = false }) { Text(strings.cancel) }
            }
        )
    }

    if (inspectingExam != null) {
        val results = examResults.filter { it.examId == inspectingExam!!.id }.sortedBy { it.position }
        AlertDialog(
            onDismissRequest = { inspectingExam = null },
            title = { Text("${inspectingExam!!.name} • ${inspectingExam!!.className}") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    results.forEach { res ->
                        val st = students.firstOrNull { it.id == res.studentId }
                            ?: Student(id = res.studentId, fullName = res.studentName, className = res.className)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceSubtle)
                                .clickable { previewTuple = st to res }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("#${res.position}", fontWeight = FontWeight.Bold, color = NavyPrimary, modifier = Modifier.width(34.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(res.studentName, fontWeight = FontWeight.SemiBold)
                                Text("${res.totalObtained.toInt()}/${res.totalMax.toInt()} (${String.format(Locale.US, "%.1f", res.percentage)}%) • ${res.grade}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            }
                            Icon(Icons.Default.Visibility, contentDescription = strings.previewReport, tint = BlueSecondary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { inspectingExam = null }) { Text(strings.close) }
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
private fun AdminFeesTab(
    viewModel: SchoolViewModel,
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    fees: List<Fee>,
    feePayments: List<FeePayment>,
    students: List<Student>
) {
    var selectedReceipt by remember { mutableStateOf<FeePayment?>(null) }
    var paymentTarget by remember { mutableStateOf<Pair<Fee, FeePayment>?>(null) }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (feePayments.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.Payments, message = strings.noFeesYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(feePayments, key = { it.id }) { pay ->
                    val fee = fees.firstOrNull { it.id == pay.feeId }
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
                                    Text("${pay.studentName} (${pay.className})", fontWeight = FontWeight.Bold)
                                    Text("${pay.feeName} • $${String.format(Locale.US, "%.2f", pay.amount)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                                StatusBadge(
                                    text = strings.paymentStatusLabel(pay.status),
                                    textColor = if (pay.status == "PAID") GreenAccent else AmberDark,
                                    backgroundColor = if (pay.status == "PAID") GreenBackground else AmberBackground
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (pay.status != "PAID" && fee != null) {
                                    VibrantGradientButton(
                                        text = strings.recordPayment,
                                        icon = Icons.Default.Check,
                                        colors = listOf(GreenAccent, GreenLight),
                                        onClick = { paymentTarget = fee to pay },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pay.receiptNo.isNotBlank()) {
                                    VibrantTintedButton(
                                        text = strings.viewReceipt,
                                        icon = Icons.Default.Receipt,
                                        onClick = { selectedReceipt = pay },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    paymentTarget?.let { (fee, pay) ->
        var amountInput by remember { mutableStateOf(pay.amount.toString()) }
        val student = students.firstOrNull { it.id == pay.studentId }
            ?: Student(id = pay.studentId, fullName = pay.studentName, classId = pay.classId, className = pay.className)
        AlertDialog(
            onDismissRequest = { paymentTarget = null },
            title = { Text("${strings.recordPayment} • ${pay.studentName}") },
            text = {
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text(strings.amountPaid) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val paidVal = amountInput.toDoubleOrNull() ?: pay.amount
                    viewModel.recordFeePayment(fee, student, paidVal) { receipt ->
                        selectedReceipt = receipt
                    }
                    paymentTarget = null
                }) { Text(strings.confirm) }
            },
            dismissButton = {
                TextButton(onClick = { paymentTarget = null }) { Text(strings.cancel) }
            }
        )
    }

    selectedReceipt?.let { rec ->
        FeeReceiptPreviewDialog(
            school = schoolConfig,
            payment = rec,
            strings = strings,
            onDismiss = { selectedReceipt = null }
        )
    }
}

@Composable
private fun AdminReportsTab(
    strings: AppStrings,
    schoolConfig: SchoolConfig,
    examResults: List<ExamResult>,
    students: List<Student>
) {
    val context = LocalContext.current
    var previewTuple by remember { mutableStateOf<Pair<Student, ExamResult>?>(null) }
    val published = remember(examResults) { examResults.filter { it.isPublished }.sortedBy { it.position } }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        if (published.isEmpty()) {
            EmptyStateCard(icon = Icons.Default.Assessment, message = strings.noResultsYet)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(published, key = { it.id }) { res ->
                    val st = students.firstOrNull { it.id == res.studentId }
                        ?: Student(id = res.studentId, fullName = res.studentName, className = res.className)
                    StudentResultSummaryCard(
                        result = res,
                        strings = strings,
                        onPreview = { previewTuple = st to res },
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
private fun AdminSettingsDialog(
    schoolConfig: SchoolConfig,
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSave: (SchoolConfig) -> Unit
) {
    var name by remember { mutableStateOf(schoolConfig.name) }
    var motto by remember { mutableStateOf(schoolConfig.motto) }
    var address by remember { mutableStateOf(schoolConfig.address) }
    var phone by remember { mutableStateOf(schoolConfig.phone) }
    var email by remember { mutableStateOf(schoolConfig.email) }
    var year by remember { mutableStateOf(schoolConfig.academicYear) }
    var adminPass by remember { mutableStateOf(schoolConfig.adminPasscode) }
    var teacherPass by remember { mutableStateOf(schoolConfig.teacherPasscode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.schoolSettings) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.schoolName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = motto, onValueChange = { motto = it }, label = { Text(strings.schoolMotto) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.schoolAddress) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.schoolPhone) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(strings.schoolEmail) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text(strings.academicYear) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = adminPass, onValueChange = { adminPass = it }, label = { Text(strings.adminPasscode) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacherPass, onValueChange = { teacherPass = it }, label = { Text(strings.teacherPasscode) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    schoolConfig.copy(
                        name = name.trim(),
                        motto = motto.trim(),
                        address = address.trim(),
                        phone = phone.trim(),
                        email = email.trim(),
                        academicYear = year.trim(),
                        adminPasscode = adminPass.trim(),
                        teacherPasscode = teacherPass.trim()
                    )
                )
            }) { Text(strings.save) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
