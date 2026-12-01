package com.passbolt.mobile.android.feature.authentication.mfa.totp

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.android.tools.screenshot.PreviewTest
import com.passbolt.mobile.android.core.ui.screenshot.PassboltEdgeToEdgePreviewWrapper
import com.passbolt.mobile.android.feature.authentication.mfa.totp.EnterTotpState.OtpTextColor.ERROR
import com.passbolt.mobile.android.feature.authentication.mfa.totp.compose.DigitsOnlySanitizer
import com.passbolt.mobile.android.feature.authentication.mfa.totp.compose.rememberPinInputState

private const val SCREEN_WIDTH_DP = 360
private const val SCREEN_HEIGHT_DP = 800

private const val OTP_LENGTH = 6
private const val PARTIAL_OTP = "12"
private const val COMPLETE_OTP = "123456"

private val digitsOnlySanitizer = DigitsOnlySanitizer(maxLength = OTP_LENGTH)

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun EnterTotpScreenScreenshot() {
    EnterTotpScreen(
        state = EnterTotpState(),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
        pinInputState = rememberPinInputState(initialValue = PARTIAL_OTP, sanitizer = digitsOnlySanitizer),
        isImeVisible = false,
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun EnterTotpScreenOtherProviderScreenshot() {
    EnterTotpScreen(
        state = EnterTotpState(hasOtherProvider = true),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
        pinInputState = rememberPinInputState(initialValue = PARTIAL_OTP, sanitizer = digitsOnlySanitizer),
        isImeVisible = false,
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun EnterTotpScreenRememberMeOffScreenshot() {
    EnterTotpScreen(
        state = EnterTotpState(rememberMe = false),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
        pinInputState = rememberPinInputState(initialValue = PARTIAL_OTP, sanitizer = digitsOnlySanitizer),
        isImeVisible = false,
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun EnterTotpScreenImeVisibleScreenshot() {
    EnterTotpScreen(
        state = EnterTotpState(hasOtherProvider = true),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
        pinInputState = rememberPinInputState(initialValue = PARTIAL_OTP, sanitizer = digitsOnlySanitizer),
        isImeVisible = true,
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun EnterTotpScreenWrongCodeScreenshot() {
    EnterTotpScreen(
        state = EnterTotpState(otpTextColor = ERROR),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
        pinInputState = rememberPinInputState(initialValue = COMPLETE_OTP, sanitizer = digitsOnlySanitizer),
        isImeVisible = false,
    )
}

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP, uiMode = UI_MODE_NIGHT_YES)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun EnterTotpScreenDarkThemeScreenshot() {
    EnterTotpScreen(
        state = EnterTotpState(hasOtherProvider = true),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
        pinInputState = rememberPinInputState(initialValue = PARTIAL_OTP, sanitizer = digitsOnlySanitizer),
        isImeVisible = false,
    )
}
