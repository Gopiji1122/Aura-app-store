package com.studytracker.app.ui.screens.blocker

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studytracker.app.MainActivity
import com.studytracker.app.R
import com.studytracker.app.StudyTrackerApp
import com.studytracker.app.data.system.BootCountProvider
import com.studytracker.app.domain.logic.TimerEngine
import com.studytracker.app.domain.model.BlockReason
import com.studytracker.app.domain.model.UserPreferences
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.ShieldLockGlowEmblem
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.ui.theme.StudyTrackerTheme
import com.studytracker.app.util.TimeFormatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Full-screen restriction screen launched by StudyTimerService when a user opens
 * a blocked app during Strict Study Mode or after reaching a strict daily app limit.
 * Always keeps Back to Home and Emergency/Call accessible safely.
 */
class RestrictionActivity : AppCompatActivity() {

    private fun navigateToHomeAndFinish() {
        val home = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        runCatching { startActivity(home) }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                navigateToHomeAndFinish()
            }
        })

        val app = application as StudyTrackerApp
        val blockedPkg = intent?.getStringExtra(EXTRA_BLOCKED_PACKAGE).orEmpty()
        val reason = BlockReason.fromKey(intent?.getStringExtra(EXTRA_REASON))
        val initialRemainingMs = intent?.getLongExtra(EXTRA_REMAINING_MS, 0L) ?: 0L
        val limitMin = intent?.getIntExtra(EXTRA_LIMIT_MIN, 0) ?: 0

        setContent {
            val prefs by app.container.preferences.preferencesFlow.collectAsState(initial = UserPreferences())
            val activeFocus by app.container.focusModeRepository.activeSessionFlow.collectAsState(initial = null)
            var remainingMs by remember(initialRemainingMs) { mutableLongStateOf(initialRemainingMs) }
            var appLabel by remember(blockedPkg) { mutableStateOf(blockedPkg) }

            LaunchedEffect(blockedPkg) {
                if (blockedPkg.isNotBlank()) {
                    appLabel = withContext(Dispatchers.IO) {
                        app.container.installedApps.getAppName(blockedPkg)
                    }
                }
            }

            LaunchedEffect(reason, activeFocus) {
                if (reason == BlockReason.STUDY_MODE) {
                    while (true) {
                        val rem = TimerEngine.remainingFocusMillis(
                            session = activeFocus,
                            nowElapsedMs = SystemClock.elapsedRealtime(),
                            nowWallMs = System.currentTimeMillis(),
                            currentBootCount = BootCountProvider.currentBootCount(this@RestrictionActivity)
                        )
                        remainingMs = rem
                        if (activeFocus != null && rem <= 0L) {
                            app.container.focusModeRepository.reconcileActiveSession()
                            finish()
                            break
                        }
                        delay(1000L)
                    }
                }
            }

            StudyTrackerTheme(themeMode = prefs.themeMode) {
                RestrictionScreenContent(
                    reason = reason,
                    appName = appLabel,
                    limitMinutes = limitMin,
                    remainingMillis = remainingMs,
                    onBackToHome = {
                        val home = Intent(Intent.ACTION_MAIN).apply {
                            addCategory(Intent.CATEGORY_HOME)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        runCatching { startActivity(home) }
                        finish()
                    },
                    onOpenStudyTracker = {
                        val main = Intent(this@RestrictionActivity, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        startActivity(main)
                        finish()
                    },
                    onOpenDialer = {
                        val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:")).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        runCatching { startActivity(dial) }
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_BLOCKED_PACKAGE = "extra_blocked_package"
        const val EXTRA_REASON = "extra_reason"
        const val EXTRA_REMAINING_MS = "extra_remaining_ms"
        const val EXTRA_LIMIT_MIN = "extra_limit_min"
    }
}

@Composable
private fun RestrictionScreenContent(
    reason: BlockReason,
    appName: String,
    limitMinutes: Int,
    remainingMillis: Long,
    onBackToHome: () -> Unit,
    onOpenStudyTracker: () -> Unit,
    onOpenDialer: () -> Unit
) {
    val colors = StudyTheme.colors
    val title = when (reason) {
        BlockReason.STUDY_MODE -> stringResource(R.string.block_title_study)
        BlockReason.APP_LIMIT -> stringResource(R.string.block_title_limit)
        BlockReason.GLOBAL_LIMIT -> stringResource(R.string.block_title_global)
    }
    val subtitle = when (reason) {
        BlockReason.STUDY_MODE -> stringResource(R.string.block_subtitle_study)
        BlockReason.APP_LIMIT -> stringResource(
            R.string.block_subtitle_limit_format,
            appName.ifBlank { "This app" }
        )
        BlockReason.GLOBAL_LIMIT -> stringResource(R.string.block_subtitle_global)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.28f, showBottomWave = true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(16.dp))

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                ShieldLockGlowEmblem(
                    icon = AppIcons.Lock,
                    size = 136.dp
                )
                Spacer(Modifier.height(28.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(28.dp))

                if (reason == BlockReason.STUDY_MODE && remainingMillis > 0L) {
                    PremiumCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.Clock,
                                contentDescription = null,
                                tint = colors.orangePrimary,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.block_remaining_time),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textSecondary
                                )
                                Text(
                                    text = TimeFormatters.formatCountdownFull(remainingMillis),
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontSize = 30.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }
                } else if (reason == BlockReason.APP_LIMIT && limitMinutes > 0) {
                    PremiumCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 20.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.Clock,
                                contentDescription = null,
                                tint = colors.danger,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.apps_limit_badge_format, limitMinutes),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                        }
                    }
                }

                Spacer(Modifier.height(26.dp))

                OrangeGradientButton(
                    text = stringResource(R.string.block_back_home),
                    onClick = onBackToHome,
                    icon = AppIcons.Home,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = onOpenStudyTracker) {
                        Text(
                            text = stringResource(R.string.block_open_tracker),
                            color = colors.orangeBright
                        )
                    }
                    TextButton(onClick = onOpenDialer) {
                        Icon(
                            imageVector = AppIcons.Phone,
                            contentDescription = null,
                            tint = colors.success,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.block_emergency),
                            color = colors.success
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.block_footer),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}
