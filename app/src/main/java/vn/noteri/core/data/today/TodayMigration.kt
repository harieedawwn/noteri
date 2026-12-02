package vn.noteri.core.data.today

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v1 → v2: Hôm nay tables (day marks, to-dos, card layout). Purely additive. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `day_marks` (`date` TEXT NOT NULL, `color` INTEGER, `note` TEXT, PRIMARY KEY(`date`))")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `todos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `date` TEXT, `time` INTEGER, " +
                "`reminderMinutes` INTEGER, `text` TEXT NOT NULL, `done` INTEGER NOT NULL, `sort` INTEGER NOT NULL)",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `today_cards` (`id` TEXT NOT NULL, `type` TEXT NOT NULL, `sort` INTEGER NOT NULL, " +
                "`text` TEXT NOT NULL, `date` TEXT, PRIMARY KEY(`id`))",
        )
    }
}

/** v2 → v3: quick note can point at a handwritten NOTE doc. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `today_cards` ADD COLUMN `docId` TEXT")
    }
}

/** v4 → v5 (P19): important days and the weekly timetable. Additive; existing rows keep their look. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `day_marks` ADD COLUMN `important` INTEGER NOT NULL DEFAULT 0")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `timetable_slots` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `weekday` INTEGER NOT NULL, " +
                "`start` INTEGER NOT NULL, `end` INTEGER NOT NULL, `subject` TEXT NOT NULL, `room` TEXT, `colorIndex` INTEGER NOT NULL)",
        )
    }
}
