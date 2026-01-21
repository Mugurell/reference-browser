/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser.downloads

import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.fetch.Client
import mozilla.components.feature.downloads.AbstractFetchDownloadService
import mozilla.components.feature.downloads.DefaultDateTimeProvider
import mozilla.components.feature.downloads.DefaultFileSizeFormatter
import mozilla.components.feature.downloads.DefaultPackageNameProvider
import mozilla.components.feature.downloads.DownloadEstimator
import mozilla.components.feature.downloads.FileSizeFormatter
import mozilla.components.feature.downloads.PackageNameProvider
import mozilla.components.support.base.android.NotificationsDelegate
import org.mozilla.reference.browser.components.UseCases
import javax.inject.Inject

@AndroidEntryPoint
class DownloadService : AbstractFetchDownloadService() {
    @Inject internal lateinit var client: Client
    @Inject internal lateinit var browserStore: BrowserStore
    @Inject internal lateinit var useCases: UseCases

    // Cannot get this directly injected in protected properties from superclass.
    // Hilt error: Dagger injector does not have access to kotlin protected fields.
    // Use a separate propertiy with a slightly different name as a workaround.
    @Inject internal lateinit var notificationDelegate: Lazy<NotificationsDelegate>

    override val httpClient = client
    override val store: BrowserStore = browserStore
    override val notificationsDelegate: NotificationsDelegate by lazy { notificationDelegate.get() }
    override val fileSizeFormatter: FileSizeFormatter by lazy { DefaultFileSizeFormatter(this) }
    override val downloadEstimator: DownloadEstimator by lazy { DownloadEstimator(DefaultDateTimeProvider()) }
    override val packageNameProvider: PackageNameProvider by lazy { DefaultPackageNameProvider(applicationContext) }
}
