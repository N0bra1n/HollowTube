package com.nobrain.hollowtube

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.nobrain.hollowtube.data.settings.AppSettingsRepository
import com.nobrain.hollowtube.data.settings.AppThemeMode
import com.nobrain.hollowtube.ui.theme.HollowTubeTheme

class MainActivity : ComponentActivity() {
    private var isInPipMode by mutableStateOf(false)
    private var canEnterPip = false
    private var themeMode by mutableStateOf(AppThemeMode.SYSTEM)
    private var skipSponsorsAutomatically by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appSettingsRepository = AppSettingsRepository(this)
        themeMode = appSettingsRepository.getThemeMode()
        skipSponsorsAutomatically = appSettingsRepository.getSkipSponsorsAutomatically()
        setContent {
            HollowTubeTheme(themeMode = themeMode) {
                HollowTubeApp(
                    isInPipMode = isInPipMode,
                    themeMode = themeMode,
                    skipSponsorsAutomatically = skipSponsorsAutomatically,
                    onThemeModeChanged = { newThemeMode ->
                        appSettingsRepository.setThemeMode(newThemeMode)
                        themeMode = newThemeMode
                    },
                    onSkipSponsorsAutomaticallyChanged = { enabled ->
                        appSettingsRepository.setSkipSponsorsAutomatically(enabled)
                        skipSponsorsAutomatically = enabled
                    },
                    onPipEligibilityChanged = { eligible ->
                        canEnterPip = eligible
                        updatePipParams(eligible)
                    },
                )
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (canEnterPip && !isInPictureInPictureMode) {
            enterPictureInPictureMode(buildPipParams(canEnterPip))
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    private fun updatePipParams(autoEnter: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            setPictureInPictureParams(buildPipParams(autoEnter))
        }
    }

    private fun buildPipParams(autoEnter: Boolean): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(Rational(16, 9))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(autoEnter)
        }
        return builder.build()
    }
}
