package com.slowhate.workcalendar.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject

class LocalDateConverter {
    @TypeConverter fun fromLocalDate(value: LocalDate?): String? = value?.toString()
    @TypeConverter fun toLocalDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }
}

// График: действует со startDate и до старта следующего графика.
// Время смены и перерывы берутся из шаблона (templateId)
@Entity(tableName = "schedules")
data class ScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val workDays: Int,
    val restDays: Int,
    val isWeekly: Boolean,
    val startDate: LocalDate,
    val templateId: Long? = null
)

// Ручные отметки: отпуск и отработка. Сильнее графика и праздников
@Entity(tableName = "day_overrides")
data class DayOverrideEntity(
    @PrimaryKey val date: LocalDate,
    val status: String,
    val templateId: Long? = null   // null — старые отметки или «Стереть»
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
    version = 8,
    exportSchema = false
)

@TypeConverters(LocalDateConverter::class, BreakListConverter::class)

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
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5,  MIGRATION_5_6,  MIGRATION_6_7, MIGRATION_7_8)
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
    val status: String,
    val name: String,
    val emoji: String,
    val allDay: Boolean,
    val startTime: String?,
    val endTime: String?,
    val breaks: List<BreakItem> = emptyList()
)

data class BreakItem(
    val start: String,   // "13:00"
    val minutes: Int,    // длительность в минутах
    val paid: Boolean    // true — засчитывается в рабочее время
)

class BreakListConverter {
    @TypeConverter
    fun fromBreaks(breaks: List<BreakItem>): String {
        val arr = JSONArray()
        breaks.forEach { b ->
            arr.put(
                JSONObject()
                .put("start", b.start)
                .put("minutes", b.minutes)
                .put("paid", b.paid))
        }
        return arr.toString()
    }

    @TypeConverter
    fun toBreaks(json: String?): List<BreakItem> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                BreakItem(o.getString("start"), o.optInt("minutes", 0), o.optBoolean("paid", false))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}

@Dao
interface ShiftTemplateDao {
    @Query("SELECT * FROM shift_templates ORDER BY id ASC")
    fun observeAll(): Flow<List<ShiftTemplateEntity>>
    @Insert
    suspend fun insert(template: ShiftTemplateEntity): Long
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

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `shift_templates` ADD COLUMN `breakStart` TEXT")
        db.execSQL("ALTER TABLE `shift_templates` ADD COLUMN `breakMinutes` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `shift_templates` ADD COLUMN `breakPaid` INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `shift_templates_new` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`status` TEXT NOT NULL, `name` TEXT NOT NULL, `emoji` TEXT NOT NULL, " +
                    "`allDay` INTEGER NOT NULL, `startTime` TEXT, `endTime` TEXT, " +
                    "`breaks` TEXT NOT NULL)"
        )
        val cursor = db.query(
            "SELECT id, status, name, emoji, allDay, startTime, endTime, breakStart, breakMinutes, breakPaid FROM shift_templates"
        )
        val insert = db.compileStatement(
            "INSERT INTO `shift_templates_new` (`id`, `status`, `name`, `emoji`, `allDay`, `startTime`, `endTime`, `breaks`) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?)"
        )
        while (cursor.moveToNext()) {
            // Старый одиночный перерыв превращаем в список из одного элемента
            val breaksJson = if (cursor.isNull(7)) "[]" else
                JSONArray().put(JSONObject()
                    .put("start", cursor.getString(7))
                    .put("minutes", cursor.getInt(8))
                    .put("paid", cursor.getInt(9) != 0)).toString()
            insert.bindLong(1, cursor.getLong(0))
            insert.bindString(2, cursor.getString(1))
            insert.bindString(3, cursor.getString(2))
            insert.bindString(4, cursor.getString(3))
            insert.bindLong(5, if (cursor.getInt(4) != 0) 1L else 0L)
            if (cursor.isNull(5)) insert.bindNull(6) else insert.bindString(6, cursor.getString(5))
            if (cursor.isNull(6)) insert.bindNull(7) else insert.bindString(7, cursor.getString(6))
            insert.bindString(8, breaksJson)
            insert.executeInsert()
        }
        cursor.close()
        db.execSQL("DROP TABLE `shift_templates`")
        db.execSQL("ALTER TABLE `shift_templates_new` RENAME TO `shift_templates`")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `day_overrides` ADD COLUMN `templateId` INTEGER")
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE schedules ADD COLUMN templateId INTEGER")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `schedules_new` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `workDays` INTEGER NOT NULL, `restDays` INTEGER NOT NULL, " +
                    "`isWeekly` INTEGER NOT NULL, `startDate` TEXT NOT NULL, `templateId` INTEGER)"
        )
        db.execSQL(
            "INSERT INTO `schedules_new` (id, name, workDays, restDays, isWeekly, startDate) " +
                    "SELECT id, name, workDays, restDays, isWeekly, startDate FROM `schedules`"
        )
        db.execSQL("DROP TABLE `schedules`")
        db.execSQL("ALTER TABLE `schedules_new` RENAME TO `schedules`")
    }
}



