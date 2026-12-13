/*
 * SPDX-FileCopyrightText: 2026 YukiVerse
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.yukiverse

import android.app.settings.SettingsEnums
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

@SearchIndexable
class YukiVerseAddonsFragment : SettingsPreferenceFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.yukiverse_addons)

        val ctx = requireContext()
        val pm = ctx.packageManager

        // PLEnhanced quick launch
        findPreference<Preference>(KEY_PLENHANCED)?.let { pref ->
            val launchIntent = pm.getLaunchIntentForPackage(PKG_PLENHANCED)
            if (launchIntent == null) {
                preferenceScreen.removePreference(pref)
            } else {
                pref.setOnPreferenceClickListener {
                    startActivity(launchIntent)
                    true
                }
            }
        }

        // Device Extras (optional per-device activities)
        val extrasCategory = findPreference<PreferenceCategory>(KEY_DEVICE_EXTRAS_CATEGORY)
        if (extrasCategory != null) {
            bindActivityPreference(
                extrasCategory,
                KEY_ANDROMEDA_HAPTICS,
                Intent(ACTION_ANDROMEDA_HAPTICS).setClassName(
                    PKG_ANDROMEDA_HAPTICS,
                    CLS_ANDROMEDA_HAPTICS,
                ),
            )
            bindActivityPreference(
                extrasCategory,
                KEY_POWER_PROFILE,
                Intent().setComponent(ComponentName(PKG_DEVICE_PARTS, CLS_POWER_PROFILE)),
            )
            bindActivityPreference(
                extrasCategory,
                KEY_YUKI_CHARGING,
                Intent().setComponent(ComponentName(PKG_DEVICE_PARTS, CLS_YUKI_CHARGING)),
            )
            if (extrasCategory.preferenceCount == 0) {
                preferenceScreen.removePreference(extrasCategory)
            }
        }
    }

    private fun bindActivityPreference(
        category: PreferenceCategory,
        key: String,
        intent: Intent,
    ) {
        val pref = category.findPreference<Preference>(key) ?: return
        val resolved = requireContext().packageManager.resolveActivity(intent, 0)
        if (resolved == null) {
            category.removePreference(pref)
        } else {
            pref.setOnPreferenceClickListener {
                startActivity(intent)
                true
            }
        }
    }

    override fun getMetricsCategory(): Int = SettingsEnums.PAGE_UNKNOWN

    companion object {
        private const val KEY_PLENHANCED = "yukiverse_plenhanced"
        private const val KEY_DEVICE_EXTRAS_CATEGORY = "yukiverse_device_extras_category"
        private const val KEY_ANDROMEDA_HAPTICS = "yukiverse_andromeda_haptics"
        private const val KEY_POWER_PROFILE = "yukiverse_power_profile"
        private const val KEY_YUKI_CHARGING = "yukiverse_yuki_charging"

        private const val PKG_PLENHANCED = "com.drdisagree.pixellauncherenhanced"
        private const val PKG_ANDROMEDA_HAPTICS = "com.andromeda.haptics"
        private const val CLS_ANDROMEDA_HAPTICS = "com.andromeda.haptics.HapticsActivity"
        private const val ACTION_ANDROMEDA_HAPTICS =
            "com.andromeda.haptics.action.HAPTICS_SETTINGS"
        private const val PKG_DEVICE_PARTS = "org.lineageos.settings"
        private const val CLS_POWER_PROFILE = "org.lineageos.settings.power.PowerProfileActivity"
        private const val CLS_YUKI_CHARGING = "org.lineageos.settings.charge.ChargingControlActivity"

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            object : BaseSearchIndexProvider(R.xml.yukiverse_addons) {
                override fun getNonIndexableKeys(context: Context): List<String> {
                    val keys = super.getNonIndexableKeys(context).toMutableList()
                    val pm = context.packageManager
                    if (pm.getLaunchIntentForPackage(PKG_PLENHANCED) == null) {
                        keys.add(KEY_PLENHANCED)
                    }
                    if (pm.resolveActivity(
                            Intent(ACTION_ANDROMEDA_HAPTICS).setClassName(
                                PKG_ANDROMEDA_HAPTICS,
                                CLS_ANDROMEDA_HAPTICS,
                            ),
                            0,
                        ) == null
                    ) {
                        keys.add(KEY_ANDROMEDA_HAPTICS)
                    }
                    if (pm.resolveActivity(
                            Intent().setComponent(ComponentName(PKG_DEVICE_PARTS, CLS_POWER_PROFILE)),
                            0,
                        ) == null
                    ) {
                        keys.add(KEY_POWER_PROFILE)
                    }
                    if (pm.resolveActivity(
                            Intent().setComponent(ComponentName(PKG_DEVICE_PARTS, CLS_YUKI_CHARGING)),
                            0,
                        ) == null
                    ) {
                        keys.add(KEY_YUKI_CHARGING)
                    }
                    return keys
                }
            }
    }
}
