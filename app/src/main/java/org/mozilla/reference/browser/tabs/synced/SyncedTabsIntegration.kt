/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser.tabs.synced

import androidx.lifecycle.ProcessLifecycleOwner
import mozilla.components.concept.sync.AccountObserver
import mozilla.components.concept.sync.AuthType
import mozilla.components.concept.sync.OAuthAccount
import mozilla.components.service.fxa.manager.FxaAccountManager
import org.mozilla.reference.browser.components.BackgroundServices
import javax.inject.Inject

class SyncedTabsIntegration @Inject constructor(
    private val backgroundServices: BackgroundServices,
    private val accountManager: FxaAccountManager,
) {
    fun launch() {
        val accountObserver = SyncedTabsAccountObserver(backgroundServices)

        accountManager.register(
            accountObserver,
            owner = ProcessLifecycleOwner.get(),
            autoPause = true,
        )
    }
}

internal class SyncedTabsAccountObserver @Inject constructor(
    private val backgroundServices: BackgroundServices,
) : AccountObserver {
    override fun onAuthenticated(
        account: OAuthAccount,
        authType: AuthType,
    ) {
        backgroundServices.syncedTabsStorage
            .start()
    }

    override fun onLoggedOut() {
        backgroundServices.syncedTabsStorage
            .stop()
    }
}
