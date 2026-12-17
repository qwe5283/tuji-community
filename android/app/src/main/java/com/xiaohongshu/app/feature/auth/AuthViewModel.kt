package com.xiaohongshu.app.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaohongshu.app.core.net.ApiResult
import com.xiaohongshu.app.core.net.userMessage
import com.xiaohongshu.app.core.ui.ToastController
import com.xiaohongshu.app.data.local.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal enum class AuthMode { Login, Register }

internal data class AuthUiState(
    val mode: AuthMode = AuthMode.Login,
    val username: String = "",
    val password: String = "",
    val nickname: String = "",
    val phone: String = "",

    val submitting: Boolean = false,
) {

    val canSubmit: Boolean get() = !submitting

    val isRegister: Boolean get() = mode == AuthMode.Register
}

internal const val UsernameMinLength = 3
internal const val UsernameMaxLength = 20
internal const val PasswordMinLength = 6
internal const val PasswordMaxLength = 20
internal const val NicknameMaxLength = 20

private val PhonePattern = Regex("1[3-9]\\d{9}")

internal fun validateRegister(state: AuthUiState): String? = when {
    state.username.isBlank() -> UsernamePlaceholder
    state.username.length !in UsernameMinLength..UsernameMaxLength -> "用户名长度为3-20个字符"
    state.password.isBlank() -> PasswordPlaceholder
    state.password.length !in PasswordMinLength..PasswordMaxLength -> "密码长度为6-20个字符"
    state.nickname.length > NicknameMaxLength -> "昵称最多20个字符"
    state.phone.isNotBlank() && !PhonePattern.matches(state.phone) -> "手机号格式不正确"
    else -> null
}

internal class AuthViewModel(
    private val session: SessionManager,
    private val toasts: ToastController,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun updateUsername(value: String) = edit { it.copy(username = value.trim()) }

    fun updatePassword(value: String) = edit { it.copy(password = value) }

    fun updateNickname(value: String) = edit { it.copy(nickname = value.trim()) }

    fun updatePhone(value: String) = edit { it.copy(phone = value.trim()) }

    fun switchMode(mode: AuthMode) {
        if (_state.value.submitting) return
        _state.value = _state.value.copy(mode = mode)
    }

    fun submit(onSuccess: () -> Unit) {
        val current = _state.value
        if (current.submitting) return // 防重复提交

        when (current.mode) {
            AuthMode.Login -> submitLogin(current, onSuccess)
            AuthMode.Register -> submitRegister(current)
        }
    }

    private fun submitLogin(current: AuthUiState, onSuccess: () -> Unit) {
        if (current.username.isBlank()) {
            toasts.show(UsernamePlaceholder)
            return
        }
        if (current.password.isBlank()) {
            toasts.show(PasswordPlaceholder)
            return
        }

        _state.value = current.copy(submitting = true)
        viewModelScope.launch {
            when (val result = session.login(current.username, current.password)) {

                is ApiResult.Ok -> {
                    _state.value = _state.value.copy(submitting = false)
                    toasts.show(LoginSuccessToast)
                    onSuccess()
                }

                is ApiResult.Biz -> {
                    _state.value = _state.value.copy(submitting = false)
                    toasts.show(result.userMessage())
                }

                else -> {
                    _state.value = _state.value.copy(submitting = false)
                    toasts.show(result.userMessage())
                }
            }
        }
    }

    private fun submitRegister(current: AuthUiState) {
        val invalid = validateRegister(current)
        if (invalid != null) {

            toasts.show(invalid)
            return
        }

        _state.value = current.copy(submitting = true)
        viewModelScope.launch {
            val result = session.register(
                username = current.username,
                password = current.password,
                nickname = current.nickname.ifEmpty { null },
                phone = current.phone.ifEmpty { null },
            )
            when (result) {
                is ApiResult.Ok -> {

                    toasts.show(RegisterSuccessToast)
                    _state.value = AuthUiState(
                        mode = AuthMode.Login,
                        username = current.username,
                    )
                }

                is ApiResult.Biz -> {
                    _state.value = _state.value.copy(submitting = false)
                    toasts.show(result.userMessage())
                }

                else -> {
                    _state.value = _state.value.copy(submitting = false)
                    toasts.show(result.userMessage())
                }
            }
        }
    }

    private fun edit(transform: (AuthUiState) -> AuthUiState) {
        _state.value = transform(_state.value)
    }
}
