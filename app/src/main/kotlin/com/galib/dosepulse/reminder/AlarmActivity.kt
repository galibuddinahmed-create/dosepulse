package com.galib.dosepulse.reminder

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AlarmOn
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.galib.dosepulse.DosePulseApp
import com.galib.dosepulse.MainActivity
import com.galib.dosepulse.domain.BedsheetCycleCalculator
import com.galib.dosepulse.model.AnchorType
import com.galib.dosepulse.model.UserSettings
import com.galib.dosepulse.ui.components.OledCard
import com.galib.dosepulse.ui.components.StatusPill
import com.galib.dosepulse.ui.components.accentColor
import com.galib.dosepulse.ui.components.accentContainerColor
import com.galib.dosepulse.ui.components.icon
import com.galib.dosepulse.ui.theme.DosePulseTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Full-screen true-OLED Alarm acknowledgment screen shown when an anchor passes its 2nd daily
 * reminder window and remains unfinished. Lets the user silence the alarm and acknowledge
 * (Done / Skip / Snooze) every pending anchor right away, or open the full app.
 */
class AlarmActivity : ComponentActivity() {

    private var isTestState by mutableStateOf(false)
    private var silencedState by mutableStateOf(false)
    private var alarmTimeText by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        wakeAndShowOverLockscreen()
        applyAlarmIntent(intent)

        val repository = (application as DosePulseApp).container.repository

        setContent {
            val settings by repository.settingsFlow.collectAsStateWithLifecycle(initialValue = UserSettings())
            val records by repository.recordsFlow.collectAsStateWithLifecycle()
            val scope = rememberCoroutineScope()
            val isTest = isTestState
            val silenced = silencedState
            val timeText = alarmTimeText

            val today = LocalDate.now()
            val todayAnchorsDoneOrSkipped = remember(records, today) {
                records.filter { it.dateIso == today.toString() }.map { it.anchorType }.toSet()
            }
            val pendingAnchors = remember(settings, records, todayAnchorsDoneOrSkipped, today) {
                AnchorType.entries.filter { anchor ->
                    val enabled = settings.scheduleFor(anchor).enabled
                    if (!enabled) return@filter false
                    if (anchor.isPeriodic) {
                        BedsheetCycleCalculator.calculatePeriodic(anchor, settings, records, today).needsActionToday
                    } else {
                        anchor !in todayAnchorsDoneOrSkipped
                    }
                }
            }

            // If real alarm and user has acknowledged every pending anchor, silence and close!
            LaunchedEffect(pendingAnchors, isTest) {
                if (!isTest && pendingAnchors.isEmpty() && records.isNotEmpty()) {
                    AlarmRingService.stop(this@AlarmActivity)
                    finish()
                }
            }

            DosePulseTheme(dynamicAccent = settings.dynamicOledAccent) {
                AlarmAcknowledgmentScreen(
                    isTest = isTest,
                    silenced = silenced,
                    timeText = timeText,
                    pendingAnchors = pendingAnchors,
                    intenseNagMinutes = settings.intenseNagIntervalMinutes,
                    onSilenceOnly = {
                        silencedState = true
                        AlarmRingService.stop(this@AlarmActivity)
                    },
                    onMarkDone = { anchor ->
                        silencedState = true
                        AlarmRingService.stop(this@AlarmActivity)
                        scope.launch { repository.markDone(anchor) }
                    },
                    onMarkSkipped = { anchor ->
                        silencedState = true
                        AlarmRingService.stop(this@AlarmActivity)
                        scope.launch {
                            repository.markSkipped(anchor, note = "Skipped from evening alarm")
                        }
                    },
                    onSnoozeAll = {
                        silencedState = true
                        AlarmRingService.stop(this@AlarmActivity)
                        if (isTest || pendingAnchors.isEmpty()) {
                            finish()
                        } else {
                            scope.launch {
                                repository.snoozeAnchors(
                                    anchors = pendingAnchors,
                                    minutesOverride = settings.intenseNagIntervalMinutes
                                )
                                finish()
                            }
                        }
                    },
                    onOpenApp = {
                        AlarmRingService.stop(this@AlarmActivity)
                        startActivity(
                            Intent(this@AlarmActivity, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                        )
                        finish()
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        wakeAndShowOverLockscreen()
        applyAlarmIntent(intent)
    }

    override fun onDestroy() {
        if (isFinishing) {
            AlarmRingService.stop(this)
        }
        super.onDestroy()
    }

    private fun applyAlarmIntent(newIntent: Intent?) {
        isTestState = newIntent?.getBooleanExtra(EXTRA_IS_TEST, false) ?: false
        silencedState = false
        alarmTimeText = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
    }

    private fun wakeAndShowOverLockscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    companion object {
        const val EXTRA_ANCHOR_NAMES = "extra_anchor_names"
        const val EXTRA_IS_TEST = "extra_is_test"
    }
}

@Composable
private fun AlarmAcknowledgmentScreen(
    isTest: Boolean,
    silenced: Boolean,
    timeText: String,
    pendingAnchors: List<AnchorType>,
    intenseNagMinutes: Int,
    onSilenceOnly: () -> Unit,
    onMarkDone: (AnchorType) -> Unit,
    onMarkSkipped: (AnchorType) -> Unit,
    onSnoozeAll: () -> Unit,
    onOpenApp: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Urgent OLED Header Card
        OledCard(
            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.75f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(
                    text = if (isTest) "ALARM TEST" else "2ND WINDOW ALARM",
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.error,
                    icon = Icons.Rounded.AlarmOn
                )
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = if (pendingAnchors.isEmpty()) {
                    "All Anchors Acknowledged!"
                } else {
                    "${pendingAnchors.size} Task${if (pendingAnchors.size == 1) "" else "s"} Still Unfinished Today"
                },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Acknowledge each unfinished anchor below (Done or Skip) to stop tonight's intense reminders.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!silenced) {
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onSilenceOnly,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Silence Alarm Sound")
                }
            }
        }

        // Scrollable list of pending tasks to acknowledge right here
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 2.dp)
        ) {
            items(pendingAnchors, key = { it.dbValue }) { anchor ->
                val accent = anchor.accentColor()
                OledCard(borderColor = accent.copy(alpha = 0.45f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(anchor.accentContainerColor()),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = anchor.icon(),
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = anchor.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = anchor.actionVerb,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onMarkDone(anchor) },
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = MaterialTheme.colorScheme.background
                            )
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(anchor.doneLabel, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { onMarkSkipped(anchor) },
                            modifier = Modifier.weight(0.9f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Skip")
                        }
                    }
                }
            }
        }

        // Bottom primary controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onSnoozeAll,
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Snooze ${intenseNagMinutes}m")
            }
            Button(
                onClick = onOpenApp,
                modifier = Modifier
                    .weight(1.2f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Open DosePulse")
            }
        }
    }
}
