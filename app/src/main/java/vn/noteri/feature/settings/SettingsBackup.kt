package vn.noteri.feature.settings

/** Settings that travel inside a backup (look, behaviour, reminders). Update/snooze state and device-bound uris stay out. */
suspend fun AppSettings.backupMap(): Map<String, String> = current().let {
    mapOf(
        "theme" to it.theme.name, "dim" to it.dim.toString(), "palette" to it.palette.toString(),
        "hue" to it.hue.toString(), "strength" to it.strength.toString(),
        "accent" to it.accentIndex.toString(), "customAccent" to it.customAccent.toString(),
        "reduceEffects" to it.reduceEffects.toString(), "keepScreenOn" to it.keepScreenOn.toString(),
        "noteTypingFirst" to it.noteTypingFirst.toString(), "showRecent" to it.showRecent.toString(),
        "weekStartsMonday" to it.weekStartsMonday.toString(), "defaultReminderMin" to it.defaultReminderMin.toString(),
        "uiSounds" to it.uiSounds.toString(), "muteInSilent" to it.muteInSilent.toString(),
        "smartReminders" to it.smartReminders.toString(),
    )
}

/** Reads [backupMap] back. Unknown or malformed values are skipped, so older backups (theme + reduceEffects only) still load. */
suspend fun AppSettings.restoreMap(m: Map<String, String>) {
    m["theme"]?.let { n -> ThemeMode.entries.firstOrNull { it.name == n }?.let { setTheme(it) } }
    m["dim"]?.toBooleanStrictOrNull()?.let { d ->
        val t = current().theme
        setMode(when (t) { ThemeMode.System -> AppMode.System; ThemeMode.Light -> AppMode.Light; ThemeMode.Dark -> if (d) AppMode.Dim else AppMode.Dark })
    }
    val palette = m["palette"]?.toIntOrNull()
    val hue = m["hue"]?.toFloatOrNull(); val strength = m["strength"]?.toFloatOrNull()
    if (palette == 12 && hue != null && strength != null) setHue(hue, strength) else palette?.let { setPalette(it) }
    m["accent"]?.toIntOrNull()?.let { setAccent(it.coerceIn(0, 6), m["customAccent"]?.toIntOrNull() ?: 0) }
    m["reduceEffects"]?.toBooleanStrictOrNull()?.let { setReduceEffects(it) }
    m["keepScreenOn"]?.toBooleanStrictOrNull()?.let { setKeepScreenOn(it) }
    m["noteTypingFirst"]?.toBooleanStrictOrNull()?.let { setNoteTypingFirst(it) }
    m["showRecent"]?.toBooleanStrictOrNull()?.let { setShowRecent(it) }
    m["weekStartsMonday"]?.toBooleanStrictOrNull()?.let { setWeekStartsMonday(it) }
    m["defaultReminderMin"]?.toIntOrNull()?.let { setDefaultReminderMin(it.coerceIn(0, 24 * 60)) }
    m["uiSounds"]?.toBooleanStrictOrNull()?.let { setUiSounds(it) }
    m["muteInSilent"]?.toBooleanStrictOrNull()?.let { setMuteInSilent(it) }
    m["smartReminders"]?.toBooleanStrictOrNull()?.let { setSmartReminders(it) }
}
