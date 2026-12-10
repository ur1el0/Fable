package com.example.fable.data.repository

import com.example.fable.data.local.AnnotationDao
import com.example.fable.data.local.toDomain
import com.example.fable.data.local.toEntity
import com.example.fable.domain.model.StoryAnnotation
import com.example.fable.domain.repository.AnnotationRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomAnnotationRepository(
    private val dao: AnnotationDao
) : AnnotationRepository {
    override fun observeForStory(ownerId: String, storyId: String): Flow<List<StoryAnnotation>> =
        dao.observeForStory(ownerId, storyId).map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun upsert(annotation: StoryAnnotation) {
        dao.upsert(annotation.toEntity())
    }

    override suspend fun delete(ownerId: String, annotationId: String) {
        dao.delete(ownerId, annotationId)
    }

    override suspend fun deleteAllForOwner(ownerId: String) {
        dao.deleteAllForOwner(ownerId)
    }
}
