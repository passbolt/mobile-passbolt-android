package com.passbolt.mobile.android.core.ui.switch

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.android.tools.screenshot.PreviewTest
import com.passbolt.mobile.android.core.ui.screenshot.PassboltEdgeToEdgePreviewWrapper

private const val NARROW_CONTAINER_WIDTH_DP = 320

@PreviewTest
@Preview(showBackground = true)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun TextSwitchCheckedScreenshot() {
    TextSwitch(
        text = "Include symbols",
        isChecked = true,
        onCheckedChange = {},
    )
}

@PreviewTest
@Preview(showBackground = true)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun TextSwitchUncheckedScreenshot() {
    TextSwitch(
        text = "Include symbols",
        isChecked = false,
        onCheckedChange = {},
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = NARROW_CONTAINER_WIDTH_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun TextSwitchLongTextScreenshot() {
    TextSwitch(
        text = "Remember this device for the next thirty days",
        isChecked = true,
        onCheckedChange = {},
    )
}
