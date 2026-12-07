package com.example.fable.data.local

import android.content.Context
import com.example.fable.domain.model.WriterDraft
import com.example.fable.domain.repository.WriterDraftRepository

class SharedPreferencesWriterDraftRepository(context: Context) : WriterDraftRepository {
    private val preferences = context.getSharedPreferences(PREFERENCES_FILE, Context.MODE_PRIVATE)

    override fun read(): WriterDraft = WriterDraft(
        title = preferences.getString(KEY_TITLE, "").orEmpty(),
        genre = preferences.getString(KEY_GENRE, "").orEmpty(),
        chapter = preferences.getString(KEY_CHAPTER, "").orEmpty(),
        synopsis = preferences.getString(KEY_SYNOPSIS, "").orEmpty(),
        content = preferences.getString(KEY_CONTENT, "").orEmpty()
    )

    override fun save(draft: WriterDraft) {
        preferences.edit()
            .putString(KEY_TITLE, draft.title)
            .putString(KEY_GENRE, draft.genre)
            .putString(KEY_CHAPTER, draft.chapter)
            .putString(KEY_SYNOPSIS, draft.synopsis)
            .putString(KEY_CONTENT, draft.content)
            .apply()
    }

    override fun clear() {
        preferences.edit()
            .remove(KEY_TITLE)
            .remove(KEY_GENRE)
            .remove(KEY_CHAPTER)
            .remove(KEY_SYNOPSIS)
            .remove(KEY_CONTENT)
            .apply()
    }

    private companion object {
        const val PREFERENCES_FILE = "fable_writer_draft"
        const val KEY_TITLE = "title"
        const val KEY_GENRE = "genre"
        const val KEY_CHAPTER = "chapter"
        const val KEY_SYNOPSIS = "synopsis"
        const val KEY_CONTENT = "content"
    }
}
