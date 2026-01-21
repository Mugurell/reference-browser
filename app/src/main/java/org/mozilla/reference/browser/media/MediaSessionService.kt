/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser.media

import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.base.crash.CrashReporting
import mozilla.components.feature.media.service.AbstractMediaSessionService
import mozilla.components.lib.crash.CrashReporter
import mozilla.components.support.base.android.NotificationsDelegate
import javax.inject.Inject

/**
 * [AbstractMediaSessionService] implementation for injecting [BrowserStore] singleton.
 */
@AndroidEntryPoint
class MediaSessionService : AbstractMediaSessionService() {
    @Inject internal lateinit var browserStore: Lazy<BrowserStore>
    @Inject internal lateinit var crashReporterService: Lazy<CrashReporter>

    // Cannot get this directly injected in protected properties from superclass.
    // Hilt error: Dagger injector does not have access to kotlin protected fields.
    // As a workaround use separate properties with slightly different names.
    @Inject internal lateinit var notificationDelegate: Lazy<NotificationsDelegate>

    override val store: BrowserStore by lazy { browserStore.get() }
    override val crashReporter: CrashReporting by lazy { crashReporterService.get() }
    override val notificationsDelegate: NotificationsDelegate by lazy { notificationDelegate.get() }
}
