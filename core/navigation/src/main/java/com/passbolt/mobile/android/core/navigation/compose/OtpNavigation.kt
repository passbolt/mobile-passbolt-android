package com.passbolt.mobile.android.core.navigation.compose

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.result.rememberResultEventBus
import com.passbolt.mobile.android.core.navigation.compose.keys.OtpNavigationKey.Otp
import org.koin.compose.koinInject

@Composable
fun OtpNavigation(navigator: AppNavigator = koinInject()) {
    val resultBus = rememberResultEventBus()

    TabNavigationHost(
        initialKey = Otp,
        featureModulesNavigation = injectFeatureModulesNavigation(NavigationHostFeatures.otp),
        resultBus = resultBus,
        navigator = navigator,
    )
}
