/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UndocumentedPublicFunction")

package org.mozilla.reference.browser.di

import android.content.Context
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.feature.customtabs.CustomTabIntentProcessor
import mozilla.components.feature.intent.processing.IntentProcessor
import mozilla.components.feature.intent.processing.TabIntentProcessor
import mozilla.components.feature.pwa.ManifestStorage
import mozilla.components.feature.pwa.intent.WebAppIntentProcessor
import mozilla.components.feature.search.SearchUseCases
import mozilla.components.feature.session.SessionUseCases
import mozilla.components.feature.tabs.CustomTabsUseCases
import mozilla.components.feature.tabs.TabsUseCases
import mozilla.components.lib.publicsuffixlist.PublicSuffixList
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Marker for the external intent processors.
 */
@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class ExternalIntentProcessors

/**
 * Marker for the internal intent processors.
 */
@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class InternalIntentProcessors

/**
 * All utilities used through the application.
 * Having them here instead of in a Kotlin object allows to inject them as dagger lazy object.
 */
@Module
@InstallIn(SingletonComponent::class)
class UtilitiesModule {
    @Provides
    @Singleton
    @ExternalIntentProcessors
    fun externalIntentProcessors(
        @ApplicationContext context: Context,
        store: Lazy<BrowserStore>,
        sessionUseCases: Lazy<SessionUseCases>,
        customTabsUseCases: Lazy<CustomTabsUseCases>,
    ) = listOf(
        CustomTabIntentProcessor(
            customTabsUseCases.get().add,
            context.resources,
        ),
        WebAppIntentProcessor(
            store.get(),
            customTabsUseCases.get().addWebApp,
            sessionUseCases.get().loadUrl,
            ManifestStorage(context),
        ),
    )

    @Provides
    @Singleton
    @InternalIntentProcessors
    fun intentProcessors(
        @ExternalIntentProcessors externalIntentProcessors: Lazy<List<IntentProcessor>>,
        tabsUseCases: Lazy<TabsUseCases>,
        searchUseCases: Lazy<SearchUseCases>,
    ) = externalIntentProcessors.get() +
            TabIntentProcessor(tabsUseCases.get(), searchUseCases.get().newTabSearch)

    @Provides
    @Singleton
    fun publicSuffixList(
        @ApplicationContext context: Context,
    ) = PublicSuffixList(context)
}
