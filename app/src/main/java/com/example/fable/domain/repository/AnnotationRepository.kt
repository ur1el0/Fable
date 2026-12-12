package com.example.fable.domain.repository

import com.example.fable.domain.model.StoryAnnotation
import kotlinx.coroutines.flow.Flow

interface AnnotationRepository {
    fun observeForStory(ownerId: String, storyId: String): Flow<List<StoryAnnotation>>
    suspend fun upsert(annotation: StoryAnnotation)
    suspend fun delete(ownerId: String, annotationId: String)
    suspend fun deleteAllForOwner(ownerId: String) = Unit
}
