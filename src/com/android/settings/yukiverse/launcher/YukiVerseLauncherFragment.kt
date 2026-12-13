/*
 * SPDX-FileCopyrightText: 2026 YukiVerse
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.yukiverse.launcher

import android.app.settings.SettingsEnums
import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import android.widget.Toast
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import com.android.internal.util.custom.YukiGlassConfig
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable
import com.android.settingslib.widget.SliderPreference

@SearchIndexable
class YukiVerseLauncherFragment :
    SettingsPreferenceFragment(), Preference.OnPreferenceChangeListener {

    private data class SliderSpec(
        val key: String,
        val defaultVal: Int,
        val minVal: Int,
        val maxVal: Int,
        val step: Int,
        val unitRes: Int,
    )

    private var updatingUi = false
    private var observerRegistered = false
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (!updatingUi && isAdded) {
                syncAllFromSettings()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.yukiverse_launcher)

        for (key in SWITCH_DEFAULTS.keys) {
            findPreference<SwitchPreferenceCompat>(key)?.onPreferenceChangeListener = this
        }
        for (key in LIST_DEFAULTS.keys) {
            findPreference<ListPreference>(key)?.onPreferenceChangeListener = this
        }
        for (spec in SLIDER_SPECS) {
            findPreference<SliderPreference>(spec.key)?.apply {
                min = spec.minVal
                max = spec.maxVal
                setSliderIncrement(spec.step)
                setUpdatesContinuously(true)
                setShowSliderValue(false)
                onPreferenceChangeListener = this@YukiVerseLauncherFragment
            }
        }
        findPreference<Preference>(KEY_RESET)?.setOnPreferenceClickListener {
            resetToDefaults()
            true
        }

        syncAllFromSettings()
    }

    override fun onStart() {
        super.onStart()
        registerSettingsObserver()
        syncAllFromSettings()
    }

    override fun onStop() {
        unregisterSettingsObserver()
        super.onStop()
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        if (updatingUi) return true
        val key = preference.key ?: return false
        val cr = requireContext().contentResolver

        when (preference) {
            is SwitchPreferenceCompat -> {
                val enabled = newValue as? Boolean ?: return false
                putSecureInt(cr, key, if (enabled) 1 else 0)
            }
            is ListPreference -> {
                val strVal = newValue as? String ?: return false
                val intVal = strVal.toIntOrNull() ?: return false
                putSecureInt(cr, key, intVal)
            }
            is SliderPreference -> {
                val raw = (newValue as? Int) ?: return false
                val spec = SLIDER_MAP[key] ?: return false
                val clamped = raw.coerceIn(spec.minVal, spec.maxVal)
                putSecureInt(cr, key, clamped)
            }
            else -> return false
        }

        syncAllFromSettings()
        return true
    }

    private fun syncAllFromSettings() {
        val ctx = context ?: return
        val cr = ctx.contentResolver
        updatingUi = true
        try {
            val masterEnabled = getSecureInt(
                cr, YukiGlassConfig.KEY_ENABLED, YukiGlassConfig.DEFAULT_ENABLED
            ) != 0

            for ((key, def) in SWITCH_DEFAULTS) {
                val pref = findPreference<SwitchPreferenceCompat>(key) ?: continue
                pref.isChecked = getSecureInt(cr, key, def) != 0
                if (key != YukiGlassConfig.KEY_ENABLED) {
                    pref.isEnabled = masterEnabled
                }
            }

            for ((key, def) in LIST_DEFAULTS) {
                val pref = findPreference<ListPreference>(key) ?: continue
                val v = getSecureInt(cr, key, def)
                pref.value = v.toString()
                pref.summary = pref.entry
                pref.isEnabled = masterEnabled
            }

            val settingsMode = getSecureInt(
                cr, YukiGlassConfig.KEY_SETTINGS_MODE, YukiGlassConfig.DEFAULT_SETTINGS_MODE
            )
            val settingsBlurEnabled = masterEnabled && settingsMode != YukiGlassConfig.MODE_OFF

            for (spec in SLIDER_SPECS) {
                val pref = findPreference<SliderPreference>(spec.key) ?: continue
                val v = getSecureInt(cr, spec.key, spec.defaultVal)
                    .coerceIn(spec.minVal, spec.maxVal)
                pref.value = v
                pref.summary = "$v${ctx.getString(spec.unitRes)}"
                pref.isEnabled = when (spec.key) {
                    YukiGlassConfig.KEY_SETTINGS_RADIUS,
                    YukiGlassConfig.KEY_SETTINGS_OPACITY -> settingsBlurEnabled
                    else -> masterEnabled
                }
            }
        } finally {
            updatingUi = false
        }
    }

    private fun resetToDefaults() {
        val ctx = context ?: return
        val cr = ctx.contentResolver
        updatingUi = true
        try {
            for ((key, def) in SWITCH_DEFAULTS) {
                putSecureInt(cr, key, def)
            }
            for ((key, def) in LIST_DEFAULTS) {
                putSecureInt(cr, key, def)
            }
            for (spec in SLIDER_SPECS) {
                putSecureInt(cr, spec.key, spec.defaultVal)
            }
        } finally {
            updatingUi = false
        }
        syncAllFromSettings()
        Toast.makeText(ctx, R.string.yukiverse_blur_reset_done, Toast.LENGTH_SHORT).show()
    }

    private fun registerSettingsObserver() {
        if (observerRegistered) return
        val cr = context?.contentResolver ?: return
        for (key in ALL_OBSERVED_KEYS) {
            cr.registerContentObserver(
                Settings.Secure.getUriFor(key),
                false,
                observer,
                UserHandle.USER_ALL,
            )
        }
        observerRegistered = true
    }

    private fun unregisterSettingsObserver() {
        if (!observerRegistered) return
        context?.contentResolver?.unregisterContentObserver(observer)
        observerRegistered = false
    }

    private fun getSecureInt(
        cr: android.content.ContentResolver,
        key: String,
        def: Int,
    ): Int = Settings.Secure.getIntForUser(cr, key, def, UserHandle.USER_CURRENT)

    private fun putSecureInt(
        cr: android.content.ContentResolver,
        key: String,
        value: Int,
    ) {
        Settings.Secure.putIntForUser(cr, key, value, UserHandle.USER_CURRENT)
    }

    override fun getMetricsCategory(): Int = SettingsEnums.PAGE_UNKNOWN

    companion object {
        private const val KEY_RESET = "yukiverse_blur_reset"

        private val SWITCH_DEFAULTS: Map<String, Int> = linkedMapOf(
            YukiGlassConfig.KEY_ENABLED to YukiGlassConfig.DEFAULT_ENABLED,
            YukiGlassConfig.KEY_QS_TILES to YukiGlassConfig.DEFAULT_QS_TILES,
            YukiGlassConfig.KEY_NOTIF_CARDS to YukiGlassConfig.DEFAULT_NOTIF_CARDS,
            YukiGlassConfig.KEY_DUAL_TONE to YukiGlassConfig.DEFAULT_DUAL_TONE,
            YukiGlassConfig.KEY_RECENTS_ACTIONS to YukiGlassConfig.DEFAULT_RECENTS_ACTIONS,
        )

        private val LIST_DEFAULTS: Map<String, Int> = linkedMapOf(
            YukiGlassConfig.KEY_STYLE to YukiGlassConfig.DEFAULT_STYLE,
            YukiGlassConfig.KEY_QS_MODE to YukiGlassConfig.MODE_FOLLOW_GLOBAL,
            YukiGlassConfig.KEY_SHADE_MODE to YukiGlassConfig.MODE_FOLLOW_GLOBAL,
            YukiGlassConfig.KEY_SETTINGS_MODE to YukiGlassConfig.DEFAULT_SETTINGS_MODE,
            YukiGlassConfig.KEY_RECENTS_MODE to YukiGlassConfig.MODE_FOLLOW_GLOBAL,
            YukiGlassConfig.KEY_DRAWER_MODE to YukiGlassConfig.MODE_FOLLOW_GLOBAL,
        )

        private val SLIDER_SPECS: List<SliderSpec> = listOf(
            SliderSpec(YukiGlassConfig.KEY_INTENSITY, YukiGlassConfig.DEFAULT_INTENSITY, 0, 200, 5, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_SETTINGS_RADIUS, YukiGlassConfig.DEFAULT_SETTINGS_RADIUS, 0, 100, 2, R.string.yukiverse_unit_dp),
            SliderSpec(YukiGlassConfig.KEY_SETTINGS_OPACITY, YukiGlassConfig.DEFAULT_SETTINGS_OPACITY, 40, 100, 2, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_RECENTS_RADIUS, YukiGlassConfig.DEFAULT_RECENTS_RADIUS, 0, 120, 2, R.string.yukiverse_unit_dp),
            SliderSpec(YukiGlassConfig.KEY_DRAWER_RADIUS, YukiGlassConfig.DEFAULT_DRAWER_RADIUS, 0, 120, 2, R.string.yukiverse_unit_dp),
            SliderSpec(YukiGlassConfig.KEY_DRAWER_OPACITY, YukiGlassConfig.DEFAULT_DRAWER_OPACITY, 0, 100, 5, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_FROST, YukiGlassConfig.DEFAULT_FROST, 0, 100, 5, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_REFRACTION, YukiGlassConfig.DEFAULT_REFRACTION, 0, 100, 5, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_DISPERSION, YukiGlassConfig.DEFAULT_DISPERSION, 0, 100, 5, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_DEPTH, YukiGlassConfig.DEFAULT_DEPTH, 20, 200, 5, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_VIBRANCY, YukiGlassConfig.DEFAULT_VIBRANCY, 0, 100, 5, R.string.yukiverse_unit_percent),
            SliderSpec(YukiGlassConfig.KEY_RIM, YukiGlassConfig.DEFAULT_RIM, 0, 100, 5, R.string.yukiverse_unit_percent),
        )

        private val SLIDER_MAP: Map<String, SliderSpec> = SLIDER_SPECS.associateBy { it.key }

        private val ALL_OBSERVED_KEYS: Set<String> =
            SWITCH_DEFAULTS.keys + LIST_DEFAULTS.keys + SLIDER_SPECS.map { it.key }

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER = BaseSearchIndexProvider(R.xml.yukiverse_launcher)
    }
}
