package com.passbolt.mobile.android.core.navigation.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.rememberResultEventBus
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.passbolt.mobile.android.core.navigation.ActivityIntents
import com.passbolt.mobile.android.core.navigation.AppContext
import com.passbolt.mobile.android.core.navigation.compose.keys.AuthenticationNavigationKey.AccountsList
import com.passbolt.mobile.android.core.navigation.compose.keys.AuthenticationNavigationKey.Auth
import org.koin.compose.koinInject

@Composable
fun AuthenticationNavigation(
    authConfig: ActivityIntents.AuthConfig,
    appContext: AppContext,
    skipAccountsList: Boolean,
    initialUserId: String?,
    navigator: AppNavigator = koinInject(),
) {
    val resultBus = rememberResultEventBus()
    val authParams = remember { AuthenticationParams(authConfig, appContext) }

    val initialKeys: Array<NavKey> =
        when {
            skipAccountsList && initialUserId != null -> arrayOf(Auth(initialUserId))
            initialUserId != null -> arrayOf(AccountsList, Auth(initialUserId))
            else -> arrayOf(AccountsList)
        }

    @Suppress("SpreadOperator")
    rememberNavBackStack(*initialKeys).let { backstack ->
        navigator.backStack = backstack
    }

    val featureModulesNavigation = injectFeatureModulesNavigation(NavigationHostFeatures.authentication)

    CompositionLocalProvider(
        LocalAuthenticationParams provides authParams,
    ) {
        NavDisplay(
            backStack = navigator.backStack,
            onBack = { navigator.navigateBack() },
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                    rememberResultEventBusNavEntryDecorator(resultBus),
                ),
            entryProvider = featureEntryProvider(featureModulesNavigation, unknownDestinationFallback(navigator)),
            transitionSpec = { horizontalSlideTransition },
            popTransitionSpec = { horizontalSlidePopTransition },
            predictivePopTransitionSpec = { horizontalSlidePopTransition },
        )
    }
}
