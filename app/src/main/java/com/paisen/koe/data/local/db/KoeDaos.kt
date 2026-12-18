package com.paisen.koe.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DictationDao {
    @Query("SELECT * FROM dictations ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<DictationEntity>>

    @Query("SELECT * FROM dictations ORDER BY createdAtEpochMs DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<DictationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: DictationEntity): Long

    @Update
    suspend fun update(entity: DictationEntity)

    @Query("DELETE FROM dictations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM dictations")
    suspend fun clearAll()
}

@Dao
interface DictEntryDao {
    @Query("SELECT * FROM dictionary ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<DictEntryEntity>>

    @Query("SELECT * FROM dictionary ORDER BY createdAtEpochMs DESC")
    suspend fun getAll(): List<DictEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DictEntryEntity): Long

    @Query("DELETE FROM dictionary WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface SnippetDao {
    @Query("SELECT * FROM snippets ORDER BY createdAtEpochMs DESC")
    fun observeAll(): Flow<List<SnippetEntity>>

    @Query("SELECT * FROM snippets ORDER BY createdAtEpochMs DESC")
    suspend fun getAll(): List<SnippetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SnippetEntity): Long

    @Query("DELETE FROM snippets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface StylePresetDao {
    @Query("SELECT * FROM styles ORDER BY isBuiltIn DESC, name ASC")
    fun observeAll(): Flow<List<StylePresetEntity>>

    @Query("SELECT * FROM styles ORDER BY isBuiltIn DESC, name ASC")
    suspend fun getAll(): List<StylePresetEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entities: List<StylePresetEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: StylePresetEntity)

    @Query("DELETE FROM styles WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustomById(id: String)
}

@Dao
interface AppMappingDao {
    @Query("SELECT * FROM app_style_mappings ORDER BY appLabel ASC")
    fun observeAll(): Flow<List<AppStyleMappingEntity>>

    @Query("SELECT * FROM app_style_mappings ORDER BY appLabel ASC")
    suspend fun getAll(): List<AppStyleMappingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AppStyleMappingEntity)

    @Query("DELETE FROM app_style_mappings WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}
