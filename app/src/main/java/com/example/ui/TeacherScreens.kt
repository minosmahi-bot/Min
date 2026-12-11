package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.Drawing
import com.example.data.DrawingStatus
import com.example.data.Student
import com.example.data.UiState
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.OchreContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.OnOchreContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherGateScreen(
    isChecking: Boolean,
    feedbackBanner: Pair<Boolean, String>?,
    onClearFeedback: () -> Unit,
    onUnlockTeacher: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var password by rememberSaveable { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.role_teacher_panel)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("teacher_gate_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_label)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FeedbackBannerCard(feedback = feedbackBanner, onDismiss = onClearFeedback)

                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(OchreContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = null,
                                tint = OnOchreContainer,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Text(
                            text = "دخول لوحة تحكم الأستاذ",
                            style = MaterialTheme.typography.headlineMedium,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "أدخل رمز لوحة الأستاذ للوصول إلى جميع التلاميذ وتصحيح رسومهم سحابياً",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text(stringResource(R.string.teacher_password_label)) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teacher_password_input")
                        )

                        Button(
                            onClick = { onUnlockTeacher(password) },
                            enabled = !isChecking,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("teacher_unlock_button")
                        ) {
                            if (isChecking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.teacher_enter_btn),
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TeacherDashboardScreen(
    studentsState: UiState<List<Student>>,
    drawingsState: UiState<List<Drawing>>,
    selectedFilter: TeacherFilter,
    isSubmitting: Boolean,
    feedbackBanner: Pair<Boolean, String>?,
    onClearFeedback: () -> Unit,
    onSelectFilter: (TeacherFilter) -> Unit,
    onGradeDrawing: (String, Int, String) -> Unit,
    onLockTeacher: () -> Unit
) {
    BackHandler(onBack = onLockTeacher)

    var gradingTarget by remember { mutableStateOf<Drawing?>(null) }
    var fullscreenDrawing by remember { mutableStateOf<Drawing?>(null) }

    if (fullscreenDrawing != null) {
        FullScreenDrawingDialog(
            base64 = fullscreenDrawing!!.imageBase64,
            title = "${fullscreenDrawing!!.studentName} • ${fullscreenDrawing!!.title}",
            onDismiss = { fullscreenDrawing = null }
        )
    }

    if (gradingTarget != null) {
        GradeDrawingDialog(
            drawing = gradingTarget!!,
            isSubmitting = isSubmitting,
            onDismiss = { gradingTarget = null },
            onSave = { score, comment ->
                onGradeDrawing(gradingTarget!!.id, score, comment)
                gradingTarget = null
            }
        )
    }

    val allStudents = (studentsState as? UiState.Success)?.data.orEmpty()
    val allDrawings = (drawingsState as? UiState.Success)?.data.orEmpty()
    val pendingCount = allDrawings.count { it.drawingStatus == DrawingStatus.PENDING }
    val gradedCount = allDrawings.count { it.drawingStatus == DrawingStatus.GRADED }

    val filteredDrawings = remember(allDrawings, selectedFilter) {
        when (selectedFilter) {
            TeacherFilter.ALL -> allDrawings
            TeacherFilter.PENDING -> allDrawings.filter { it.drawingStatus == DrawingStatus.PENDING }
            TeacherFilter.GRADED -> allDrawings.filter { it.drawingStatus == DrawingStatus.GRADED }
        }
    }

    val drawingsByStudent = remember(filteredDrawings) {
        filteredDrawings.groupBy { it.userId }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.teacher_students_title)) },
                navigationIcon = {
                    IconButton(onClick = onLockTeacher, modifier = Modifier.testTag("teacher_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_label)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onLockTeacher) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "إغلاق لوحة الأستاذ"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    FeedbackBannerCard(feedback = feedbackBanner, onDismiss = onClearFeedback)
                }

                // Stats Strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard(
                            label = "التلاميذ",
                            value = allStudents.size.toString(),
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "قيد الانتظار",
                            value = pendingCount.toString(),
                            containerColor = OchreContainer,
                            contentColor = OnOchreContainer,
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "المصحّحة",
                            value = gradedCount.toString(),
                            containerColor = EmeraldContainer,
                            contentColor = OnEmeraldContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Filter Chips
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == TeacherFilter.ALL,
                            onClick = { onSelectFilter(TeacherFilter.ALL) },
                            label = { Text("الكل (${allDrawings.size})") }
                        )
                        FilterChip(
                            selected = selectedFilter == TeacherFilter.PENDING,
                            onClick = { onSelectFilter(TeacherFilter.PENDING) },
                            label = { Text("للتصحيح ($pendingCount)") }
                        )
                        FilterChip(
                            selected = selectedFilter == TeacherFilter.GRADED,
                            onClick = { onSelectFilter(TeacherFilter.GRADED) },
                            label = { Text("مصحّحة ($gradedCount)") }
                        )
                    }
                }

                if (studentsState is UiState.Loading || drawingsState is UiState.Loading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (studentsState is UiState.Error) {
                    item {
                        FeedbackBannerCard(feedback = false to studentsState.message, onDismiss = {})
                    }
                } else if (drawingsState is UiState.Error) {
                    item {
                        FeedbackBannerCard(feedback = false to drawingsState.message, onDismiss = {})
                    }
                } else if (allStudents.isEmpty() && allDrawings.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا يوجد تلاميذ مسجلون في السحابة بعد.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(28.dp)
                            )
                        }
                    }
                } else {
                    val displayedStudents = if (selectedFilter == TeacherFilter.ALL) {
                        allStudents
                    } else {
                        allStudents.filter { drawingsByStudent.containsKey(it.userId) }
                    }

                    if (displayedStudents.isEmpty()) {
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "لا توجد رسوم مطابقة للتصفية الحالية.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(24.dp)
                                )
                            }
                        }
                    } else {
                        items(displayedStudents, key = { it.userId }) { student ->
                            val studentDrawings = drawingsByStudent[student.userId].orEmpty()
                            TeacherStudentCard(
                                student = student,
                                drawings = studentDrawings,
                                onViewImage = { fullscreenDrawing = it },
                                onGrade = { gradingTarget = it }
                            )
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun TeacherStudentCard(
    student: Student,
    drawings: List<Drawing>,
    onViewImage: (Drawing) -> Unit,
    onGrade: (Drawing) -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.School,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column {
                        Text(
                            text = student.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "عدد الرسوم: ${drawings.size}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = student.className,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            if (drawings.isEmpty()) {
                Text(
                    text = "لم يرفع هذا التلميذ أي رسم بعد.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                drawings.forEachIndexed { index, drawing ->
                    if (index > 0) HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = drawing.title.ifBlank { "رسم" },
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = formatArabicDate(drawing.createdAt),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DrawingStatusChip(status = drawing.drawingStatus, grade = drawing.grade)
                        }

                        Base64DrawingImage(
                            base64 = drawing.imageBase64,
                            contentDescription = stringResource(R.string.submitted_drawing_desc),
                            contentScale = ContentScale.Crop,
                            onClick = { onViewImage(drawing) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )

                        if (!drawing.teacherComment.isNullOrBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChatBubbleOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = drawing.teacherComment,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (drawing.drawingStatus == DrawingStatus.PENDING) {
                            Button(
                                onClick = { onGrade(drawing) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.grade_drawing_btn), fontWeight = FontWeight.Bold)
                            }
                        } else {
                            OutlinedButton(
                                onClick = { onGrade(drawing) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.edit_grade_btn))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GradeDrawingDialog(
    drawing: Drawing,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (Int, String) -> Unit
) {
    var scoreText by rememberSaveable(drawing.id) {
        mutableStateOf(drawing.grade?.toString() ?: "")
    }
    var commentText by rememberSaveable(drawing.id) {
        mutableStateOf(drawing.teacherComment ?: "")
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "تقييم رسم: ${drawing.studentName}",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = scoreText,
                    onValueChange = { scoreText = it; validationError = null },
                    label = { Text(stringResource(R.string.grade_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { commentText = it },
                    label = { Text(stringResource(R.string.comment_label)) },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    val parsed = scoreText.trim().toIntOrNull()
                    if (parsed == null || parsed !in 0..20) {
                        validationError = "يرجى إدخال علامة صحيحة بين 0 و 20"
                    } else if (commentText.trim().length > 300) {
                        validationError = "يجب ألا يتجاوز التعليق 300 حرف"
                    } else {
                        onSave(parsed, commentText.trim())
                    }
                }
            ) {
                Text(stringResource(R.string.save_grade_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_preview))
            }
        }
    )
}
