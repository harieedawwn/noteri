package vn.noteri.core.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** v3 → v4 (P11): folder icon and paper line density. Additive, existing rows keep today's look. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `folders` ADD COLUMN `icon` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `docs` ADD COLUMN `paperDensity` INTEGER NOT NULL DEFAULT 1")
    }
}
