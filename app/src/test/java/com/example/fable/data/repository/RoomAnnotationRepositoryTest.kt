package com.example.fable.data.repository

import com.example.fable.data.local.AnnotationDao
import com.example.fable.data.local.AnnotationEntity
import com.example.fable.domain.model.HighlightColor
import com.example.fable.domain.model.StoryAnnotation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomAnnotationRepositoryTest {
    @Test
    fun scopesAnnotationsByOwnerAndSupportsUpsertUpdateAndDelete() = runTest {
        val dao = InMemoryAnnotationDao()
        val repo = RoomAnnotationRepository(dao)

        val guestAnnot = StoryAnnotation(
            id = "a1",
            ownerId = "guest",
            storyId = "story-1",
            chapterNumber = 1,
            paragraphIndex = 2,
            selectedText = "Dawn broke over the quiet sea.",
            note = "Opening image",
            color = HighlightColor.TERRACOTTA,
            createdAtUtc = "2026-01-01T00:00:00Z",
            updatedAtUtc = "2026-01-01T00:00:00Z"
        )
        val userAnnot = guestAnnot.copy(id = "a2", ownerId = "user-42", color = HighlightColor.SAGE)

        repo.upsert(guestAnnot)
        repo.upsert(userAnnot)

        assertEquals(listOf(guestAnnot), repo.observeForStory("guest", "story-1").first())
        assertEquals(listOf(userAnnot), repo.observeForStory("user-42", "story-1").first())

        val updated = guestAnnot.copy(note = "Revised note", color = HighlightColor.SKY)
        repo.upsert(updated)
        assertEquals("Revised note", repo.observeForStory("guest", "story-1").first().single().note)

        // Cross-owner delete must not affect guest's annotation
        repo.delete("user-42", "a1")
        assertEquals(1, repo.observeForStory("guest", "story-1").first().size)

        repo.delete("guest", "a1")
        assertTrue(repo.observeForStory("guest", "story-1").first().isEmpty())
    }

    private class InMemoryAnnotationDao : AnnotationDao {
        private val state = MutableStateFlow<Map<String, AnnotationEntity>>(emptyMap())

        override fun observeForStory(ownerId: String, storyId: String): Flow<List<AnnotationEntity>> =
            state.map { map ->
                map.values
                    .filter { it.ownerId == ownerId && it.storyId == storyId }
                    .sortedWith(compareBy({ it.chapterNumber }, { it.paragraphIndex }, { it.createdAtUtc }))
            }

        override suspend fun upsert(annotation: AnnotationEntity) {
            state.value = state.value.toMutableMap().apply { put(annotation.id, annotation) }
        }

        override suspend fun delete(ownerId: String, annotationId: String) {
            state.value = state.value.toMutableMap().apply {
                val existing = get(annotationId)
                if (existing?.ownerId == ownerId) remove(annotationId)
            }
        }

        override suspend fun deleteAllForOwner(ownerId: String) {
            state.value = state.value.filterValues { it.ownerId != ownerId }
        }
    }
}
