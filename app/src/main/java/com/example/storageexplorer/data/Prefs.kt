package com.example.storageexplorer.data

import android.content.Context

/** Tiny SharedPreferences wrapper for user settings. */
class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var showHidden: Boolean
        get() = sp.getBoolean("showHidden", false)
        set(v) { sp.edit().putBoolean("showHidden", v).apply() }

    /** 0 = follow system, 1 = light, 2 = dark */
    var themeMode: Int
        get() = sp.getInt("themeMode", 0)
        set(v) { sp.edit().putInt("themeMode", v).apply() }

    var sortKey: SortKey
        get() = runCatching { SortKey.valueOf(sp.getString("sortKey", "NAME") ?: "NAME") }
            .getOrDefault(SortKey.NAME)
        set(v) { sp.edit().putString("sortKey", v.name).apply() }

    var sortAsc: Boolean
        get() = sp.getBoolean("sortAsc", true)
        set(v) { sp.edit().putBoolean("sortAsc", v).apply() }
}
