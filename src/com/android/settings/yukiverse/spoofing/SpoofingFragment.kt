/*
 * SPDX-FileCopyrightText: Evolution X
 * SPDX-FileCopyrightText: 2026 YukiVerse
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.yukiverse.spoofing

import android.app.ActivityManager
import android.app.settings.SettingsEnums
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.preference.Preference
import androidx.preference.PreferenceCategory
import androidx.preference.SwitchPreferenceCompat
import com.android.internal.util.custom.PixelPropsUtils
import com.android.settings.R
import com.android.settings.SettingsPreferenceFragment
import com.android.settings.custom.preference.SystemSettingPrimarySwitchPreference
import com.android.settings.search.BaseSearchIndexProvider
import com.android.settingslib.search.SearchIndexable

@SearchIndexable
class SpoofingFragment : SettingsPreferenceFragment(), Preference.OnPreferenceChangeListener {

    private var featuresCategory: PreferenceCategory? = null
    private var appSpecificCategory: PreferenceCategory? = null
    private var photosSpoof: SwitchPreferenceCompat? = null
    private var snapchatSpoof: SwitchPreferenceCompat? = null

    private val handler = Handler(Looper.getMainLooper())
    private var pendingKill: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        addPreferencesFromResource(R.xml.yukiverse_spoofing)

        featuresCategory = findPreference(KEY_FEATURES_CATEGORY)
        appSpecificCategory = findPreference(KEY_APP_SPECIFIC_CATEGORY)

        val tensorTargets = findPreference<Preference>(KEY_TENSOR_TARGETS)
        if (tensorTargets != null && PixelPropsUtils.isTensorPixelDevice()) {
            featuresCategory?.removePreference(tensorTargets)
            if (featuresCategory?.preferenceCount == 0) {
                featuresCategory?.let { preferenceScreen.removePreference(it) }
            }
        }

        photosSpoof = initAppSpoof(findPreference(PI_PHOTOS_SPOOF), PHOTOS_PACKAGE)
        snapchatSpoof = initAppSpoof(findPreference(PI_SNAPCHAT_SPOOF), SNAPCHAT_PACKAGE)
        if (appSpecificCategory?.preferenceCount == 0) {
            appSpecificCategory?.let { preferenceScreen.removePreference(it) }
        }

        findPreference<Preference>(KEY_RESET_DEFAULTS)?.setOnPreferenceClickListener {
            showResetDefaultsDialog()
            true
        }
    }

    private fun showResetDefaultsDialog() {
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.spoofing_reset_defaults_dialog_title)
            .setMessage(R.string.spoofing_reset_defaults_dialog_message)
            .setPositiveButton(R.string.spoofing_reset_defaults_confirm) { _, _ ->
                try {
                    TrickyStore.resetAllSpoofDefaults(requireContext())
                    Toast.makeText(
                        requireContext(),
                        R.string.spoofing_reset_defaults_done,
                        Toast.LENGTH_SHORT,
                    ).show()
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to reset spoof defaults", e)
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    private fun initAppSpoof(
        pref: SwitchPreferenceCompat?,
        pkg: String,
    ): SwitchPreferenceCompat? {
        if (pref == null) return null
        return try {
            requireContext().packageManager.getPackageInfo(pkg, 0)
            pref.onPreferenceChangeListener = this
            pref
        } catch (_: PackageManager.NameNotFoundException) {
            appSpecificCategory?.removePreference(pref)
            null
        }
    }

    private fun scheduleKill(pkg: String) {
        pendingKill?.let { handler.removeCallbacks(it) }
        Toast.makeText(requireContext(), R.string.spoofing_applying_changes, Toast.LENGTH_SHORT)
            .show()
        val runnable = Runnable { killIfRunning(pkg) }
        pendingKill = runnable
        handler.postDelayed(runnable, 500)
    }

    private fun killIfRunning(pkg: String) {
        val ctx = context ?: return
        try {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            for (proc in am.runningAppProcesses.orEmpty()) {
                val pkgs = proc.pkgList ?: continue
                if (pkg in pkgs) {
                    am.forceStopPackage(pkg)
                    Log.d(TAG, "Killed: $pkg")
                    return
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Kill failed: $pkg", e)
        }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any?): Boolean {
        when (preference) {
            snapchatSpoof -> scheduleKill(SNAPCHAT_PACKAGE)
            photosSpoof -> scheduleKill(PHOTOS_PACKAGE)
        }
        return true
    }

    override fun onResume() {
        super.onResume()
        for (key in PRIMARY_SWITCH_KEYS) {
            findPreference<SystemSettingPrimarySwitchPreference>(key)?.loadValue()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        pendingKill?.let { handler.removeCallbacks(it) }
    }

    override fun getMetricsCategory(): Int = SettingsEnums.PAGE_UNKNOWN

    companion object {
        private const val TAG = "SpoofingFragment"

        private const val KEY_FEATURES_CATEGORY = "spoofing_features_category"
        private const val KEY_APP_SPECIFIC_CATEGORY = "spoofing_app_specific_category"
        private const val PI_PHOTOS_SPOOF = "pi_photos_spoof"
        private const val PI_SNAPCHAT_SPOOF = "pi_snapchat_spoof"
        private const val KEY_TENSOR_TARGETS = "tensor_targets_settings"
        private const val KEY_RESET_DEFAULTS = "spoofing_reset_defaults"

        private const val PHOTOS_PACKAGE = "com.google.android.apps.photos"
        private const val SNAPCHAT_PACKAGE = "com.snapchat.android"

        private val PRIMARY_SWITCH_KEYS = arrayOf(
            "spoof_trickystore_enabled",
            "spoof_pif_enabled",
            "spoof_apphide_enabled",
        )

        @JvmField
        val SEARCH_INDEX_DATA_PROVIDER =
            object : BaseSearchIndexProvider(R.xml.yukiverse_spoofing) {
                override fun getNonIndexableKeys(context: Context): List<String> {
                    val keys = super.getNonIndexableKeys(context).toMutableList()
                    if (PixelPropsUtils.isTensorPixelDevice()) {
                        keys.add(KEY_TENSOR_TARGETS)
                    }
                    val pm = context.packageManager
                    if (runCatching { pm.getPackageInfo(PHOTOS_PACKAGE, 0) }.isFailure) {
                        keys.add(PI_PHOTOS_SPOOF)
                    }
                    if (runCatching { pm.getPackageInfo(SNAPCHAT_PACKAGE, 0) }.isFailure) {
                        keys.add(PI_SNAPCHAT_SPOOF)
                    }
                    return keys
                }
            }
    }
}
