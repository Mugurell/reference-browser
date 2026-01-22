/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.reference.browser.browser

import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import dagger.Lazy
import dagger.hilt.android.AndroidEntryPoint
import mozilla.components.browser.icons.BrowserIcons
import mozilla.components.browser.toolbar.BrowserToolbar
import mozilla.components.concept.engine.EngineView
import mozilla.components.concept.engine.manifest.WebAppManifest
import mozilla.components.feature.customtabs.CustomTabWindowFeature
import mozilla.components.feature.customtabs.store.CustomTabsServiceStore
import mozilla.components.feature.pwa.ext.getWebAppManifest
import mozilla.components.feature.pwa.ext.putWebAppManifest
import mozilla.components.feature.pwa.feature.WebAppActivityFeature
import mozilla.components.feature.pwa.feature.WebAppHideToolbarFeature
import mozilla.components.feature.pwa.feature.WebAppSiteControlsFeature
import mozilla.components.feature.tabs.CustomTabsUseCases
import mozilla.components.support.base.feature.UserInteractionHandler
import mozilla.components.support.base.feature.ViewBoundFeatureWrapper
import mozilla.components.support.ktx.android.arch.lifecycle.addObservers
import mozilla.components.support.utils.ext.getParcelableArrayListCompat
import org.mozilla.reference.browser.R
import javax.inject.Inject

/**
 * Fragment used for browsing within an external app, such as for custom tabs and PWAs.
 */
@AndroidEntryPoint
class ExternalAppBrowserFragment :
    BaseBrowserFragment(),
    UserInteractionHandler {
    @Inject internal lateinit var customTabsStore: Lazy<CustomTabsServiceStore>
    @Inject internal lateinit var customTabsUseCases: Lazy<CustomTabsUseCases>
    @Inject internal lateinit var icons: Lazy<BrowserIcons>
    private val customTabsIntegration = ViewBoundFeatureWrapper<CustomTabsIntegration>()
    private val windowFeature = ViewBoundFeatureWrapper<CustomTabWindowFeature>()
    private val hideToolbarFeature = ViewBoundFeatureWrapper<WebAppHideToolbarFeature>()

    override val shouldUseComposeUI: Boolean = false

    private val toolbar: BrowserToolbar
        get() = requireView().findViewById(R.id.toolbar)
    private val engineView: EngineView
        get() = requireView().findViewById<View>(R.id.engineView) as EngineView

    private val manifest: WebAppManifest?
        get() = arguments?.getWebAppManifest()
    private val trustedScopes: List<Uri>
        get() = arguments?.getParcelableArrayListCompat(ARG_TRUSTED_SCOPES, Uri::class.java).orEmpty()

    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        super.onViewCreated(view, savedInstanceState)

        val manifest = this.manifest
        val sessionId = this.sessionId

        customTabsIntegration.set(
            feature = CustomTabsIntegration(
                requireContext(),
                browserStore.get(),
                toolbar,
                engineView,
                sessionUseCases.get(),
                customTabsUseCases.get(),
                sessionId!!,
                activity,
            ),
            owner = this,
            view = view,
        )

        windowFeature.set(
            feature = CustomTabWindowFeature(
                requireActivity(),
                browserStore.get(),
                sessionId,
            ),
            owner = this,
            view = view,
        )

        hideToolbarFeature.set(
            feature = WebAppHideToolbarFeature(
                browserStore.get(),
                customTabsStore.get(),
                sessionId,
                manifest,
            ) { toolbarVisible ->
                toolbar.isVisible = toolbarVisible
                webAppToolbarShouldBeVisible = toolbarVisible
                if (!toolbarVisible) engineView.setDynamicToolbarMaxHeight(0)
            },
            owner = this,
            view = toolbar,
        )

        if (manifest != null) {
            val activity = requireActivity()

            activity.lifecycle.addObservers(
                WebAppActivityFeature(
                    activity,
                    icons.get(),
                    manifest,
                ),
                WebAppSiteControlsFeature(
                    applicationContext = requireContext().applicationContext,
                    store = browserStore.get(),
                    reloadUrlUseCase = sessionUseCases.get().reload,
                    sessionId = sessionId,
                    manifest = manifest,
                    notificationsDelegate = notificationsDelegate.get(),
                ),
            )
        }
    }

    /**
     * Calls [onBackPressed] for features in the base class first,
     * before trying to call the custom tab [UserInteractionHandler].
     */
    override fun onBackPressed(): Boolean = super.onBackPressed() || customTabsIntegration.onBackPressed()

    companion object {
        private const val ARG_TRUSTED_SCOPES = "org.mozilla.samples.browser.TRUSTED_SCOPES"

        fun create(
            sessionId: String,
            manifest: WebAppManifest?,
            trustedScopes: List<Uri>,
        ) = ExternalAppBrowserFragment().apply {
            arguments = Bundle().apply {
                putSessionId(sessionId)
                putWebAppManifest(manifest)
                putParcelableArrayList(ARG_TRUSTED_SCOPES, ArrayList(trustedScopes))
            }
        }
    }
}
