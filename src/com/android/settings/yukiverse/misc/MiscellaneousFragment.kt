/*
 * SPDX-FileCopyrightText: 2016-2025 crDroid Android Project
 * SPDX-FileCopyrightText: 2026 YukiVerse
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.yukiverse.misc

import android.app.settings.SettingsEnums
import android.content.Context
import android.os.Bundle
import android.os.UserHandle
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.android.internal.util.custom.DeviceKeysConstants
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.custom.preference.GlobalSettingPrimarySwitchPreference
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

@SearchIndexable
class MiscellaneousFragment : SettingsPreferenceFragment(), Preference.OnPreferenceChangeListener {

    private var threeFingersSwipeAction: ListPreference? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.yukiverse_miscellaneous)

        val pocketSupported = resources.getBoolean(
            com.android.internal.R.bool.config_pocketModeSupported
        )
        if (!pocketSupported) {
            findPreference<Preference>(KEY_POCKET_JUDGE)?.let {
                preferenceScreen.removePreference(it)
            }
        }

        val currentAction = Settings.System.getIntForUser(
            requireContext().contentResolver,
            Settings.System.KEY_THREE_FINGERS_SWIPE_ACTION,
            DeviceKeysConstants.Action.NOTHING.ordinal,
            UserHandle.USER_CURRENT,
        )
        threeFingersSwipeAction = findPreference<ListPreference>(KEY_THREE_FINGERS_SWIPE)?.apply {
            value = currentAction.toString()
            summary = entry
            onPreferenceChangeListener = this@MiscellaneousFragment
        }
    }

    override fun onResume() {
        super.onResume()
        findPreference<GlobalSettingPrimarySwitchPreference>(KEY_PLAY_STORE_DETACH)?.loadValue()
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        if (preference == threeFingersSwipeAction) {
            val strValue = newValue as? String ?: return false
            val intValue = strValue.toIntOrNull() ?: return false
            val listPref = preference as ListPreference
            val index = listPref.findIndexOfValue(strValue)
            if (index >= 0) {
                listPref.summary = listPref.entries[index]
            }
            Settings.System.putIntForUser(
                requireContext().contentResolver,
                Settings.System.KEY_THREE_FINGERS_SWIPE_ACTION,
                intValue,
                UserHandle.USER_CURRENT,
            )
            return true
        }
        return false
    }

    override fun getMetricsCategory(): Int = SettingsEnums.PAGE_UNKNOWN

    companion object {
        private const val KEY_POCKET_JUDGE = "pocket_judge"
        private const val KEY_THREE_FINGERS_SWIPE = "three_fingers_swipe"
        private const val KEY_PLAY_STORE_DETACH = "play_store_detach_enabled"

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            object : BaseSearchIndexProvider(R.xml.yukiverse_miscellaneous) {
                override fun getNonIndexableKeys(context: Context): List<String> {
                    val keys = super.getNonIndexableKeys(context).toMutableList()
                    if (!context.resources.getBoolean(
                            com.android.internal.R.bool.config_pocketModeSupported
                        )
                    ) {
                        keys.add(KEY_POCKET_JUDGE)
                    }
                    return keys
                }
            }
    }
}
