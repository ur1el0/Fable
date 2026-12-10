package com.example.fable.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface AnnotationDao {
    @Query(
        "SELECT * FROM annotations WHERE ownerId = :ownerId AND storyId = :storyId " +
            "ORDER BY chapterNumber ASC, paragraphIndex ASC, createdAtUtc ASC"
    )
    fun observeForStory(ownerId: String, storyId: String): Flow<List<AnnotationEntity>>

    @Upsert
    suspend fun upsert(annotation: AnnotationEntity)

    @Query("DELETE FROM annotations WHERE ownerId = :ownerId AND id = :annotationId")
    suspend fun delete(ownerId: String, annotationId: String)

    @Query("DELETE FROM annotations WHERE ownerId = :ownerId")
    suspend fun deleteAllForOwner(ownerId: String)
}
