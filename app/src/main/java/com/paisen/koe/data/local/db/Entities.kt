package com.paisen.koe.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset

@Entity(tableName = "dictations")
data class DictationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val rawText: String,
    val cleanedText: String,
    val finalText: String,
    val appPackage: String?,
    val appLabel: String?,
    val styleId: String,
    val styleName: String,
    val sttMs: Long,
    val llmMs: Long,
    val wordCount: Int,
    val isCommandMode: Boolean,
    val createdAtEpochMs: Long,
) {
    fun toDomain(): DictationEntry = DictationEntry(
        id = id,
        rawText = rawText,
        cleanedText = cleanedText,
        finalText = finalText,
        appPackage = appPackage,
        appLabel = appLabel,
        styleId = styleId,
        styleName = styleName,
        sttMs = sttMs,
        llmMs = llmMs,
        wordCount = wordCount,
        isCommandMode = isCommandMode,
        createdAtEpochMs = createdAtEpochMs,
    )

    companion object {
        fun fromDomain(entry: DictationEntry): DictationEntity = DictationEntity(
            id = entry.id,
            rawText = entry.rawText,
            cleanedText = entry.cleanedText,
            finalText = entry.finalText,
            appPackage = entry.appPackage,
            appLabel = entry.appLabel,
            styleId = entry.styleId,
            styleName = entry.styleName,
            sttMs = entry.sttMs,
            llmMs = entry.llmMs,
            wordCount = entry.wordCount,
            isCommandMode = entry.isCommandMode,
            createdAtEpochMs = entry.createdAtEpochMs,
        )
    }
}

@Entity(tableName = "dictionary")
data class DictEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val spoken: String,
    val replacement: String,
    val createdAtEpochMs: Long,
) {
    fun toDomain(): DictEntry = DictEntry(id, spoken, replacement, createdAtEpochMs)
}

@Entity(tableName = "snippets")
data class SnippetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trigger: String,
    val expansion: String,
    val createdAtEpochMs: Long,
) {
    fun toDomain(): Snippet = Snippet(id, trigger, expansion, createdAtEpochMs)
}

@Entity(tableName = "styles")
data class StylePresetEntity(
    @PrimaryKey val id: String,
    val name: String,
    val instructions: String,
    val isBuiltIn: Boolean,
    val isEditable: Boolean,
) {
    fun toDomain(): StylePreset = StylePreset(id, name, instructions, isBuiltIn, isEditable)

    companion object {
        fun fromDomain(style: StylePreset): StylePresetEntity = StylePresetEntity(
            id = style.id,
            name = style.name,
            instructions = style.instructions,
            isBuiltIn = style.isBuiltIn,
            isEditable = style.isEditable,
        )
    }
}

@Entity(tableName = "app_style_mappings")
data class AppStyleMappingEntity(
    @PrimaryKey val packageName: String,
    val appLabel: String,
    val styleId: String,
) {
    fun toDomain(): AppStyleMapping = AppStyleMapping(packageName, appLabel, styleId)
}
