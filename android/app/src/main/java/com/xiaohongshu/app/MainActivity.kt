package com.xiaohongshu.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import com.xiaohongshu.app.core.design.XhsColor
import com.xiaohongshu.app.core.design.XhsTheme
import com.xiaohongshu.app.core.ui.LocalImageLoader
import com.xiaohongshu.app.core.ui.XhsToastHost
import com.xiaohongshu.app.di.LocalAppContainer
import com.xiaohongshu.app.navigation.AppNavHost

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val container = (application as XhsApplication).container

        setContent {
            XhsTheme {
                CompositionLocalProvider(
                    LocalAppContainer provides container,
                    LocalImageLoader provides container.imageLoader,
                    LocalRippleConfiguration provides null
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = XhsColor.Bg,
                    ) {
                        AppNavHost(container)
                    }

                    XhsToastHost(controller = container.toastController)
                }
            }
        }
    }
}
