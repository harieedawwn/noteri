package vn.noteri.core.data.settings

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import vn.noteri.core.model.PenGrips
import vn.noteri.core.model.PenOffset

/** One offset per input type (before P38) → grip 1 of the rotation in use at the first start. The old keys stay. */
internal class GripMigration(private val context: Context) : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = TYPES.any { currentData[old(it)] != null && currentData[key(it)] == null }

    override suspend fun migrate(currentData: Preferences): Preferences = currentData.toMutablePreferences().also { p ->
        for (stylus in TYPES) {
            if (p[key(stylus)] != null) continue
            val v = p[old(stylus)]?.split(',')?.mapNotNull { it.toFloatOrNull() }?.toFloatArray() ?: continue
            val o = PenOffset.fromFloats(v, p[booleanPreferencesKey("${old(stylus).name}_on")] ?: false)
            if (!o.isIdentity) p[key(stylus)] = PenGrips().with(DisplayRotation.now(context), o).encode()
        }
    }

    override suspend fun cleanUp() = Unit

    companion object {
        private val TYPES = listOf(true, false)
        private fun old(stylus: Boolean) = stringPreferencesKey(if (stylus) "pen_offset_stylus" else "pen_offset_finger")
        fun key(stylus: Boolean) = stringPreferencesKey(if (stylus) "pen_grips_stylus" else "pen_grips_finger")
    }
}
