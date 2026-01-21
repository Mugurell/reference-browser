/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UndocumentedPublicFunction")

package org.mozilla.reference.browser.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.Engine
import mozilla.components.feature.contextmenu.ContextMenuUseCases
import mozilla.components.feature.downloads.DownloadsUseCases
import mozilla.components.feature.pwa.WebAppShortcutManager
import mozilla.components.feature.pwa.WebAppUseCases
import mozilla.components.feature.search.SearchUseCases
import mozilla.components.feature.session.SessionUseCases
import mozilla.components.feature.session.SettingsUseCases
import mozilla.components.feature.tabs.CustomTabsUseCases
import mozilla.components.feature.tabs.TabsUseCases
import javax.inject.Singleton

/**
 * All usecases used through the application.
 * Having them here instead of in a Kotlin object allows to inject them as dagger lazy object.
 */
@Module
@InstallIn(SingletonComponent::class)
class UseCasesModule {
    @Provides
    @Singleton
    fun sessionUseCases(browserStore: BrowserStore) = SessionUseCases(browserStore)

    @Provides
    @Singleton
    fun tabsUseCases(browserStore: BrowserStore) = TabsUseCases(browserStore)

    @Provides
    @Singleton
    fun searchUseCases(
        browserStore: BrowserStore,
        tabsUseCases: TabsUseCases,
        sessionUseCases: SessionUseCases,
    ) = SearchUseCases(browserStore, tabsUseCases, sessionUseCases)

    @Provides
    @Singleton
    fun settingsUseCases(
        engine: Engine,
        browserStore: BrowserStore,
    ) = SettingsUseCases(engine, browserStore)

    @Provides
    @Singleton
    fun webAppUseCases(
        @ApplicationContext context: Context,
        browserStore: BrowserStore,
        shortcutManager: WebAppShortcutManager,
    ) = WebAppUseCases(context, browserStore, shortcutManager)

    @Provides
    @Singleton
    fun contextMenuUseCases(browserStore: BrowserStore) = ContextMenuUseCases(browserStore)

    @Provides
    @Singleton
    fun downloadUseCases(
        @ApplicationContext context: Context,
        browserStore: BrowserStore,
    ) = DownloadsUseCases(browserStore, context)

    @Provides
    @Singleton
    fun customTabsUseCases(
        browserStore: BrowserStore,
        sessionUseCases: SessionUseCases,
    ) = CustomTabsUseCases(browserStore, sessionUseCases.loadUrl)
}
