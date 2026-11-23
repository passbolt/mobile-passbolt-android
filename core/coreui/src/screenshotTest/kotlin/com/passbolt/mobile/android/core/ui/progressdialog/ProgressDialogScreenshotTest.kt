package com.passbolt.mobile.android.core.ui.progressdialog

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.android.tools.screenshot.PreviewTest
import com.passbolt.mobile.android.core.ui.screenshot.PassboltPreviewWrapper

private const val DIALOG_WIDTH_DP = 320

@PreviewTest
@Preview(showBackground = true)
@PreviewWrapper(PassboltPreviewWrapper::class)
@Composable
fun ProgressDialogScreenshot() {
    ProgressDialogContent(message = null)
}

@PreviewTest
@Preview(showBackground = true)
@PreviewWrapper(PassboltPreviewWrapper::class)
@Composable
fun ProgressDialogWithMessageScreenshot() {
    ProgressDialogContent(message = "Saving passkey")
}

@PreviewTest
@Preview(showBackground = true, widthDp = DIALOG_WIDTH_DP)
@PreviewWrapper(PassboltPreviewWrapper::class)
@Composable
fun ProgressDialogLongMessageScreenshot() {
    ProgressDialogContent(
        message = "Saving the passkey to Passbolt and waiting for the server to confirm the new resource",
    )
}

@PreviewTest
@Preview(showBackground = true, uiMode = UI_MODE_NIGHT_YES)
@PreviewWrapper(PassboltPreviewWrapper::class)
@Composable
fun ProgressDialogWithMessageDarkThemeScreenshot() {
    ProgressDialogContent(message = "Saving passkey")
}
