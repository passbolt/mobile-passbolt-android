package com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.android.tools.screenshot.PreviewTest
import com.passbolt.mobile.android.core.ui.screenshot.PassboltEdgeToEdgePreviewWrapper

private const val SCREEN_WIDTH_DP = 360
private const val TALL_SCREEN_HEIGHT_DP = 1400

@Composable
private fun AutofillSettingsScreenUnderTest(state: AutofillSettingsState) {
    AutofillSettingsScreen(
        state = state,
        snackbarHostState = SnackbarHostState(),
        onIntent = {},
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = TALL_SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun AutofillSettingsScreenCredentialProviderCheckedScreenshot() {
    AutofillSettingsScreenUnderTest(
        state =
            AutofillSettingsState(
                isNativeAutofillChecked = true,
                isChromeNativeAutofillChecked = true,
                isChromeNativeAutofillEnabled = true,
                isCredentialProviderSupported = true,
                isCredentialProviderChecked = true,
            ),
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = TALL_SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun AutofillSettingsScreenAutofillWithoutCredentialProviderScreenshot() {
    AutofillSettingsScreenUnderTest(
        state =
            AutofillSettingsState(
                isNativeAutofillChecked = true,
                isChromeNativeAutofillChecked = true,
                isChromeNativeAutofillEnabled = true,
                isCredentialProviderSupported = true,
            ),
    )
}
