package com.passbolt.mobile.android.feature.authentication.mfa.yubikey

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.android.tools.screenshot.PreviewTest
import com.passbolt.mobile.android.core.ui.screenshot.PassboltEdgeToEdgePreviewWrapper

private const val SCREEN_WIDTH_DP = 360
private const val SCREEN_HEIGHT_DP = 800

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun ScanYubikeyScreenScreenshot() {
    ScanYubikeyScreen(
        state = ScanYubikeyState(),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun ScanYubikeyScreenOtherProviderScreenshot() {
    ScanYubikeyScreen(
        state = ScanYubikeyState(hasOtherProvider = true),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun ScanYubikeyScreenRememberMeOffScreenshot() {
    ScanYubikeyScreen(
        state = ScanYubikeyState(rememberMe = false),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP, uiMode = UI_MODE_NIGHT_YES)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun ScanYubikeyScreenDarkThemeScreenshot() {
    ScanYubikeyScreen(
        state = ScanYubikeyState(hasOtherProvider = true),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
    )
}
