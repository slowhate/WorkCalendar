package com.slowhate.workcalendar.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class LocalDateConverter {
    @TypeConverter fun fromLocalDate(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun toLocalDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }
}

// График: действует со startDate и до старта следующего графика
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val workDays: Int,        // рабочих дней подряд
    val restDays: Int,        // выходных подряд
    val isWeekly: Boolean,    // true — привязка к дню недели (5/2), false — цикл от даты старта
    val startDate: LocalDate, // с какой даты действует
    val useTime: Boolean,
    val workStart: String,    // "09:00"
    val workEnd: String       // "18:00"
)

// Ручные отметки: отпуск и отработка. Сильнее графика и праздников
@Entity(tableName = "day_overrides")
data class DayOverrideEntity(
    @PrimaryKey val date: LocalDate,
    val status: String // "VACATION" | "EXTRA_WORK"
)

// Свои праздники и переносы (фиксированные — кодом в domain)
@Entity(tableName = "holidays")
data class HolidayEntity(
    @PrimaryKey val date: LocalDate,
    val name: String
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val date: LocalDate,
    val text: String
)

@Entity(tableName = "settings")
data class SettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY startDate ASC")
    fun observeAll(): Flow<List<ScheduleEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(schedule: ScheduleEntity): Long
    @Delete
    suspend fun delete(schedule: ScheduleEntity)
    @Update
    suspend fun update(schedule: ScheduleEntity)
    @Query("DELETE FROM schedules")
    suspend fun deleteAll()
}

@Dao
interface DayOverrideDao {
    @Query("SELECT * FROM day_overrides")
    fun observeAll(): Flow<List<DayOverrideEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(override: DayOverrideEntity)
    @Query("DELETE FROM day_overrides WHERE date = :date")
    suspend fun deleteByDate(date: LocalDate)
    @Query("DELETE FROM day_overrides")
    suspend fun deleteAll()
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holidays")
    fun observeAll(): Flow<List<HolidayEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(holiday: HolidayEntity)
    @Query("DELETE FROM holidays WHERE date = :date")
    suspend fun deleteByDate(date: LocalDate)
    @Query("DELETE FROM holidays")
    suspend fun deleteAll()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes")
    fun observeAll(): Flow<List<NoteEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: NoteEntity)
    @Query("DELETE FROM notes WHERE date = :date")
    suspend fun deleteByDate(date: LocalDate)
    @Query("DELETE FROM notes")
    suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT value FROM settings WHERE `key` = :key")
    fun getSetting(key: String): Flow<String?>
    @Query("SELECT value FROM settings WHERE `key` = :key")
    suspend fun getSettingSync(key: String): String?

    @Query("SELECT * FROM settings")
    fun observeAll(): Flow<List<SettingEntity>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setSetting(setting: SettingEntity)
}

@Database(
    entities = [
        ScheduleEntity::class, DayOverrideEntity::class,
        HolidayEntity::class, NoteEntity::class, SettingEntity::class,
        EventEntity::class, ShiftTemplateEntity::class
    ],
    version = 3,
    exportSchema = false
)

@TypeConverters(LocalDateConverter::class)
abstract class WorkDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun dayOverrideDao(): DayOverrideDao
    abstract fun holidayDao(): HolidayDao
    abstract fun noteDao(): NoteDao
    abstract fun settingsDao(): SettingsDao
    abstract fun eventDao(): EventDao   // <-- здесь ей самое место
    abstract fun shiftTemplateDao(): ShiftTemplateDao

    companion object {
        @Volatile
        private var INSTANCE: WorkDatabase? = null

        fun build(context: Context): WorkDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    WorkDatabase::class.java,
                    "work_calendar.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build().also { INSTANCE = it }
            }
        }
    }
}

@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val title: String,
    val time: String? // "13:00" или null — весь день
)

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY date ASC, time ASC")
    fun observeAll(): Flow<List<EventEntity>>
    @Insert
    suspend fun insert(event: EventEntity): Long
    @Delete
    suspend fun delete(event: EventEntity)
    @Query("DELETE FROM events")
    suspend fun deleteAll()
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `events` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`date` TEXT NOT NULL, `title` TEXT NOT NULL, `time` TEXT)"
        )
    }
}

// Шаблоны смен: набор типов дней с названием, значком и временем
@Entity(tableName = "shift_templates")
data class ShiftTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val status: String,      // "WORK", "EXTRA_WORK", "VACATION", "SICK", "TRAINING"
    val name: String,
    val emoji: String,
    val allDay: Boolean,
    val startTime: String?,  // "09:00" или null — весь день
    val endTime: String?
)

@Dao
interface ShiftTemplateDao {
    @Query("SELECT * FROM shift_templates ORDER BY id ASC")
    fun observeAll(): Flow<List<ShiftTemplateEntity>>
    @Insert
    suspend fun insert(template: ShiftTemplateEntity)
    @Delete
    suspend fun delete(template: ShiftTemplateEntity)
    @Update
    suspend fun update(template: ShiftTemplateEntity)
    @Query("DELETE FROM shift_templates")
    suspend fun deleteAll()
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shift_templates` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`status` TEXT NOT NULL, `name` TEXT NOT NULL, `emoji` TEXT NOT NULL, " +
                    "`allDay` INTEGER NOT NULL, `startTime` TEXT, `endTime` TEXT)"
        )
    }
}


