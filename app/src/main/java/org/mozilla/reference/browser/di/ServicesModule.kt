/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UndocumentedPublicFunction")

package org.mozilla.reference.browser.di

import android.content.Context
import android.content.SharedPreferences
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import mozilla.components.feature.accounts.FirefoxAccountsAuthFeature
import mozilla.components.feature.app.links.AppLinksInterceptor
import mozilla.components.feature.tabs.TabsUseCases
import org.mozilla.reference.browser.R
import org.mozilla.reference.browser.components.BackgroundServices
import org.mozilla.reference.browser.ext.getPreferenceKey
import javax.inject.Singleton

/**
 * Foreground-friendly services.
 */
@Module
@InstallIn(SingletonComponent::class)
class ServicesModule {
    @Provides
    @Singleton
    fun accountsAuthFeature(
        backgroundServices: BackgroundServices,
        tabsUseCases: Lazy<TabsUseCases>,
    ) = FirefoxAccountsAuthFeature(
        accountManager = backgroundServices.accountManager,
        redirectUrl = BackgroundServices.REDIRECT_URL,
    ) { _, authUrl ->
        MainScope().launch {
            tabsUseCases.get().addTab.invoke(authUrl)
        }
    }

    @Provides
    @Singleton
    fun appLinksInterceptor(
        @ApplicationContext context: Context,
        @ApplicationPreferences prefs: SharedPreferences,
    ) = AppLinksInterceptor(
        context = context,
        launchInApp = { prefs.getBoolean(context.getPreferenceKey(R.string.pref_key_launch_external_app), false) },
    )
}
