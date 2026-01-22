/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser.autofill

import dagger.hilt.android.AndroidEntryPoint
import mozilla.components.feature.autofill.AutofillConfiguration
import mozilla.components.feature.autofill.ui.AbstractAutofillConfirmActivity
import javax.inject.Inject

@AndroidEntryPoint
class AutofillConfirmActivity : AbstractAutofillConfirmActivity() {
    @Inject internal lateinit var autofillConfiguration: AutofillConfiguration

    override val configuration: AutofillConfiguration by lazy { autofillConfiguration }
}
