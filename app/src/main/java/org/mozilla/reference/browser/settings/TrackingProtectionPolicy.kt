/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser.settings

import android.content.Context
import android.content.SharedPreferences
import mozilla.components.concept.engine.EngineSession.TrackingProtectionPolicy
import org.mozilla.reference.browser.R.string.pref_key_tracking_protection_normal
import org.mozilla.reference.browser.R.string.pref_key_tracking_protection_private
import org.mozilla.reference.browser.ext.getPreferenceKey

/**
 * Constructs a [TrackingProtectionPolicy] based on current preferences.
 *
 * @param context [Context] used for interacting with the Android framework.
 * @param prefs the shared preferences to use when reading tracking
 * protection settings.
 * @param normalMode whether or not tracking protection should be enabled
 * in normal browsing mode, defaults to the current preference value.
 * @param privateMode whether or not tracking protection should be enabled
 * in private browsing mode, default to the current preference value.
 * Ω
 * @return the constructed tracking protection policy based on preferences.
 */
fun createTrackingProtectionPolicy(
    context: Context,
    prefs: SharedPreferences,
    normalMode: Boolean = prefs.getBoolean(
        context.getPreferenceKey(pref_key_tracking_protection_normal),
        true,
    ),
    privateMode: Boolean = prefs.getBoolean(
        context.getPreferenceKey(pref_key_tracking_protection_private),
        true,
    ),
): TrackingProtectionPolicy {
    val trackingPolicy = TrackingProtectionPolicy.recommended()
    return when {
        normalMode && privateMode -> trackingPolicy
        normalMode && !privateMode -> trackingPolicy.forRegularSessionsOnly()
        !normalMode && privateMode -> trackingPolicy.forPrivateSessionsOnly()
        else -> TrackingProtectionPolicy.none()
    }
}
