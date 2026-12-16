package com.novahdmi.app.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ExperimentalTvMaterial3Api
import com.novahdmi.app.MainActivity
import com.novahdmi.app.NovaHdmiApplication
import com.novahdmi.app.model.ShortcutAction
import com.novahdmi.app.model.SwitchResult
import kotlinx.coroutines.delay

class ShortcutDispatchActivity : ComponentActivity() {

    companion object {
        const val ACTION_SWITCH_SOURCE = "com.novahdmi.app.ACTION_SWITCH_SOURCE"
        const val ACTION_WATCH_SOURCE = "com.novahdmi.app.ACTION_WATCH_SOURCE"
        const val EXTRA_SOURCE_ID = "source_id"
    }

    @OptIn(ExperimentalTvMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val app = application as NovaHdmiApplication
        val resolvedSourceId = resolveSourceId(intent)
        val forceWatch = intent?.action == ACTION_WATCH_SOURCE

        setContent {
            var statusTitle by remember { mutableStateOf("Nova HDMI") }
            var statusBody by remember { mutableStateOf("Dispatching command…") }
            var isLoading by remember { mutableStateOf(true) }
            var showOpenAppButton by remember { mutableStateOf(false) }

            LaunchedEffect(resolvedSourceId) {
                val sources = app.repository.getSourcesSnapshot()
                val prefs = app.repository.getPreferencesSnapshot()
                val source = sources.firstOrNull { it.id == resolvedSourceId }

                if (source == null) {
                    statusTitle = "Source Not Found"
                    statusBody = "No HDMI source matches '$resolvedSourceId'."
                    isLoading = false
                    showOpenAppButton = true
                    return@LaunchedEffect
                }

                val shouldWatch = forceWatch ||
                    (source.shortcutAction == ShortcutAction.WATCH_IN_APP && source.hasInAppStream)

                if (shouldWatch) {
                    val mainIntent = Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("novahdmi://watch/${source.id}"),
                        this@ShortcutDispatchActivity,
                        MainActivity::class.java
                    ).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    }
                    startActivity(mainIntent)
                    finish()
                    return@LaunchedEffect
                }

                statusTitle = "Switching to ${source.name}"
                val result = app.switchCoordinator.switchSource(source)
                isLoading = false

                when (result) {
                    is SwitchResult.Success -> {
                        statusTitle = "Switched to ${source.name}"
                        statusBody = result.message
                        if (source.shortcutAction == ShortcutAction.SWITCH_AND_CLOSE ||
                            prefs.autoCloseAfterPhysicalSwitch
                        ) {
                            delay(1000L)
                            finishAndRemoveTask()
                        } else {
                            delay(1500L)
                            finish()
                        }
                    }
                    is SwitchResult.PairingRequired -> {
                        statusTitle = "Pairing Required"
                        statusBody = result.instructions
                        showOpenAppButton = true
                    }
                    is SwitchResult.Unsupported -> {
                        statusTitle = "Configuration Required"
                        statusBody = "${result.reason}\n${result.guidance}"
                        showOpenAppButton = true
                    }
                    is SwitchResult.Failure -> {
                        statusTitle = "Switch Failed"
                        statusBody = "${result.error}\n${result.guidance}"
                        showOpenAppButton = true
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(min = 380.dp, max = 580.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xEE121622))
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(24.dp))
                        .padding(28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = Color(0xFF0A84FF),
                                strokeWidth = 3.dp
                            )
                        }
                        Text(
                            text = statusTitle,
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = statusBody,
                        color = Color(0xCCFFFFFF),
                        fontSize = 15.sp,
                        lineHeight = 21.sp
                    )
                    if (showOpenAppButton) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(onClick = {
                                val openIntent = Intent(this@ShortcutDispatchActivity, MainActivity::class.java)
                                startActivity(openIntent)
                                finish()
                            }) {
                                Text("Open Nova HDMI")
                            }
                            Button(onClick = { finish() }) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }
        }
    }

    private fun resolveSourceId(intent: Intent?): String {
        val extra = intent?.getStringExtra(EXTRA_SOURCE_ID)
        if (!extra.isNullOrBlank()) return extra

        val dataSegment = intent?.data?.lastPathSegment
        if (!dataSegment.isNullOrBlank()) return dataSegment

        // Check activity-alias metadata
        val component = intent?.component ?: return "hdmi_1"
        return runCatching {
            val info = packageManager.getActivityInfo(component, PackageManager.GET_META_DATA)
            info.metaData?.getString("com.novahdmi.source_id") ?: "hdmi_1"
        }.getOrDefault("hdmi_1")
    }
}
