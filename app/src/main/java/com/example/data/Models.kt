package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class DrawingStatus(val rawValue: String) {
    PENDING("pending"),
    GRADED("graded");

    companion object {
        fun fromRaw(raw: String?): DrawingStatus {
            return entries.firstOrNull { it.rawValue == raw } ?: PENDING
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val className: String = "",
    val accessCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val fullName: String
        get() = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" ")
}

@Keep
@IgnoreExtraProperties
data class Drawing(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val className: String = "",
    val title: String = "",
    val imageBase64: String = "",
    val status: String = DrawingStatus.PENDING.rawValue,
    val grade: Long? = null,
    val teacherComment: String? = null,
    val gradedBy: String? = null,
    @ServerTimestamp val gradedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val drawingStatus: DrawingStatus
        get() = DrawingStatus.fromRaw(status)
}
