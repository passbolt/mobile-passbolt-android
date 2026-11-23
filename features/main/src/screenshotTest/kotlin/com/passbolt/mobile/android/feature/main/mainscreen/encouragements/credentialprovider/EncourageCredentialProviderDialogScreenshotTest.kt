package com.passbolt.mobile.android.feature.main.mainscreen.encouragements.credentialprovider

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
fun EncourageCredentialProviderDialogScreenshot() {
    EncourageCredentialProviderContent(
        isCredentialProviderPickerUsed = false,
        onGoToSettings = {},
        onClose = {},
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun EncourageCredentialProviderDialogPickerScreenshot() {
    EncourageCredentialProviderContent(
        isCredentialProviderPickerUsed = true,
        onGoToSettings = {},
        onClose = {},
    )
}
