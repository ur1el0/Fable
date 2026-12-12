package com.example.fable.domain.repository

import com.example.fable.domain.model.WriterDraft

interface WriterDraftRepository {
    fun read(): WriterDraft
    fun save(draft: WriterDraft)
    fun clear()
}
