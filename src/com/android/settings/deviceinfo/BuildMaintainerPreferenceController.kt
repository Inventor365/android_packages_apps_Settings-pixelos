/*
 * SPDX-FileCopyrightText: 2026 YukiVerse
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.deviceinfo

import android.content.Context
import android.os.SystemProperties
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.core.BasePreferenceController

class BuildMaintainerPreferenceController(
    context: Context,
    preferenceKey: String,
) : BasePreferenceController(context, preferenceKey) {

    override fun getAvailabilityStatus(): Int = AVAILABLE

    override fun updateState(preference: Preference?) {
        super.updateState(preference)
        preference ?: return
        val maintainer = resolveMaintainer()
        preference.title = mContext.getString(R.string.build_maintainer_card_title, maintainer)
        preference.summary = mContext.getString(R.string.build_maintainer_summary)
    }

    override fun getSummary(): CharSequence =
        mContext.getString(R.string.build_maintainer_card_title, resolveMaintainer())

    private fun resolveMaintainer(): String {
        val prop = SystemProperties.get(PROP_MAINTAINER, "").trim()
        return prop.ifEmpty { mContext.getString(R.string.build_maintainer_default) }
    }

    companion object {
        private const val PROP_MAINTAINER = "ro.custom.maintainer"
    }
}
