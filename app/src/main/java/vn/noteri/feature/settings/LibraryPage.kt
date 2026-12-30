package vn.noteri.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.library.SortMode
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.model.PaperSize
import vn.noteri.feature.library.PageModePicker
import vn.noteri.feature.library.PaperPicker
import vn.noteri.feature.library.paperName

/** "Thư viện": what the first screen shows, how the app opens, and the paper a new page starts with. */
@Composable
fun LibraryPage(m: SettingsModel, a: SettingsActions) {
    val p = m.prefs
    ChoiceCard(stringResource(R.string.settings_view), id = SettingsId.VIEW) {
        Segmented(listOf(false to stringResource(R.string.settings_view_grid), true to stringResource(R.string.settings_view_list)), m.list, a.setList)
    }
    if (!m.list) ChoiceCard(stringResource(R.string.settings_columns), id = SettingsId.COLUMNS) { Segmented(listOf(2 to "2", 3 to "3"), m.columns, a.setColumns) }
    ChoiceCard(stringResource(R.string.settings_sort), id = SettingsId.SORT) {
        Segmented(listOf(
            SortMode.RECENT_EDIT to stringResource(R.string.sort_recent_edit),
            SortMode.RECENT_CREATE to stringResource(R.string.sort_created),
            SortMode.NAME to stringResource(R.string.sort_name),
        ), m.sort, a.setSort)
    }
    SettingsGroup {
        ToggleRow(stringResource(R.string.settings_show_recent), p.showRecent, a.setShowRecent, last = false,
            description = stringResource(R.string.settings_show_recent_desc), id = SettingsId.RECENT)
        ToggleRow(stringResource(R.string.settings_folder_pages), p.folderPages, a.setFolderPages, last = true, id = SettingsId.FOLDER_PAGES)
    }
    var paper by rememberSaveable { mutableStateOf(false) }
    SettingsGroup {
        SettingsRow(NoteriIcons.File, stringResource(R.string.settings_paper), value = paperName(m.paper), onClick = { paper = !paper }, last = true, id = SettingsId.PAPER)
    }
    if (paper) ChoiceCard(stringResource(R.string.settings_paper)) { PaperPicker(m.paper, a.setPaper, showSize = true) }
    ChoiceCard(stringResource(R.string.settings_page_flow), id = SettingsId.PAGE_FLOW) {
        val long = m.paper.size == PaperSize.INFINITE
        PageModePicker(long, { if (it != long) a.setPaper(m.paper.withPages(it)) })
    }
    ChoiceCard(stringResource(R.string.settings_start), id = SettingsId.START) {
        Segmented(listOf(
            0 to stringResource(R.string.tab_library), 1 to stringResource(R.string.tab_today), 2 to stringResource(R.string.settings_start_last),
        ), p.startOn, a.setStartOn)
    }
    SettingsGroup {
        ToggleRow(stringResource(R.string.settings_intro), p.intro, a.setIntro, last = true, description = stringResource(R.string.settings_intro_desc), id = SettingsId.INTRO)
    }
}
