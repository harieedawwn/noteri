package vn.noteri.core.data.settings

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.model.Paper
import vn.noteri.core.model.PaperDensity
import vn.noteri.core.model.PaperSize
import vn.noteri.core.model.PaperStyle

private val Context.libStore by preferencesDataStore("library")

/** Library view options + the paper a new page starts with (the last one used). */
class LibraryPrefs(private val context: Context) {
    /** Last known values, so the first frame already uses the user's columns and order instead of the defaults. */
    @Volatile var columnsNow = DEFAULT_COLUMNS; private set
    @Volatile var sortNow = SortMode.RECENT_EDIT; private set
    @Volatile var foldedNow: Set<String> = emptySet(); private set
    @Volatile var listNow = false; private set
    @Volatile var paperNow = Paper(); private set
    suspend fun warm() { columnsNow = columns.first(); sortNow = sort.first(); foldedNow = folded.first(); listNow = list.first(); paperNow = paper.first() }

    val paper: Flow<Paper> = context.libStore.data.map { p ->
        Paper(
            PaperStyle.entries.firstOrNull { it.name == p[STYLE] } ?: PaperStyle.BLANK,
            // Before "Nối trang" existed, endless paper was the only way to keep writing: that choice becomes joined pages, once.
            (PaperSize.entries.firstOrNull { it.name == p[SIZE] } ?: PaperSize.A4).let { if (it == PaperSize.INFINITE && p[LONG_CHOSEN] != true) PaperSize.A4 else it },
            p[COLOR] ?: 0,
            PaperDensity.entries.getOrElse(p[DENSITY] ?: 1) { PaperDensity.NORMAL },
        )
    }
    val sort: Flow<SortMode> = context.libStore.data.map { p ->
        SortMode.entries.firstOrNull { it.name == p[SORT] } ?: SortMode.RECENT_EDIT
    }
    val columns: Flow<Int> = context.libStore.data.map { (it[COLUMNS] ?: DEFAULT_COLUMNS).coerceIn(2, 3) }

    /** Library sections folded away ([vn.noteri.feature.library.LibrarySection.key]) and notes as a list instead of a grid. */
    val folded: Flow<Set<String>> = context.libStore.data.map { it[FOLDED] ?: emptySet() }
    val list: Flow<Boolean> = context.libStore.data.map { it[LIST] ?: false }
    suspend fun toggleFold(key: String) = context.libStore.edit { val s = it[FOLDED] ?: emptySet(); it[FOLDED] = if (key in s) s - key else s + key }
    suspend fun setList(v: Boolean) = context.libStore.edit { it[LIST] = v }

    suspend fun setPaper(v: Paper) = context.libStore.edit {
        paperNow = v
        it[STYLE] = v.style.name; it[SIZE] = v.size.name; it[COLOR] = v.colorIndex; it[DENSITY] = v.density.ordinal
        it[LONG_CHOSEN] = v.size == PaperSize.INFINITE
    }
    suspend fun setSort(v: SortMode) = context.libStore.edit { it[SORT] = v.name }
    suspend fun setColumns(v: Int) = context.libStore.edit { it[COLUMNS] = v.coerceIn(2, 3) }

    private companion object {
        const val DEFAULT_COLUMNS = 2
        val STYLE = stringPreferencesKey("paper_style")
        val SIZE = stringPreferencesKey("paper_size")
        val COLOR = intPreferencesKey("paper_color")
        val LONG_CHOSEN = androidx.datastore.preferences.core.booleanPreferencesKey("paper_long_chosen")
        val DENSITY = intPreferencesKey("paper_density")
        val SORT = stringPreferencesKey("sort")
        val COLUMNS = intPreferencesKey("columns")
        val FOLDED = androidx.datastore.preferences.core.stringSetPreferencesKey("folded_sections")
        val LIST = androidx.datastore.preferences.core.booleanPreferencesKey("notes_as_list")
    }
}
