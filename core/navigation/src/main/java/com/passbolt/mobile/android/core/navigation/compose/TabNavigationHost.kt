package com.passbolt.mobile.android.core.navigation.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.ResultEventBus
import androidx.navigation3.runtime.result.rememberResultEventBus
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.passbolt.mobile.android.core.navigation.compose.base.FeatureModuleNavigation
import org.koin.compose.koinInject

@Composable
fun TabNavigationHost(
    initialKey: NavKey,
    featureModulesNavigation: Set<FeatureModuleNavigation>,
    resultBus: ResultEventBus = rememberResultEventBus(),
    additionalProviders: Array<ProvidedValue<*>> = emptyArray(),
    navigator: AppNavigator = koinInject(),
) {
    rememberNavBackStack(initialKey).let { backstack ->
        navigator.setActiveBackStack(backstack)
    }

    LaunchedEffect(Unit) {
        navigator.consumePendingNavigation()?.let { pendingKey ->
            navigator.navigateToKey(pendingKey)
        }
    }

    @Suppress("SpreadOperator")
    CompositionLocalProvider(
        *additionalProviders,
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
