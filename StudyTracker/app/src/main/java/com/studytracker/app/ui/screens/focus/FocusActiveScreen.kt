package com.studytracker.app.ui.screens.focus

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.studytracker.app.R
import com.studytracker.app.ui.components.AmbientWaveBackdrop
import com.studytracker.app.ui.components.AppIconImage
import com.studytracker.app.ui.components.AppIcons
import com.studytracker.app.ui.components.CircularProgressRing
import com.studytracker.app.ui.components.OrangeGradientButton
import com.studytracker.app.ui.components.PremiumCard
import com.studytracker.app.ui.theme.StudyTheme
import com.studytracker.app.util.TimeFormatters

@Composable
fun FocusActiveScreen(
    viewModel: FocusModeViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val session = state.activeSession ?: return
    val colors = StudyTheme.colors

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWaveBackdrop(topGlowAlpha = 0.25f, showBottomWave = true)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = AppIcons.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = colors.textPrimary
                    )
                }
                Text(
                    text = stringResource(R.string.focus_session_active),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
            }

            // Large Circular Countdown Ring
            CircularProgressRing(
                progress = 1f - state.progress,
                size = 246.dp,
                strokeWidth = 14.dp
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = AppIcons.GraduationCap,
                        contentDescription = null,
                        tint = colors.orangePrimary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = TimeFormatters.formatCountdownFull(state.remainingMillis),
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 40.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colors.textPrimary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.focus_session_active),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }

            // Start & Expected Completion Times
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text(
                    text = stringResource(
                        R.string.focus_started_at_format,
                        TimeFormatters.formatClockTime(session.startWallClockMs)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
                Text(
                    text = stringResource(
                        R.string.focus_ends_at_format,
                        TimeFormatters.formatClockTime(session.endWallClockMs)
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.amberSoft
                )
            }

            // Allowed Apps quick-launch card
            PremiumCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.focus_allowed_apps),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.textPrimary
                    )
                    if (session.allowedPackages.isEmpty()) {
                        Text(
                            text = stringResource(R.string.focus_max_four_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            session.allowedPackages.forEach { pkg ->
                                val name = viewModel.getAppName(pkg)
                                Column(
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable { viewModel.launchAllowedApp(pkg) },
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    AppIconImage(pkg, name, size = 46.dp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Motivational card matching reference mockup
            PremiumCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.focus_motivation),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontStyle = FontStyle.Italic,
                            fontWeight = FontWeight.Medium
                        ),
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(12.dp))
                    Icon(
                        imageVector = AppIcons.TrendUp,
                        contentDescription = null,
                        tint = colors.orangePrimary,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            if (session.allowEarlyCancel) {
                OrangeGradientButton(
                    text = stringResource(R.string.focus_end_session),
                    onClick = { viewModel.setShowEndConfirm(true) },
                    icon = AppIcons.Stop,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                PremiumCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = colors.orangePrimary.copy(alpha = 0.55f),
                    backgroundColor = colors.orangeGlowTint.copy(alpha = 0.25f),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Lock,
                            contentDescription = null,
                            tint = colors.orangeBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.focus_locked_title,
                                    TimeFormatters.formatClockTime(session.endWallClockMs)
                                ),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = colors.textPrimary
                            )
                            Text(
                                text = stringResource(R.string.focus_locked_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (session.allowEarlyCancel && state.showEndConfirmDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.setShowEndConfirm(false) },
            containerColor = colors.card,
            title = {
                Text(
                    stringResource(R.string.focus_end_confirm_title),
                    color = colors.textPrimary
                )
            },
            text = {
                Text(
                    stringResource(R.string.focus_end_confirm_body),
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.endSessionEarly() }) {
                    Text(stringResource(R.string.focus_end_confirm_action), color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setShowEndConfirm(false) }) {
                    Text(stringResource(R.string.focus_keep_going), color = colors.orangeBright)
                }
            }
        )
    }
}
