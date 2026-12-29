package com.studytracker.app.ui.screens.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.studytracker.app.R
import com.studytracker.app.data.system.PermissionChecker
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.components.ShieldLockGlowEmblem
import com.studytracker.app.ui.components.StatusBadge
import com.studytracker.app.ui.theme.StudyTheme

@Composable
fun OnboardingScreen(
    onComplete: () -> Unit
) {
    val context = LocalContext.current
    val colors = StudyTheme.colors
    var status by remember { mutableStateOf(PermissionChecker.getStatus(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                status = PermissionChecker.getStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        status = PermissionChecker.getStatus(context)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.28f, showBottomWave = true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(12.dp))
            ShieldLockGlowEmblem(icon = AppIcons.GraduationCap, size = 104.dp)
            Spacer(Modifier.height(18.dp))

            Text(
                text = stringResource(R.string.onboard_welcome_title),
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.textPrimary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.onboard_welcome_desc),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            PermissionCard(
                icon = AppIcons.Clock,
                title = stringResource(R.string.onboard_perm_usage_title),
                description = stringResource(R.string.onboard_perm_usage_desc),
                granted = status.usageAccessGranted,
                onClick = { PermissionChecker.openUsageAccessSettings(context) }
            )
            Spacer(Modifier.height(12.dp))
            PermissionCard(
                icon = AppIcons.ShieldLock,
                title = stringResource(R.string.onboard_perm_overlay_title),
                description = stringResource(R.string.onboard_perm_overlay_desc),
                granted = status.overlayPermissionGranted,
                onClick = { PermissionChecker.openOverlaySettings(context) }
            )
            Spacer(Modifier.height(12.dp))
            PermissionCard(
                icon = AppIcons.Bell,
                title = stringResource(R.string.onboard_perm_notif_title),
                description = stringResource(R.string.onboard_perm_notif_desc),
                granted = status.notificationsGranted,
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        PermissionChecker.openNotificationSettings(context)
                    }
                }
            )

            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colors.successBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.banking_safe_badge_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.success,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(Modifier.height(24.dp))
            OrangeGradientButton(
                text = if (status.usageAccessGranted) {
                    stringResource(R.string.onboard_get_started)
                } else {
                    stringResource(R.string.onboard_continue)
                },
                onClick = onComplete,
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(onClick = onComplete) {
                Text(
                    text = stringResource(R.string.onboard_skip),
                    color = colors.textSecondary
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val colors = StudyTheme.colors
    PremiumCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = if (granted) colors.success.copy(alpha = 0.5f) else colors.cardBorder,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (granted) colors.successBg else colors.orangeGlowTint,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (granted) colors.success else colors.orangePrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusBadge(
                        text = stringResource(if (granted) R.string.status_granted else R.string.status_missing),
                        textColor = if (granted) colors.success else colors.warning,
                        backgroundColor = if (granted) colors.successBg else colors.warningBg
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }
    }
}
