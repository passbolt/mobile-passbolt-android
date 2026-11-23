package com.passbolt.mobile.android.feature.main.mainscreen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import com.passbolt.mobile.android.core.compose.PassboltTheme
import com.passbolt.mobile.android.core.navigation.compose.AppNavigator
import com.passbolt.mobile.android.core.navigation.compose.BottomTab.HOME
import com.passbolt.mobile.android.core.navigation.compose.BottomTab.OTP
import com.passbolt.mobile.android.core.navigation.compose.BottomTab.SETTINGS
import com.passbolt.mobile.android.core.navigation.compose.OtpNavigation
import com.passbolt.mobile.android.core.navigation.compose.SettingsNavigation
import com.passbolt.mobile.android.core.navigation.compose.keys.HomeNavigationKey.Home
import com.passbolt.mobile.android.core.navigation.compose.keys.OtpNavigationKey.Otp
import com.passbolt.mobile.android.core.navigation.compose.keys.SettingsNavigationKey.SettingsMain
import com.passbolt.mobile.android.domain.accounts.AuthenticatedAccountFlow
import com.passbolt.mobile.android.feature.authentication.compose.AuthenticationHandler
import com.passbolt.mobile.android.feature.home.navigation.HomeTabContent
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.CloseChromeNativeAutofill
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.CloseCredentialProviderEncouragement
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.GoToCredentialProviderSettings
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.GoToSettings
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.TabSelected
import com.passbolt.mobile.android.feature.main.mainscreen.encouragements.chromenativeautofill.EncourageChromeNativeAutofillDialog
import com.passbolt.mobile.android.feature.main.mainscreen.encouragements.credentialprovider.EncourageCredentialProviderDialog
import kotlinx.coroutines.flow.map
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun MainScreen(
    modifier: Modifier = Modifier,
    mainViewModel: MainViewModel = koinViewModel(),
    appNavigator: AppNavigator = koinInject(),
    authenticatedAccountFlow: AuthenticatedAccountFlow = koinInject(),
) {
    val state by mainViewModel.viewState.collectAsStateWithLifecycle()
    val authenticatedAccount by authenticatedAccountFlow.authenticatedAccount.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    AuthenticationHandler()

    MainScreenEffects(
        sideEffect = mainViewModel.sideEffect,
        onIntent = mainViewModel::onIntent,
        snackbarHostState = snackbarHostState,
    )

    val isBottomNavVisible by remember {
        appNavigator.currentBackStackItem
            .map { key -> key?.let { BOTTOM_NAV_ROOT_TYPES.any { it.isInstance(key) } } ?: true }
    }.collectAsStateWithLifecycle(initialValue = true)

    PassboltTheme {
        Scaffold(
            modifier = modifier,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(
                    visible = isBottomNavVisible,
                    enter = slideInVertically { it },
                    exit = slideOutVertically { it },
                ) {
                    MainBottomNavigationBar(
                        selectedTab = state.selectedTab,
                        onTabSelect = { mainViewModel.onIntent(TabSelected(it)) },
                        isOtpTabVisible = state.bottomNavigationModel?.isOtpTabVisible ?: false,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier =
                    Modifier
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding),
            ) {
                key(authenticatedAccount) {
                    val tabStateHolder = rememberSaveableStateHolder()
                    CompositionLocalProvider(
                        LocalViewModelStoreOwner provides rememberViewModelStoreOwner(),
                    ) {
                        when (state.selectedTab) {
                            HOME -> tabStateHolder.SaveableStateProvider(HOME.name) { HomeTabContent() }
                            OTP -> tabStateHolder.SaveableStateProvider(OTP.name) { OtpNavigation() }
                            SETTINGS -> tabStateHolder.SaveableStateProvider(SETTINGS.name) { SettingsNavigation() }
                        }
                    }
                }
            }
        }

        if (state.showChromeNativeAutofillDialog) {
            EncourageChromeNativeAutofillDialog(
                onGoToChromeSettings = { mainViewModel.onIntent(GoToSettings) },
                onClose = { mainViewModel.onIntent(CloseChromeNativeAutofill) },
            )
        }

        if (state.showCredentialProviderDialog) {
            EncourageCredentialProviderDialog(
                isCredentialProviderPickerUsed = state.isCredentialProviderPickerUsed,
                onGoToSettings = { mainViewModel.onIntent(GoToCredentialProviderSettings) },
                onClose = { mainViewModel.onIntent(CloseCredentialProviderEncouragement) },
            )
        }
    }
}

private val BOTTOM_NAV_ROOT_TYPES =
    listOf(
        Home::class,
        Otp::class,
        SettingsMain::class,
    )
