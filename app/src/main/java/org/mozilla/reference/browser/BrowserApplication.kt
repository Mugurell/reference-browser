/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser

import android.app.Application
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.DelicateCoroutinesApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import mozilla.components.browser.icons.BrowserIcons
import mozilla.components.browser.session.storage.SessionStorage
import mozilla.components.browser.state.action.SystemAction
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.Engine
import mozilla.components.concept.engine.webextension.isUnsupported
import mozilla.components.concept.fetch.Client
import mozilla.components.concept.push.PushProcessor
import mozilla.components.feature.addons.AddonManager
import mozilla.components.feature.addons.migration.SupportedAddonsChecker
import mozilla.components.feature.addons.update.AddonUpdater
import mozilla.components.feature.addons.update.GlobalAddonDependencyProvider
import mozilla.components.feature.prompts.file.FileUploadsDirCleaner
import mozilla.components.lib.crash.CrashReporter
import mozilla.components.support.AppServicesInitializer
import mozilla.components.support.base.log.Log
import mozilla.components.support.base.log.logger.Logger
import mozilla.components.support.base.log.sink.AndroidLogSink
import mozilla.components.support.ktx.android.content.isMainProcess
import mozilla.components.support.ktx.android.content.runOnlyInMainProcess
import mozilla.components.support.rusthttp.RustHttpConfig
import mozilla.components.support.webextensions.WebExtensionSupport
import org.mozilla.reference.browser.components.Analytics
import org.mozilla.reference.browser.components.BackgroundServices
import org.mozilla.reference.browser.components.Push
import org.mozilla.reference.browser.components.UseCases
import org.mozilla.reference.browser.push.PushFxaIntegration
import org.mozilla.reference.browser.push.WebPushEngineIntegration
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import mozilla.components.support.AppServicesInitializer.Config as AppServicesConfig

@HiltAndroidApp
open class BrowserApplication : Application() {
    @Inject internal lateinit var browserStore: Lazy<BrowserStore>
    @Inject internal lateinit var httpClient: Lazy<Client>
    @Inject internal lateinit var engine: Lazy<Engine>
    @Inject internal lateinit var useCases: Lazy<UseCases>
    @Inject internal lateinit var backgroundServices: Lazy<BackgroundServices>
    @Inject internal lateinit var addonManager: Lazy<AddonManager>
    @Inject internal lateinit var addonUpdater: Lazy<AddonUpdater>
    @Inject internal lateinit var supportedAddonsChecker: Lazy<SupportedAddonsChecker>
    @Inject internal lateinit var analytics: Lazy<Analytics>
    @Inject internal lateinit var push: Lazy<Push>
    @Inject internal lateinit var fileUploadsDirCleaner: Lazy<FileUploadsDirCleaner>
    @Inject internal lateinit var icons: Lazy<BrowserIcons>
    @Inject internal lateinit var sessionStorage: Lazy<SessionStorage>

    override fun onCreate() {
        super.onCreate()

        setupCrashReporting(this, analytics.get().crashReporter)

        AppServicesInitializer.init(
            AppServicesConfig(analytics.get().crashReporter),
        )
        RustHttpConfig.setClient(lazy { httpClient.get() })

        Log.addSink(AndroidLogSink())

        if (!isMainProcess()) {
            // If this is not the main process then do not continue with the initialization here. Everything that
            // follows only needs to be done in our app's main process and should not be done in other processes like
            // a GeckoView child process or the crash handling process. Most importantly we never want to end up in a
            // situation where we create a GeckoRuntime from the Gecko child process (
            return
        }

        engine.get().warmUp()

        restoreBrowserState()

        GlobalAddonDependencyProvider.initialize(
            addonManager.get(),
            addonUpdater.get(),
        )
        WebExtensionSupport.initialize(
            runtime = engine.get(),
            store = browserStore.get(),
            onNewTabOverride = { _, engineSession, url ->
                val tabId = useCases.get().tabsUseCases.addTab(
                    url = url,
                    selectTab = true,
                    engineSession = engineSession,
                )
                tabId
            },
            onCloseTabOverride = { _, sessionId ->
                useCases.get().tabsUseCases.removeTab(sessionId)
            },
            onSelectTabOverride = { _, sessionId ->
                useCases.get().tabsUseCases.selectTab(sessionId)
            },
            onExtensionsLoaded = { extensions ->
                addonUpdater.get().registerForFutureUpdates(extensions)

                val checker = supportedAddonsChecker
                val hasUnsupportedAddons = extensions.any { it.isUnsupported() }
                if (hasUnsupportedAddons) {
                    checker.get().registerForChecks()
                } else {
                    // As checks are a persistent subscriptions, we have to make sure
                    // we remove any previous subscriptions.
                    checker.get().unregisterForChecks()
                }
            },
            onUpdatePermissionRequest = addonUpdater.get()::onUpdatePermissionRequest,
        )

        push.get().feature?.let {
            Logger.info("AutoPushFeature is configured, initializing it...")

            PushProcessor.install(it)

            // WebPush integration to observe and deliver push messages to engine.
            WebPushEngineIntegration(engine.get(), it).start()

            // Perform a one-time initialization of the account manager if a message is received.
            PushFxaIntegration(it, lazy { backgroundServices.get().accountManager }).launch()

            // Initialize the push feature and service.
            it.initialize()
        }
        @OptIn(DelicateCoroutinesApi::class)
        GlobalScope.launch(Dispatchers.IO) {
            fileUploadsDirCleaner.get().cleanUploadsDirectory()
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        runOnlyInMainProcess {
            browserStore.get().dispatch(SystemAction.LowMemoryAction(level))
            icons.get().onTrimMemory(level)
        }
    }

    @OptIn(DelicateCoroutinesApi::class)
    private fun restoreBrowserState() =
        GlobalScope.launch(Dispatchers.Main) {
        useCases.get().tabsUseCases.restore(sessionStorage.get())

        // Now that we have restored our previous state (if there's one) let's setup auto saving the state while
        // the app is used.
        sessionStorage
            .get()
            .autoSave(browserStore.get())
            .periodicallyInForeground(interval = 30, unit = TimeUnit.SECONDS)
            .whenGoingToBackground()
            .whenSessionsChange()
    }

    companion object {
        const val NON_FATAL_CRASH_BROADCAST = "org.mozilla.reference.browser"
    }
}

private fun setupCrashReporting(
    application: BrowserApplication,
    crashReporter: CrashReporter,
) {
    crashReporter.install(application)
}
