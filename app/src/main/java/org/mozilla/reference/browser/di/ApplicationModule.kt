/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("UndocumentedPublicFunction", "TooManyFunctions")

package org.mozilla.reference.browser.di

import android.content.Context
import android.content.SharedPreferences
import androidx.core.app.NotificationManagerCompat
import androidx.preference.PreferenceManager
import dagger.Lazy
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import mozilla.components.browser.engine.gecko.permission.GeckoSitePermissionsStorage
import mozilla.components.browser.icons.BrowserIcons
import mozilla.components.browser.session.storage.SessionStorage
import mozilla.components.browser.state.engine.EngineMiddleware
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.browser.storage.sync.PlacesHistoryStorage
import mozilla.components.browser.storage.sync.RemoteTabsStorage
import mozilla.components.browser.thumbnails.ThumbnailsMiddleware
import mozilla.components.browser.thumbnails.storage.ThumbnailStorage
import mozilla.components.concept.engine.DefaultSettings
import mozilla.components.concept.engine.Engine
import mozilla.components.concept.fetch.Client
import mozilla.components.feature.addons.AddonManager
import mozilla.components.feature.addons.amo.AMOAddonsProvider
import mozilla.components.feature.addons.migration.DefaultSupportedAddonsChecker
import mozilla.components.feature.addons.migration.SupportedAddonsChecker
import mozilla.components.feature.addons.update.AddonUpdater
import mozilla.components.feature.addons.update.DefaultAddonUpdater
import mozilla.components.feature.autofill.AutofillConfiguration
import mozilla.components.feature.customtabs.store.CustomTabsServiceStore
import mozilla.components.feature.downloads.DownloadMiddleware
import mozilla.components.feature.media.MediaSessionFeature
import mozilla.components.feature.media.middleware.RecordingDevicesMiddleware
import mozilla.components.feature.prompts.file.FileUploadsDirCleaner
import mozilla.components.feature.pwa.ManifestStorage
import mozilla.components.feature.pwa.WebAppShortcutManager
import mozilla.components.feature.readerview.ReaderViewMiddleware
import mozilla.components.feature.search.middleware.SearchMiddleware
import mozilla.components.feature.search.region.RegionMiddleware
import mozilla.components.feature.session.HistoryDelegate
import mozilla.components.feature.sitepermissions.OnDiskSitePermissionsStorage
import mozilla.components.feature.webnotifications.WebNotificationFeature
import mozilla.components.lib.crash.CrashReporter
import mozilla.components.lib.dataprotect.SecureAbove22Preferences
import mozilla.components.service.location.LocationService
import mozilla.components.service.sync.logins.SyncableLoginsStorage
import mozilla.components.support.base.android.NotificationsDelegate
import mozilla.components.support.base.worker.Frequency
import org.mozilla.reference.browser.AppRequestInterceptor
import org.mozilla.reference.browser.BrowserActivity
import org.mozilla.reference.browser.EngineProvider
import org.mozilla.reference.browser.R
import org.mozilla.reference.browser.autofill.AutofillConfirmActivity
import org.mozilla.reference.browser.autofill.AutofillSearchActivity
import org.mozilla.reference.browser.autofill.AutofillUnlockActivity
import org.mozilla.reference.browser.components.Analytics
import org.mozilla.reference.browser.components.BackgroundServices
import org.mozilla.reference.browser.components.Push
import org.mozilla.reference.browser.components.Services
import org.mozilla.reference.browser.components.UseCases
import org.mozilla.reference.browser.components.Utilities
import org.mozilla.reference.browser.downloads.DownloadService
import org.mozilla.reference.browser.ext.getPreferenceKey
import org.mozilla.reference.browser.media.MediaSessionService
import org.mozilla.reference.browser.settings.Settings
import org.mozilla.reference.browser.settings.createTrackingProtectionPolicy
import java.util.concurrent.TimeUnit
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Marker for the general shared preferences used by the application.
 */
@Qualifier
@MustBeDocumented
@Retention(AnnotationRetention.RUNTIME)
annotation class ApplicationPreferences

/**
 * All common dependencies shared by features of the application or needing to live as long as the application.
 */
@Module
@InstallIn(SingletonComponent::class)
object ApplicationModule {
    private const val KEY_CORE_PREFS_NAME = "core_prefs"
    private const val ADDONS_REFRESH_TIME_MINUTES = 24 * 60L // one day
    private const val SUPPORTED_ADDONS_CHECK_INTERVAL_HOURS = 12L // 12 hours

    @Provides
    @Singleton
    fun provideUseCases(
        @ApplicationContext context: Context,
        engine: Lazy<Engine>,
        browserStore: Lazy<BrowserStore>,
        shortcutManager: Lazy<WebAppShortcutManager>,
    ) = UseCases(
        context = context,
        engine = engine,
        store = browserStore,
        shortcutManager = shortcutManager,
    )

    @Provides
    @Singleton
    fun provideBackgroundServices(
        @ApplicationContext context: Context,
        browserStore: Lazy<BrowserStore>,
        push: Lazy<Push>,
        historyStorage: Lazy<PlacesHistoryStorage>,
        remoteTabsStorage: Lazy<RemoteTabsStorage>,
        loginsStorage: Lazy<SyncableLoginsStorage>,
    ) = BackgroundServices(
        context = context,
        browserStore = browserStore,
        push = push,
        placesHistoryStorage = historyStorage,
        remoteTabsStorage = remoteTabsStorage,
        loginsStorage = loginsStorage,
    )

    @Provides
    @Singleton
    fun crashReporter(analytics: Analytics): CrashReporter = analytics.crashReporter

    @Provides
    @Singleton
    fun utils(
        @ApplicationContext context: Context,
        browserStore: Lazy<BrowserStore>,
        useCases: UseCases,
    ) = Utilities(
        context = context,
        store = browserStore,
        sessionUseCases = useCases.sessionUseCases,
        searchUseCases = useCases.searchUseCases,
        tabsUseCases = useCases.tabsUseCases,
        customTabsUseCases = useCases.customTabsUseCases,
    )

    @Provides
    @Singleton
    fun services(
        @ApplicationContext context: Context,
        backgroundServices: BackgroundServices,
        useCases: UseCases,
    ) = Services(
        context = context,
        accountManager = backgroundServices.accountManager,
        tabsUseCases = useCases.tabsUseCases,
    )

    @Provides
    @Singleton
    fun push(
        @ApplicationContext context: Context,
        crashReporter: Lazy<CrashReporter>,
    ) = Push(
        context = context,
        crashReporter = crashReporter,
    )

    @Provides
    @Singleton
    fun autofillConfiguration(
        @ApplicationContext context: Context,
        utils: Utilities,
        loginsStorage: Lazy<SyncableLoginsStorage>,
        httpClient: Client,
    ) = AutofillConfiguration(
        storage = loginsStorage.get(),
        publicSuffixList = utils.publicSuffixList,
        unlockActivity = AutofillUnlockActivity::class.java,
        confirmActivity = AutofillConfirmActivity::class.java,
        searchActivity = AutofillSearchActivity::class.java,
        applicationName = context.getString(R.string.app_name),
        httpClient = httpClient,
    )

    @Provides
    @Singleton
    fun notificationsDelegate(
        @ApplicationContext context: Context,
    ): NotificationsDelegate = NotificationsDelegate(NotificationManagerCompat.from(context))

    @Provides
    @Singleton
    @ApplicationPreferences
    fun applicationPreferences(
        @ApplicationContext context: Context,
    ): SharedPreferences = PreferenceManager.getDefaultSharedPreferences(context)

    @Provides
    @Singleton
    fun engine(
        @ApplicationContext context: Context,
        @ApplicationPreferences prefs: SharedPreferences,
        requestInterceptor: AppRequestInterceptor,
        historyStorage: Lazy<PlacesHistoryStorage>,
    ): Engine {
        val defaultSettings = DefaultSettings(
            requestInterceptor = requestInterceptor,
            remoteDebuggingEnabled = prefs.getBoolean(
                context.getPreferenceKey(R.string.pref_key_remote_debugging),
                false,
            ),
            testingModeEnabled = prefs.getBoolean(context.getPreferenceKey(R.string.pref_key_testing_mode), false),
            trackingProtectionPolicy = createTrackingProtectionPolicy(context, prefs),
            historyTrackingDelegate = HistoryDelegate(lazy { historyStorage.get() }),
            globalPrivacyControlEnabled = prefs.getBoolean(
                context.getPreferenceKey(R.string.pref_key_global_privacy_control),
                false,
            ),
        )
        return EngineProvider.createEngine(context, defaultSettings)
    }

    @Provides
    @Singleton
    fun client(
        @ApplicationContext context: Context,
    ): Client = EngineProvider.createClient(context)

    @Provides
    @Singleton
    fun store(
        @ApplicationContext context: Context,
        thumbnailStorage: Lazy<ThumbnailStorage>,
        engine: Lazy<Engine>,
        icons: BrowserIcons,
        notificationsDelegate: NotificationsDelegate,
        sitePermissionsStorage: Lazy<GeckoSitePermissionsStorage>,
    ): BrowserStore {
        val engine = engine.get()

        return BrowserStore(
            middleware = listOf(
                DownloadMiddleware(context, DownloadService::class.java, { false }),
                ThumbnailsMiddleware(thumbnailStorage.get()),
                ReaderViewMiddleware(),
                RegionMiddleware(
                    context,
                    LocationService.default(),
                ),
                SearchMiddleware(context),
                RecordingDevicesMiddleware(context, notificationsDelegate),
            ) + EngineMiddleware.create(engine),
        ).apply {
            icons.install(engine, this)

            WebNotificationFeature(
                context,
                engine,
                icons,
                R.drawable.ic_notification,
                sitePermissionsStorage.get(),
                BrowserActivity::class.java,
                notificationsDelegate = notificationsDelegate,
            )

            MediaSessionFeature(context, MediaSessionService::class.java, this).start()
        }
    }

    @Provides
    @Singleton
    fun customTabsStore() = CustomTabsServiceStore()

    @Provides
    @Singleton
    fun sessionStorage(
        @ApplicationContext context: Context,
        engine: Lazy<Engine>,
    ): SessionStorage = SessionStorage(context, engine.get())

    @Provides
    @Singleton
    fun historyStorage(
        @ApplicationContext context: Context,
    ) = PlacesHistoryStorage(context)

    @Provides
    @Singleton
    fun loginsStorage(
        @ApplicationContext context: Context,
    ) = SyncableLoginsStorage(
        context = context,
        securePrefs = lazy { SecureAbove22Preferences(context, KEY_CORE_PREFS_NAME) },
    )

    @Provides
    @Singleton
    fun remoteTabsStorage(
        @ApplicationContext context: Context,
        crashReporter: CrashReporter,
    ) = RemoteTabsStorage(
        context = context,
        crashReporter = crashReporter,
    )

    @Provides
    @Singleton
    fun thumbnailStorage(
        @ApplicationContext context: Context,
    ) = ThumbnailStorage(context)

    @Provides
    @Singleton
    fun shortcutManager(
        @ApplicationContext context: Context,
        client: Client,
    ) = WebAppShortcutManager(
        context = context,
        httpClient = client,
        storage = ManifestStorage(context),
    )

    @Provides
    @Singleton
    fun sitePermissionsStorage(
        @ApplicationContext context: Context,
    ) = GeckoSitePermissionsStorage(
        runtime = EngineProvider.getOrCreateRuntime(context),
        onDiskStorage = OnDiskSitePermissionsStorage(context),
    )

    @Provides
    @Singleton
    fun icons(
        @ApplicationContext context: Context,
        client: Client,
    ) = BrowserIcons(
        context = context,
        httpClient = client,
    )

    @Provides
    @Singleton
    fun addonManager(
        store: Lazy<BrowserStore>,
        engine: Lazy<Engine>,
        addonProvider: Lazy<AMOAddonsProvider>,
        addonUpdater: Lazy<AddonUpdater>,
    ) = AddonManager(
        store = store.get(),
        runtime = engine.get(),
        addonsProvider = addonProvider.get(),
        addonUpdater = addonUpdater.get(),
    )

    @Provides
    @Singleton
    fun addonUpdater(
        @ApplicationContext context: Context,
        notificationsDelegate: NotificationsDelegate,
    ): AddonUpdater =
        DefaultAddonUpdater(
            applicationContext = context,
            frequency = Frequency(1, TimeUnit.DAYS),
            notificationsDelegate = notificationsDelegate,
        )

    @Provides
    @Singleton
    fun addonProvider(
        @ApplicationContext context: Context,
        client: Client,
    ): AMOAddonsProvider =
        if (Settings.isAmoCollectionOverrideConfigured(context)) {
            AMOAddonsProvider(
                context,
                client,
                collectionUser = Settings.getOverrideAmoUser(context),
                collectionName = Settings.getOverrideAmoCollection(context),
            )
        } else {
            AMOAddonsProvider(
                context = context,
                client = client,
                collectionName = "7dfae8669acc4312a65e8ba5553036",
                maxCacheAgeInMinutes = ADDONS_REFRESH_TIME_MINUTES,
            )
        }

    @Provides
    @Singleton
    fun supportedAddonsChecker(
        @ApplicationContext context: Context,
    ): SupportedAddonsChecker =
        DefaultSupportedAddonsChecker(
            applicationContext = context,
            frequency = Frequency(SUPPORTED_ADDONS_CHECK_INTERVAL_HOURS, TimeUnit.HOURS),
        )

    @Provides
    @Singleton
    fun fileUploadsDirCleaner(
        @ApplicationContext context: Context,
    ) = FileUploadsDirCleaner { context.cacheDir }
}
