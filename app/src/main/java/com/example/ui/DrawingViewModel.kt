package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Drawing
import com.example.data.DrawingRepository
import com.example.data.DrawingStatus
import com.example.data.ImageProcessor
import com.example.data.Student
import com.example.data.UiState
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AppRoute {
    Home,
    StudentRegister,
    StudentLogin,
    StudentWorkspace,
    TeacherGate,
    TeacherDashboard
}

enum class TeacherFilter {
    ALL,
    PENDING,
    GRADED
}

class DrawingViewModel(
    private val repository: DrawingRepository,
    val currentUserId: String,
    val userEmail: String?,
    val userDisplayName: String?
) : ViewModel() {

    private val _currentRoute = MutableStateFlow(AppRoute.Home)
    val currentRoute: StateFlow<AppRoute> = _currentRoute.asStateFlow()

    private val _teacherSessionActive = MutableStateFlow(false)
    val teacherSessionActive: StateFlow<Boolean> = _teacherSessionActive.asStateFlow()

    private val _isTeacherChecking = MutableStateFlow(false)
    val isTeacherChecking: StateFlow<Boolean> = _isTeacherChecking.asStateFlow()

    private val _teacherFilter = MutableStateFlow(TeacherFilter.ALL)
    val teacherFilter: StateFlow<TeacherFilter> = _teacherFilter.asStateFlow()

    private val _previewImageBase64 = MutableStateFlow<String?>(null)
    val previewImageBase64: StateFlow<String?> = _previewImageBase64.asStateFlow()

    private val _isProcessingImage = MutableStateFlow(false)
    val isProcessingImage: StateFlow<Boolean> = _isProcessingImage.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackBanner = MutableStateFlow<Pair<Boolean, String>?>(null)
    val feedbackBanner: StateFlow<Pair<Boolean, String>?> = _feedbackBanner.asStateFlow()

    val studentProfileState: StateFlow<UiState<Student?>> =
        repository.observeStudentProfile(currentUserId)
            .map<Student?, UiState<Student?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrowCancellation(error)
                Log.w(TAG, "Error observing student profile", firestoreError)
                emit(
                    UiState.Error(
                        friendlyFirestoreMessage(firestoreError, "تعذر تحميل ملف التلميذ من السحابة")
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val studentDrawingsState: StateFlow<UiState<List<Drawing>>> =
        repository.observeStudentDrawings(currentUserId)
            .map<List<Drawing>, UiState<List<Drawing>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreErrorOrThrowCancellation(error)
                Log.w(TAG, "Error observing student drawings", firestoreError)
                emit(
                    UiState.Error(
                        friendlyFirestoreMessage(firestoreError, "تعذر تحميل الرسوم والعلامات")
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val teacherStudentsState: StateFlow<UiState<List<Student>>> =
        _teacherSessionActive
            .flatMapLatest { active ->
                if (!active) {
                    flowOf<UiState<List<Student>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeAllStudentsForTeacher(currentUserId)
                        .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreErrorOrThrowCancellation(error)
                            Log.w(TAG, "Error observing teacher students", firestoreError)
                            emit(
                                UiState.Error(
                                    friendlyFirestoreMessage(firestoreError, "تعذر تحميل قائمة التلاميذ")
                                )
                            )
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    @OptIn(ExperimentalCoroutinesApi::class)
    val teacherDrawingsState: StateFlow<UiState<List<Drawing>>> =
        _teacherSessionActive
            .flatMapLatest { active ->
                if (!active) {
                    flowOf<UiState<List<Drawing>>>(UiState.Success(emptyList()))
                } else {
                    repository.observeAllDrawingsForTeacher(currentUserId)
                        .map<List<Drawing>, UiState<List<Drawing>>> { UiState.Success(it) }
                        .catch { error ->
                            val firestoreError = unwrapFirestoreErrorOrThrowCancellation(error)
                            Log.w(TAG, "Error observing teacher drawings", firestoreError)
                            emit(
                                UiState.Error(
                                    friendlyFirestoreMessage(firestoreError, "تعذر تحميل رسوم التلاميذ")
                                )
                            )
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun navigateTo(route: AppRoute) {
        _feedbackBanner.value = null
        if (route != AppRoute.StudentWorkspace) {
            _previewImageBase64.value = null
        }
        _currentRoute.value = route
    }

    fun clearFeedback() {
        _feedbackBanner.value = null
    }

    fun setTeacherFilter(filter: TeacherFilter) {
        _teacherFilter.value = filter
    }

    fun registerOrUpdateStudent(
        firstName: String,
        lastName: String,
        className: String,
        onSuccess: (Student) -> Unit = {}
    ) {
        val cleanFirst = firstName.trim()
        val cleanLast = lastName.trim()
        val cleanClass = className.trim()
        if (cleanFirst.isEmpty() || cleanLast.isEmpty() || cleanClass.isEmpty()) {
            _feedbackBanner.value = false to "يرجى ملء جميع الحقول (الاسم، اللقب، القسم)"
            return
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            _feedbackBanner.value = null
            val result = repository.registerOrUpdateStudent(cleanFirst, cleanLast, cleanClass)
            _isSubmitting.value = false
            result.onSuccess { student ->
                _feedbackBanner.value = true to "تم حفظ بيانات التلميذ في قاعدة البيانات السحابية بنجاح"
                onSuccess(student)
            }.onFailure { err ->
                _feedbackBanner.value = false to friendlyFirestoreMessage(
                    err,
                    err.localizedMessage ?: "تعذر تسجيل التلميذ"
                )
            }
        }
    }

    fun verifyStudentLogin(
        firstNameInput: String,
        accessCodeInput: String,
        currentStudent: Student?
    ) {
        val first = firstNameInput.trim()
        val code = accessCodeInput.trim()
        if (currentStudent == null) {
            _feedbackBanner.value = false to "لا يوجد ملف تلميذ مسجل لهذا الحساب بعد، يرجى التسجيل أولاً"
            return
        }
        if (first.equals(currentStudent.firstName, ignoreCase = true) &&
            code.equals(currentStudent.accessCode, ignoreCase = true)
        ) {
            _feedbackBanner.value = null
            _currentRoute.value = AppRoute.StudentWorkspace
        } else {
            _feedbackBanner.value = false to "الاسم أو رمز التلميذ غير صحيح"
        }
    }

    fun processSelectedImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            _isProcessingImage.value = true
            _feedbackBanner.value = null
            val result = ImageProcessor.compressUriToBase64(context, uri)
            _isProcessingImage.value = false
            result.onSuccess { base64 ->
                _previewImageBase64.value = base64
            }.onFailure { err ->
                _feedbackBanner.value = false to (err.localizedMessage ?: "تعذر معالجة الصورة المختارة")
            }
        }
    }

    fun clearPreviewImage() {
        _previewImageBase64.value = null
    }

    fun uploadDrawing(student: Student?, title: String) {
        if (student == null) {
            _feedbackBanner.value = false to "يرجى تسجيل ملف التلميذ أولاً"
            return
        }
        val image = _previewImageBase64.value
        if (image.isNullOrBlank()) {
            _feedbackBanner.value = false to "الرجاء اختيار صورة أو التقاطها بالكاميرا أولاً"
            return
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            _feedbackBanner.value = null
            val result = repository.uploadDrawing(student, title, image)
            _isSubmitting.value = false
            result.onSuccess {
                _previewImageBase64.value = null
                _feedbackBanner.value = true to "تم إرسال الرسم إلى الأستاذ وحفظه سحابياً!"
            }.onFailure { err ->
                _feedbackBanner.value = false to friendlyFirestoreMessage(
                    err,
                    err.localizedMessage ?: "فشل إرسال الرسم"
                )
            }
        }
    }

    fun deletePendingDrawing(drawing: Drawing) {
        if (drawing.drawingStatus != DrawingStatus.PENDING) {
            _feedbackBanner.value = false to "لا يمكن حذف رسم تم تصحيحه من قبل الأستاذ"
            return
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deletePendingDrawing(drawing.id)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackBanner.value = true to "تم حذف الرسم بنجاح"
            }.onFailure { err ->
                _feedbackBanner.value = false to friendlyFirestoreMessage(
                    err,
                    "تعذر حذف الرسم"
                )
            }
        }
    }

    fun enterTeacherDashboard(passwordInput: String) {
        if (passwordInput.trim() != TEACHER_PORTAL_PASSCODE) {
            _feedbackBanner.value = false to "كلمة مرور الأستاذ غير صحيحة (الافتراضية: admin2025)"
            return
        }
        viewModelScope.launch {
            _isTeacherChecking.value = true
            _feedbackBanner.value = null
            val authorized = repository.checkIsTeacherAuthorized()
            _isTeacherChecking.value = false
            if (authorized) {
                _teacherSessionActive.value = true
                _currentRoute.value = AppRoute.TeacherDashboard
            } else {
                _teacherSessionActive.value = false
                _feedbackBanner.value = false to
                    "حسابك (${userEmail ?: currentUserId}) غير مصرح له كأستاذ في قواعد الأمان السحابية. سجّل الدخول بحساب الأستاذ المصرح (${DrawingRepository.BOOTSTRAP_TEACHER_EMAIL}) أو أضف معرّفك ($currentUserId) في مجموعة admins."
            }
        }
    }

    fun lockTeacherSession() {
        _teacherSessionActive.value = false
        _currentRoute.value = AppRoute.Home
    }

    fun gradeDrawing(drawingId: String, grade: Int, comment: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            _feedbackBanner.value = null
            val result = repository.gradeDrawing(drawingId, grade, comment)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackBanner.value = true to "تم حفظ التقييم والعلامة في السحابة بنجاح"
            }.onFailure { err ->
                _feedbackBanner.value = false to friendlyFirestoreMessage(
                    err,
                    err.localizedMessage ?: "تعذر حفظ التقييم"
                )
            }
        }
    }

    private fun unwrapFirestoreErrorOrThrowCancellation(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "DrawingVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val TEACHER_PORTAL_PASSCODE = "admin2025"
    }
}
