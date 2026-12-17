package com.xiaohongshu.app.core.auth

import com.xiaohongshu.app.data.local.SessionManager

class LoginGate(private val session: SessionManager) {

    private var pending: (() -> Unit)? = null

    fun runOrDefer(action: () -> Unit): Boolean {
        if (session.isLoggedIn) {
            action()
            return true
        }
        pending = action
        return false
    }

    fun requireLogin(): Boolean = session.isLoggedIn

    fun consumePending() {
        val action = pending
        pending = null
        action?.invoke()
    }

    fun clear() {
        pending = null
    }
}
