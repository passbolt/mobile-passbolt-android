package com.passbolt.mobile.android.core.ui.progressdialog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.passbolt.mobile.android.core.ui.R

@Composable
fun ProgressDialog(
    isVisible: Boolean,
    message: String? = null,
) {
    if (isVisible) {
        Dialog(onDismissRequest = { /* Disable dismiss */ }) {
            ProgressDialogContent(message)
        }
    }
}

@Composable
fun ProgressDialogContent(
    message: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = colorResource(R.color.elevated_background),
    ) {
        if (message == null) {
            ProgressIndicator()
        } else {
            ProgressIndicatorWithMessage(message)
        }
    }
}

@Composable
private fun ProgressIndicator() {
    Box(
        modifier =
            Modifier
                .size(104.dp)
                .padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = colorResource(R.color.primary))
    }
}

@Composable
private fun ProgressIndicatorWithMessage(message: String) {
    Column(
        modifier =
            Modifier
                .widthIn(min = 104.dp)
                .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = colorResource(R.color.primary))
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colorResource(R.color.text_primary),
            textAlign = TextAlign.Center,
        )
    }
}
