package com.haodaer.cinema

import com.haodaer.cinema.core.CrashLog
import com.haodaer.cinema.core.GpuBoost
import com.haodaer.cinema.core.Prefs

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp

/**
 * 极播 TV 版入口（私有自用）。与手机版 MainActivity 共用同一套
 * 主 UI（CinemaRoot 货架/详情/设置），差异只在壳：
 * - 横屏锁定（manifest + 这里双保险，遥控器没有竖屏）；
 * - Prefs.isTv 置位 → 平板宽屏布局强制开、超分恒关且入口隐藏、
 *   臻彩默认开（电视/盒子 SoC 弱，超分会卡；见 Prefs.isTv）；
 * - 不查手机版更新（TV 私有分发，不走 GitHub Releases）。
 * 返回键层级沿用 CinemaRoot 现有导航，不另做。
 */
class TvMainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(TvDensity.wrap(newBase))
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.isTv = true
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        val lastCrash = CrashLog.peek(this)
        GpuBoost.recoverIfNeeded(this)
        setContent {
            var themeId by remember { mutableIntStateOf(Prefs.themeId(this@TvMainActivity)) }
            var crashReport by remember { mutableStateOf(lastCrash) }
            MaterialTheme(
                colorScheme = CinemaThemes.byId(themeId).scheme,
                typography = JiboTypography
            ) {
                CinemaRoot(onThemeSelected = { id ->
                    themeId = id
                    Prefs.setThemeId(this@TvMainActivity, id)
                })
                crashReport?.let { report ->
                    AlertDialog(
                        onDismissRequest = { crashReport = null; CrashLog.clear(this@TvMainActivity) },
                        containerColor = MaterialTheme.colorScheme.surface,
                        title = { Text("上次打开时崩溃了", color = MaterialTheme.colorScheme.onSurface) },
                        text = {
                            // Bug-hunt TV E9: a full stack trace is
                            // unreadable/unactionable on a TV; the
                            // detail stays in the diagnostic log.
                            Text(
                                "上次运行异常退出，详细记录已写入诊断日志" +
                                    "（我的 → 诊断日志，可导出）。" +
                                    "如果反复出现，请导出日志反馈。",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 15.sp
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = { crashReport = null; CrashLog.clear(this@TvMainActivity) }) {
                                Text("知道了", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 从播放页回来仍锁横屏（播放页 sensorLandscape 可能
        // 把方向留在反向横屏，TV 上统一正向）。
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
    }
}
