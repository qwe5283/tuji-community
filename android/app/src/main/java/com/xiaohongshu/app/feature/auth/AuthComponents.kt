package com.xiaohongshu.app.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.xiaohongshu.app.R
import com.xiaohongshu.app.core.design.Dimens
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsType
import com.xiaohongshu.app.core.ui.XhsCheckCircle
import com.xiaohongshu.app.core.ui.XhsDivider

internal const val LoginTagline = "图文社区 · 分享生活"

internal const val LoginSuccessToast = "登录成功"

internal const val RegisterSuccessToast = "注册成功，请登录"

internal const val UsernamePlaceholder = "请输入用户名"

internal const val PasswordPlaceholder = "请输入密码"

internal const val LoginLabel = "登录"

internal const val LoginSubmitLabel = "登录中..."

internal const val RegisterLabel = "注册"

internal const val RegisterSubmitLabel = "注册中..."

internal const val RegisterTitle = "注册图记"
internal const val LoginTitle = "登录图记"

internal const val RegisterUsernamePlaceholder = "设置用户名（3-20字符）*"
internal const val RegisterPasswordPlaceholder = "设置密码（6-20字符）*"
internal const val NicknamePlaceholder = "昵称（选填）"
internal const val PhonePlaceholder = "手机号（选填）"

internal const val LoginSwitchPrefix = "没有账号？"
internal const val LoginSwitchAction = "注册"
internal const val RegisterSwitchPrefix = "已有账号？"
internal const val RegisterSwitchAction = "前往登录"

@Composable
internal fun AuthTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(Dimens.minTouchTarget),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(text = placeholder, style = XhsType.s(16), color = XhsColor.Text3)
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                singleLine = true,
                textStyle = XhsType.s(16).copy(color = XhsColor.Text1),
                cursorBrush = SolidColor(XhsColor.Text1),
                visualTransformation = if (password) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        XhsDivider(thickness = 0.8.dp)
    }
}

@Composable
internal fun AuthLogoHeader(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("图记", style = XhsType.s(30), color = XhsColor.Red)
        Spacer(modifier = Modifier.height(Dimens.s8))
        Text(text = LoginTagline, style = XhsType.meta, color = XhsColor.Text2)
    }
}

@Composable
internal fun AuthFooterLink(
    prefix: String,
    action: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.minTouchTarget)
            .clickable(enabled = enabled, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = prefix, style = XhsType.body, color = XhsColor.Text2)
        Text(
            text = action,
            style = XhsType.s(14, emphasis = true),
            color = if (enabled) XhsColor.Text1 else XhsColor.Text3,
            textDecoration = TextDecoration.Underline,
        )
    }
}
