/*
 * SPDX-FileCopyrightText: 2026 zenin1504
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.gamemode.ui

import android.os.Bundle
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.widget.SearchView
import androidx.preference.Preference
import com.android.settingslib.widget.SettingsBasePreferenceFragment
import com.xiaomi.settings.R
import com.xiaomi.settings.gamemode.AppEntry
import com.xiaomi.settings.gamemode.GameApps
import com.xiaomi.settings.gamemode.GameModeStore

/** Searchable list of launchable apps. Picking one adds it with game mode switched on. */
class AppPickerFragment : SettingsBasePreferenceFragment() {

    private lateinit var store: GameModeStore
    private var rows: List<Pair<AppEntry, Preference>> = emptyList()
    private var query = ""

    @Suppress("DEPRECATION")
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setHasOptionsMenu(true)
        val context = requireContext()
        store = GameModeStore(context)

        val screen = preferenceManager.createPreferenceScreen(context)
        val loading =
            Preference(context).apply {
                summary = getString(R.string.game_mode_loading_apps)
                isSelectable = false
            }
        screen.addPreference(loading)
        preferenceScreen = screen

        val appContext = context.applicationContext
        GameApps.load({ GameApps.candidates(appContext, store) }) { apps ->
            if (!isAdded) return@load
            screen.removePreference(loading)
            rows = apps.map { app -> app to row(app).also { screen.addPreference(it) } }
            applyFilter()
        }
    }

    private fun row(app: AppEntry) =
        Preference(requireContext()).apply {
            key = "pick:${app.packageName}"
            title = app.label
            icon = app.icon
            setOnPreferenceClickListener {
                store.add(app.packageName)
                requireActivity().finish()
                true
            }
        }

    @Deprecated("Deprecated in Java")
    override fun onCreateOptionsMenu(menu: Menu, inflater: MenuInflater) {
        val search =
            SearchView(requireContext()).apply {
                queryHint = getString(R.string.game_mode_search_apps)
                setOnQueryTextListener(
                    object : SearchView.OnQueryTextListener {
                        override fun onQueryTextSubmit(text: String?) = true

                        override fun onQueryTextChange(text: String?): Boolean {
                            this@AppPickerFragment.query = text.orEmpty().trim()
                            applyFilter()
                            return true
                        }
                    }
                )
            }
        menu.add(Menu.NONE, MENU_SEARCH, Menu.NONE, R.string.game_mode_search_apps).apply {
            setIcon(R.drawable.ic_game_mode_search)
            actionView = search
            setShowAsAction(
                MenuItem.SHOW_AS_ACTION_ALWAYS or MenuItem.SHOW_AS_ACTION_COLLAPSE_ACTION_VIEW
            )
        }
    }

    private fun applyFilter() {
        rows.forEach { (app, pref) ->
            pref.isVisible =
                query.isEmpty() ||
                    app.label.contains(query, ignoreCase = true) ||
                    app.packageName.contains(query, ignoreCase = true)
        }
    }

    companion object {
        private const val MENU_SEARCH = 1
    }
}
