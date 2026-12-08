package com.saveforlater.app

import com.saveforlater.app.R
import com.saveforlater.app.util.s

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import com.saveforlater.app.ui.components.LocalPrivacy
import com.saveforlater.app.ui.components.PrivacyUi
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import com.saveforlater.app.widget.WidgetLinks
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.saveforlater.app.data.ThemeMode
import com.saveforlater.app.ui.collection.CollectionScreen
import com.saveforlater.app.ui.collection.CollectionViewModel
import com.saveforlater.app.ui.components.LocalOverlayHost
import com.saveforlater.app.ui.components.OverlayHost
import com.saveforlater.app.ui.components.OverlayLayers
import com.saveforlater.app.ui.home.HomeScreen
import com.saveforlater.app.ui.home.HomeViewModel
import com.saveforlater.app.ui.item.ItemScreen
import com.saveforlater.app.ui.item.ItemViewModel
import com.saveforlater.app.ui.lock.LockScreen
import com.saveforlater.app.ui.search.SearchScreen
import com.saveforlater.app.ui.search.SearchViewModel
import com.saveforlater.app.ui.settings.HowToScreen
import com.saveforlater.app.ui.settings.LanguageScreen
import com.saveforlater.app.ui.settings.SettingsScreen
import com.saveforlater.app.ui.settings.SettingsViewModel
import com.saveforlater.app.ui.components.SyncPullRefresh
import com.saveforlater.app.ui.components.UpdatePrompt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import com.saveforlater.app.ui.theme.SaveForLaterTheme

private object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val HOWTO = "howto"
    const val LANGUAGE = "language"
    const val CLOUD = "cloud"
    const val COLLECTION = "collection/{id}"
    const val ITEM = "item/{id}"
    const val SEARCH = "search"
    fun collection(id: String) = "collection/$id"
    fun item(id: String) = "item/$id"
}

/**
 * Navigation guards. A fast double tap on a back arrow used to pop the whole back stack and leave
 * a blank NavHost; these only act while the current screen is fully resumed and a screen below exists.
 */
private const val SLIDE_MS = 240

/** The home screen, the search, or one save or collection by its id. */
private val WIDGET_TARGET = Regex("home|search|(item|collection)/[A-Za-z0-9-]+")

private fun NavController.isSettled() = currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED

private fun NavController.safeBack() {
    if (isSettled() && previousBackStackEntry != null) popBackStack()
}

private fun NavController.safeNavigate(route: String) {
    if (isSettled()) navigate(route) { launchSingleTop = true }
}

/** FragmentActivity (a ComponentActivity) because the system biometric prompt needs one. */
class MainActivity : FragmentActivity() {

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.saveforlater.app.util.AppText.wrap(newBase))
    }


    /** False after the app leaves the screen: with the app lock on, the user must authenticate again. */
    private var unlocked by mutableStateOf(false)

    /** The prompt opens by itself once per time the app comes to the foreground; the Unlock button asks again. */
    private var autoPrompted = false

    /** Where a tapped widget wants to go; the screens take it and set it back to null. */
    private var widgetTarget by mutableStateOf<String?>(null)

    /** Reads the target of a widget tap, accepting only the addresses the widgets make. */
    private fun takeWidgetTarget(intent: android.content.Intent?) {
        // Coming back from the recent apps list must not jump to an old target again.
        if (intent == null || intent.flags and android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val target = intent.getStringExtra(WidgetLinks.EXTRA_OPEN) ?: return
        if (WIDGET_TARGET.matches(target)) widgetTarget = target
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        takeWidgetTarget(intent)
    }

    /** Opening the app looks for a new version, at most once a day (see Updates). */
    override fun onStart() {
        super.onStart()
        val container = (application as SaveForLaterApp).container
        container.appScope.launch { container.updates.checkOnOpen() }
    }

    override fun onStop() {
        super.onStop()
        unlocked = false
        autoPrompted = false
        (application as SaveForLaterApp).container.privacy.unlocked.value = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) takeWidgetTarget(intent)
        val container = (application as SaveForLaterApp).container
        setContent {
            val themeMode by container.preferences.themeMode.collectAsStateWithLifecycle()
            val haptics by container.preferences.haptics.collectAsStateWithLifecycle()
            val appLock by container.preferences.appLock.collectAsStateWithLifecycle()
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SaveForLaterTheme(darkTheme = dark, hapticsEnabled = haptics) {
                val nav = rememberNavController()
                val overlays = remember { OverlayHost() }
                val idArg = listOf(navArgument("id") { type = NavType.StringType })

                val privacyClosed by container.privacy.closed.collectAsStateWithLifecycle(initialValue = true)
                val privacyUi = PrivacyUi(
                    closed = privacyClosed,
                    appLockOn = appLock,
                    canAuthenticate = ::canUseAppLock,
                    authenticate = ::authenticate,
                    unlock = { authenticate(s(R.string.unlock_private_collections)) { container.privacy.unlocked.value = true } },
                )
                CompositionLocalProvider(LocalOverlayHost provides overlays, LocalPrivacy provides privacyUi) {
                    // Pulling down on any screen looks for a new version of the app and, when an account is
                    // connected, syncs with the cloud.
                    val onRefresh: suspend () -> Unit = {
                        coroutineScope {
                            launch { container.updates.check() }
                            launch { container.autoSync.refresh() }
                        }
                    }
                    SyncPullRefresh(onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = nav,
                            startDestination = Routes.HOME,
                            // A screen slides in from the right over the one below, which moves back a little; going back
                            // does the reverse. Short, so opening a screen never feels slow.
                            enterTransition = { slideInHorizontally(tween(SLIDE_MS, easing = FastOutSlowInEasing)) { it } },
                            exitTransition = { slideOutHorizontally(tween(SLIDE_MS, easing = FastOutSlowInEasing)) { -it / 4 } + fadeOut(tween(SLIDE_MS)) },
                            popEnterTransition = { slideInHorizontally(tween(SLIDE_MS, easing = FastOutSlowInEasing)) { -it / 4 } + fadeIn(tween(SLIDE_MS)) },
                            popExitTransition = { slideOutHorizontally(tween(SLIDE_MS, easing = FastOutSlowInEasing)) { it } },
                        ) {
                            composable(Routes.HOME) {
                                val vm: HomeViewModel = viewModel(
                                    factory = viewModelFactory { initializer { HomeViewModel(container.repository, container.preferences) } },
                                )
                                HomeScreen(
                                    vm,
                                    onOpenCollection = { nav.safeNavigate(Routes.collection(it)) },
                                    onOpenSettings = { nav.safeNavigate(Routes.SETTINGS) },
                                    onOpenSearch = { nav.safeNavigate(Routes.SEARCH) },
                                )
                            }
                            composable(Routes.SEARCH) {
                                val vm: SearchViewModel = viewModel(
                                    factory = viewModelFactory { initializer { SearchViewModel(container.repository, container.privacy.closed) } },
                                )
                                SearchScreen(
                                    vm,
                                    onBack = { nav.safeBack() },
                                    onOpenCollection = { nav.safeNavigate(Routes.collection(it)) },
                                    onOpenItem = { nav.safeNavigate(Routes.item(it)) },
                                )
                            }
                            composable(Routes.SETTINGS) {
                                val vm: SettingsViewModel = viewModel(
                                    factory = viewModelFactory {
                                        initializer { SettingsViewModel(container.repository, container.preferences, container.backup) }
                                    },
                                )
                                SettingsScreen(
                                    vm,
                                    onBack = { nav.safeBack() },
                                    onOpenHowTo = { nav.safeNavigate(Routes.HOWTO) },
                                    onCheckUpdates = container.updates::check,
                                    onOpenLanguage = { nav.safeNavigate(Routes.LANGUAGE) },
                                    onOpenCloud = { nav.safeNavigate(Routes.CLOUD) },
                                    canUseAppLock = ::canUseAppLock,
                                    onAppLockChange = { enable -> changeAppLock(enable) },
                                )
                            }
                            composable(Routes.HOWTO) {
                                HowToScreen(onBack = { nav.safeBack() })
                            }
                            composable(Routes.CLOUD) {
                                val vm: com.saveforlater.app.ui.settings.CloudSyncViewModel = viewModel(
                                    factory = viewModelFactory {
                                        initializer {
                                            com.saveforlater.app.ui.settings.CloudSyncViewModel(
                                                container.driveAuth, container.driveApi, container.sync.deviceId, container.syncEngine, container.appScope, container.preferences,
                                            )
                                        }
                                    },
                                )
                                com.saveforlater.app.ui.settings.CloudSyncScreen(vm, onBack = { nav.safeBack() })
                            }
                            composable(Routes.LANGUAGE) {
                                val language by container.preferences.language.collectAsStateWithLifecycle()
                                LanguageScreen(
                                    selected = language,
                                    onSelect = { code ->
                                        if (code != language) {
                                            container.preferences.setLanguage(code)
                                            // Names of system collections follow the language, then the screens are rebuilt in it.
                                            container.repository.renameUnsorted(com.saveforlater.app.util.AppText.contextFor(this@MainActivity, code).getString(R.string.unsorted))
                                            recreate()
                                        }
                                    },
                                    onBack = { nav.safeBack() },
                                )
                            }
                            composable(Routes.COLLECTION, arguments = idArg) {
                                val vm: CollectionViewModel = viewModel(
                                    factory = viewModelFactory {
                                        initializer {
                                            CollectionViewModel(container.repository, container.preferences, createSavedStateHandle())
                                        }
                                    },
                                )
                                CollectionScreen(
                                    vm,
                                    onBack = { nav.safeBack() },
                                    onOpenItem = { nav.safeNavigate(Routes.item(it)) },
                                )
                            }
                            composable(Routes.ITEM, arguments = idArg) {
                                val vm: ItemViewModel = viewModel(
                                    factory = viewModelFactory {
                                        initializer { ItemViewModel(container.repository, createSavedStateHandle()) }
                                    },
                                )
                                ItemScreen(vm, onBack = { nav.safeBack() })
                            }
                        }

                        UpdatePrompt(container.updates)
                        OverlayLayers(overlays)

                        // After the screens exist: go where the widget asked, starting again from the home screen.
                        LaunchedEffect(widgetTarget) {
                            val target = widgetTarget ?: return@LaunchedEffect
                            nav.popBackStack(Routes.HOME, inclusive = false)
                            if (target != WidgetLinks.HOME) nav.navigate(target) { launchSingleTop = true }
                            widgetTarget = null
                        }

                        // Drawn last and opaque, so nothing of the app shows (or can be touched) while locked.
                        if (appLock && !unlocked) {
                            LockScreen(
                                onAutoPrompt = {
                                    if (!autoPrompted) {
                                        autoPrompted = true
                                        authenticate(s(R.string.unlock_the_app)) { unlocked = true }
                                    }
                                },
                                onUnlockClick = { authenticate(s(R.string.unlock_the_app)) { unlocked = true } },
                            )
                        }
                    }
                }
            }
        }
    }

    /** The strongest check this phone offers: biometrics or screen lock, else screen lock only, else biometrics only. */
    private fun pickAuthenticators(): Int? {
        val manager = BiometricManager.from(this)
        return listOf(BIOMETRIC_WEAK or DEVICE_CREDENTIAL, DEVICE_CREDENTIAL, BIOMETRIC_WEAK)
            .firstOrNull { manager.canAuthenticate(it) == BiometricManager.BIOMETRIC_SUCCESS }
    }

    private fun canUseAppLock(): Boolean = pickAuthenticators() != null

    /** Turning the lock on or off also needs the user's fingerprint or screen lock, so nobody else can change it. */
    private fun changeAppLock(enable: Boolean) {
        authenticate(if (enable) s(R.string.turn_on_the_app_lock) else s(R.string.turn_off_the_app_lock)) {
            (application as SaveForLaterApp).container.preferences.setAppLock(enable)
            // The user has just proven who they are: do not lock them out of the screen they are on.
            unlocked = true
        }
    }

    private fun authenticate(title: String, onSuccess: () -> Unit) {
        val authenticators = pickAuthenticators() ?: return
        val prompt = BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setAllowedAuthenticators(authenticators)
            .apply {
                // A negative button is only allowed (and needed) when the screen lock is not offered.
                if (authenticators and DEVICE_CREDENTIAL == 0) setNegativeButtonText(s(R.string.cancel))
            }
            .build()
        prompt.authenticate(info)
    }
}
