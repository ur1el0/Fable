package com.example.fable.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.fable.domain.model.HighlightColor
import com.example.fable.domain.model.StoryAnnotation

@Entity(
    tableName = "annotations",
    indices = [
        Index(value = ["ownerId", "storyId", "chapterNumber"]),
        Index(value = ["storyId"])
    ]
)
data class AnnotationEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val storyId: String,
    val chapterNumber: Int,
    val paragraphIndex: Int,
    val selectedText: String,
    val note: String,
    val color: String,
    val createdAtUtc: String,
    val updatedAtUtc: String
)

fun AnnotationEntity.toDomain() = StoryAnnotation(
    id = id,
    ownerId = ownerId,
    storyId = storyId,
    chapterNumber = chapterNumber,
    paragraphIndex = paragraphIndex,
    selectedText = selectedText,
    note = note,
    color = HighlightColor.fromWireValue(color),
    createdAtUtc = createdAtUtc,
    updatedAtUtc = updatedAtUtc
)

fun StoryAnnotation.toEntity() = AnnotationEntity(
    id = id,
    ownerId = ownerId,
    storyId = storyId,
    chapterNumber = chapterNumber,
    paragraphIndex = paragraphIndex,
    selectedText = selectedText,
    note = note,
    color = color.name,
    createdAtUtc = createdAtUtc,
    updatedAtUtc = updatedAtUtc
)
