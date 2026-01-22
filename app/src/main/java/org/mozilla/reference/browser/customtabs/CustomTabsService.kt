/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser.customtabs

import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import mozilla.components.concept.engine.Engine
import mozilla.components.feature.customtabs.AbstractCustomTabsService
import mozilla.components.feature.customtabs.store.CustomTabsServiceStore
import javax.inject.Inject

@AndroidEntryPoint
class CustomTabsService : AbstractCustomTabsService() {
    @Inject internal lateinit var customTabsStore: Lazy<CustomTabsServiceStore>
    @Inject internal lateinit var browserEngine: Lazy<Engine>

    override val customTabsServiceStore: CustomTabsServiceStore by lazy { customTabsStore.get() }
    override val engine: Engine by lazy { browserEngine.get() }
}
