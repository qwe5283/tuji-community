package com.xiaohongshu.app.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.ui.XhsIconButton
import com.xiaohongshu.app.core.ui.XhsPrimaryButton
import com.xiaohongshu.app.core.ui.XhsTextAction
import com.xiaohongshu.app.core.ui.XhsTopBar
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.di.appViewModel
import com.xiaohongshu.app.navigation.AppNavigator

@Composable
fun AuthRoute(navigator: AppNavigator) {
    val container = LocalAppContainer.current
    val vm: AuthViewModel = appViewModel { AuthViewModel(it.sessionManager, it.toastController) }
    val state by vm.state.collectAsStateWithLifecycle()

    val leave: () -> Unit = {
        if (!state.submitting) {
            container.loginGate.clear()
            navigator.back()
        }
    }

    val back: () -> Unit = {
        if (!state.submitting) {
            if (state.isRegister) vm.switchMode(AuthMode.Login) else leave()
        }
    }
    BackHandler { back() }

    AuthScreen(
        state = state,
        onUsernameChange = vm::updateUsername,
        onPasswordChange = vm::updatePassword,
        onNicknameChange = vm::updateNickname,
        onPhoneChange = vm::updatePhone,
        onSwitchMode = vm::switchMode,
        onBack = back,

        onSubmit = { vm.submit(onSuccess = navigator::popLogin) },

    )
}

@Composable
private fun AuthScreen(
    state: AuthUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onNicknameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onSwitchMode: (AuthMode) -> Unit,
    onBack: () -> Unit,
    onSubmit: () -> Unit,
) {
    AuthScaffold(

        topBar = {
            XhsTopBar(
                title = if (state.isRegister) RegisterTitle else LoginTitle,
                navigationIcon = {
                    XhsIconButton(
                        iconRes = R.drawable.ic_chevron_left,

                        onClick = onBack,
                        tint = if (state.submitting) XhsColor.Text3 else XhsColor.Text1,
                        contentDescription = "返回",
                    )
                },
            )
        },
    ) {
        AuthTextField(
            value = state.username,
            onValueChange = onUsernameChange,
            placeholder = if (state.isRegister) RegisterUsernamePlaceholder else UsernamePlaceholder,
            enabled = !state.submitting,
            keyboardType = KeyboardType.Text,
            imeAction = ImeAction.Next,
        )
        Spacer(modifier = Modifier.height(Dimens.s12))
        AuthTextField(
            value = state.password,
            onValueChange = onPasswordChange,
            placeholder = if (state.isRegister) RegisterPasswordPlaceholder else PasswordPlaceholder,
            enabled = !state.submitting,
            password = true, // PasswordVisualTransformation：掩码显示
            keyboardType = KeyboardType.Password,

            imeAction = if (state.isRegister) ImeAction.Next else ImeAction.Done,
        )

        if (state.isRegister) {
            Spacer(modifier = Modifier.height(Dimens.s12))
            AuthTextField(
                value = state.nickname,
                onValueChange = onNicknameChange,
                placeholder = NicknamePlaceholder,
                enabled = !state.submitting,
                imeAction = ImeAction.Next,
            )
            Spacer(modifier = Modifier.height(Dimens.s12))
            AuthTextField(
                value = state.phone,
                onValueChange = onPhoneChange,
                placeholder = PhonePlaceholder,
                enabled = !state.submitting,
                keyboardType = KeyboardType.Phone,
                imeAction = ImeAction.Done,
            )
        }

        Spacer(modifier = Modifier.height(Dimens.s24))

        XhsPrimaryButton(
            text = if (state.isRegister) RegisterLabel else LoginLabel,
            onClick = onSubmit,
            enabled = state.canSubmit,
            loading = state.submitting,
            loadingText = if (state.isRegister) RegisterSubmitLabel else LoginSubmitLabel,
            containerColor = XhsColor.Red,
        )

        Spacer(modifier = Modifier.height(Dimens.s16))
        AuthFooterLink(
            prefix = if (state.isRegister) RegisterSwitchPrefix else LoginSwitchPrefix,
            action = if (state.isRegister) RegisterSwitchAction else LoginSwitchAction,

            onClick = { onSwitchMode(if (state.isRegister) AuthMode.Login else AuthMode.Register) },
            enabled = !state.submitting,
        )
        Spacer(modifier = Modifier.height(Dimens.s32))
    }
}

@Composable
private fun AuthScaffold(
    topBar: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XhsColor.Bg)
            .imePadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            topBar()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
            ) {
                Spacer(modifier = Modifier.height(Dimens.s24))
                AuthLogoHeader()
                Spacer(modifier = Modifier.height(Dimens.s24))

                Column(
                    modifier = Modifier.padding(horizontal = Dimens.authPagePadding),
                    content = content,
                )
            }
        }
    }
}
