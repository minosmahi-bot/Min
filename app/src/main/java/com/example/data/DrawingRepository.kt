package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class DrawingRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google قبل الوصول إلى قاعدة البيانات.")
    }

    fun observeStudentProfile(userId: String): Flow<Student?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "students/$userId"
        emitAll(
            db.collection("students").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            Student::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeStudentDrawings(userId: String): Flow<List<Drawing>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "drawings"
        emitAll(
            db.collection("drawings")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Drawing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeAllStudentsForTeacher(currentUserId: String): Flow<List<Student>> = flow {
        require(currentUserId.isNotBlank()) { "User ID must not be blank" }
        val path = "students"
        emitAll(
            db.collection("students")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Student::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.fullName }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, currentUserId)
                    throw error
                }
        )
    }

    fun observeAllDrawingsForTeacher(currentUserId: String): Flow<List<Drawing>> = flow {
        require(currentUserId.isNotBlank()) { "User ID must not be blank" }
        val path = "drawings"
        emitAll(
            db.collection("drawings")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Drawing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, currentUserId)
                    throw error
                }
        )
    }

    suspend fun checkIsTeacherAuthorized(): Boolean {
        val user = auth.currentUser ?: return false
        if (user.email.equals(BOOTSTRAP_TEACHER_EMAIL, ignoreCase = true) && user.isEmailVerified) {
            return true
        }
        return try {
            val doc = db.collection("admins").document(user.uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "admins/${user.uid}")
            false
        }
    }

    suspend fun registerOrUpdateStudent(
        firstName: String,
        lastName: String,
        className: String
    ): Result<Student> {
        val uid = auth.currentUser?.uid
        val docPath = "students/${uid ?: "unauthenticated"}"
        return try {
            val verifiedUid = requireUserId()
            val cleanFirst = firstName.trim()
            val cleanLast = lastName.trim()
            val cleanClass = className.trim()
            require(cleanFirst.length in 1..50) { "الاسم يجب أن يكون بين 1 و 50 حرفاً" }
            require(cleanLast.length in 1..50) { "اللقب يجب أن يكون بين 1 و 50 حرفاً" }
            require(cleanClass.length in 1..20) { "اسم القسم يجب أن يكون بين 1 و 20 حرفاً" }

            val docRef = db.collection("students").document(verifiedUid)
            val existingSnapshot = docRef.get().await()
            if (existingSnapshot.exists()) {
                docRef.update(
                    mapOf(
                        "firstName" to cleanFirst,
                        "lastName" to cleanLast,
                        "className" to cleanClass,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                val existingStudent = existingSnapshot.toObject(
                    Student::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(
                    (existingStudent ?: Student(id = verifiedUid, userId = verifiedUid)).copy(
                        firstName = cleanFirst,
                        lastName = cleanLast,
                        className = cleanClass
                    )
                )
            } else {
                val accessCode = generateStudentCode(cleanFirst, cleanLast)
                val payload = mapOf(
                    "userId" to verifiedUid,
                    "firstName" to cleanFirst,
                    "lastName" to cleanLast,
                    "className" to cleanClass,
                    "accessCode" to accessCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(
                    Student(
                        id = verifiedUid,
                        userId = verifiedUid,
                        firstName = cleanFirst,
                        lastName = cleanLast,
                        className = cleanClass,
                        accessCode = accessCode
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val op = if (uid == null) OperationType.WRITE else OperationType.WRITE
            handleFirestoreError(e, op, docPath)
            Result.failure(e)
        }
    }

    suspend fun uploadDrawing(
        student: Student,
        title: String,
        imageBase64: String
    ): Result<Unit> {
        var docPath = "drawings"
        return try {
            val uid = requireUserId()
            check(uid == student.userId) { "بيانات التلميذ لا تطابق الحساب المسجل" }
            val cleanTitle = title.trim().ifBlank { "رسم جديد" }.take(80)
            val cleanStudentName = student.fullName.trim().take(100)
            val cleanClassName = student.className.trim().take(20)
            require(cleanStudentName.length in 1..100) { "اسم التلميذ غير صالح" }
            require(cleanClassName.length in 1..20) { "القسم غير صالح" }
            require(imageBase64.length in 10..450_000) { "حجم الصورة غير مناسب للتخزين السحابي" }

            val docRef = db.collection("drawings").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "studentName" to cleanStudentName,
                "className" to cleanClassName,
                "title" to cleanTitle,
                "imageBase64" to imageBase64,
                "status" to DrawingStatus.PENDING.rawValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePendingDrawing(drawingId: String): Result<Unit> {
        val docPath = "drawings/$drawingId"
        return try {
            requireUserId()
            require(drawingId.isNotBlank()) { "معرف الرسم غير صالح" }
            db.collection("drawings").document(drawingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun gradeDrawing(
        drawingId: String,
        grade: Int,
        comment: String
    ): Result<Unit> {
        val docPath = "drawings/$drawingId"
        return try {
            val uid = requireUserId()
            require(drawingId.isNotBlank()) { "معرف الرسم غير صالح" }
            require(grade in 0..20) { "يجب أن تكون العلامة بين 0 و 20" }
            val trimmedComment = comment.trim()
            require(trimmedComment.length <= 300) { "يجب ألا يتجاوز التعليق 300 حرف" }

            val graderLabel = auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: uid
            val updates = mutableMapOf<String, Any>(
                "status" to DrawingStatus.GRADED.rawValue,
                "grade" to grade.toLong(),
                "gradedBy" to graderLabel.take(128),
                "gradedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (trimmedComment.isNotEmpty()) {
                updates["teacherComment"] = trimmedComment
            } else {
                updates["teacherComment"] = FieldValue.delete()
            }

            db.collection("drawings").document(drawingId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    private fun generateStudentCode(firstName: String, lastName: String): String {
        val prefix = firstName.filter { it.isLetterOrDigit() }.take(3).uppercase().ifEmpty { "ST" }
        val suffix = lastName.filter { it.isLetterOrDigit() }.take(2).uppercase().ifEmpty { "ED" }
        val digits = Random.nextInt(1000, 9999)
        return "$prefix$digits$suffix".take(20)
    }

    companion object {
        const val BOOTSTRAP_TEACHER_EMAIL = "aminoreus90@gmail.com"
    }
}
