package com.passbolt.mobile.android.permissions.confirmpermissions

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewWrapper
import com.android.tools.screenshot.PreviewTest
import com.passbolt.mobile.android.core.ui.screenshot.PassboltEdgeToEdgePreviewWrapper
import com.passbolt.mobile.android.ui.GroupModel
import com.passbolt.mobile.android.ui.PermissionModelUi.GroupPermissionModel
import com.passbolt.mobile.android.ui.PermissionModelUi.UserPermissionModel
import com.passbolt.mobile.android.ui.ResourcePermission.OWNER
import com.passbolt.mobile.android.ui.ResourcePermission.READ
import com.passbolt.mobile.android.ui.UserWithAvatar

private const val SCREEN_WIDTH_DP = 360
private const val SCREEN_HEIGHT_DP = 800

private val groupPermission =
    GroupPermissionModel(
        permission = READ,
        permissionId = "permission-1",
        group =
            GroupModel(
                groupId = "group-1",
                groupName = "Engineering",
            ),
    )

private val ownerPermission =
    UserPermissionModel(
        permission = OWNER,
        permissionId = "permission-2",
        user =
            UserWithAvatar(
                userId = "user-1",
                firstName = "Ada",
                lastName = "Lovelace",
                userName = "ada@passbolt.com",
                isDisabled = false,
                avatarUrl = null,
            ),
    )

private val recipientPermission =
    UserPermissionModel(
        permission = READ,
        permissionId = "permission-3",
        user =
            UserWithAvatar(
                userId = "user-2",
                firstName = "Betty",
                lastName = "Holberton",
                userName = "betty@passbolt.com",
                isDisabled = false,
                avatarUrl = null,
            ),
    )

@PreviewTest
@Preview(showBackground = true, widthDp = SCREEN_WIDTH_DP, heightDp = SCREEN_HEIGHT_DP)
@PreviewWrapper(PassboltEdgeToEdgePreviewWrapper::class)
@Composable
fun ConfirmPermissionsScreenPasskeyShareWarningScreenshot() {
    ConfirmPermissionsScreen(
        state =
            ConfirmPermissionsState(
                permissions = listOf(groupPermission, ownerPermission, recipientPermission),
                passkeyRelyingPartyId = "example.com",
            ),
        onIntent = {},
        snackbarHostState = SnackbarHostState(),
    )
}
