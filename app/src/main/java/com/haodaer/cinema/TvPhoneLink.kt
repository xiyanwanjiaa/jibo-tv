package com.haodaer.cinema

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.haodaer.cinema.core.Prefs
import fi.iki.elonen.NanoHTTPD
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom

/**
 * TV 专属（2026-12-16 用户定，独立产品线不回同步手机版）：
 * 手机联动填 Key。TV 起一次性局域网页面（随机端口＋随机令牌
 * 路径），手机扫码打开填 TMDB Key / ASSRT Token（顺带
 * OpenSubtitles Key），提交即保存并关服务；离开本卡也关。
 * 只在 isTv 时露出入口，手机版恒不显示、行为零变化。
 * 二维码生成在 :tv 模块（ZXing 只进 TV 包），此处反射取图，
 * 取不到就只显示地址文字。
 */
/** 一次性表单字段：name 提交键、label 手机页标签、password 密码框。 */
private data class TvLinkField(val name: String, val label: String, val password: Boolean = false)

private class TvPhoneLinkServer(
    private val token: String,
    private val title: String,
    private val hint: String,
    private val fields: List<TvLinkField>,
    private val onSaved: (Map<String, String>) -> Unit
) : NanoHTTPD(0) {
    @Volatile var done = false
    override fun serve(session: IHTTPSession): Response {
        if (done || !session.uri.startsWith("/$token")) {
            return newFixedLengthResponse(Response.Status.NOT_FOUND, "text/plain", "gone")
        }
        if (session.method == Method.POST) {
            val files = HashMap<String, String>()
            try { session.parseBody(files) } catch (_: Exception) {}
            // Values are handed to the caller, never logged.
            onSaved(fields.associate { it.name to (session.parms[it.name] ?: "") })
            done = true
            Thread { try { stop() } catch (_: Exception) {} }.start()
            return newFixedLengthResponse(
                Response.Status.OK, "text/html; charset=utf-8",
                "<meta name=viewport content='width=device-width,initial-scale=1'>" +
                    "<body style='font-family:sans-serif;padding:24px'>" +
                    "<h2>已保存到电视</h2><p>可以关掉这个页面了。</p></body>"
            )
        }
        val inputs = fields.joinToString("") { f ->
            val type = if (f.password) "password" else "text"
            "<p>${f.label}<br><input name=${f.name} type=$type style='width:100%;padding:10px' autocomplete=off></p>"
        }
        val html = "<meta name=viewport content='width=device-width,initial-scale=1'>" +
            "<body style='font-family:sans-serif;padding:20px;max-width:560px;margin:auto'>" +
            "<h2>$title</h2><p>$hint</p><form method=post>$inputs" +
            "<p><button style='width:100%;padding:14px;font-size:17px'>保存到电视</button></p>" +
            "</form></body>"
        return newFixedLengthResponse(Response.Status.OK, "text/html; charset=utf-8", html)
    }
}

private fun tvLanIp(): String? = try {
    NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { it.isSiteLocalAddress }?.hostAddress
} catch (_: Exception) { null }

private fun tvQrBitmap(text: String): Bitmap? = try {
    val cls = Class.forName("com.haodaer.cinema.tv.TvQrImpl")
    cls.getMethod("bitmap", String::class.java).invoke(null, text) as? Bitmap
} catch (_: Exception) { null }

@Composable
fun TvPhoneLinkCard(onSavedReload: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("等待手机填写…") }
    var url by remember { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf<Bitmap?>(null) }
    DisposableEffect(Unit) {
        val token = ByteArray(8).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        val server = TvPhoneLinkServer(
            token, "极播 TV 版 · 手机联动填 Key",
            "填好点保存就传到电视，只在本局域网内传一次。留空的项不改动。",
            listOf(
                TvLinkField("tmdb", "TMDB API Key"),
                TvLinkField("assrt", "ASSRT Token"),
                TvLinkField("opensub", "OpenSubtitles Key（可选）")
            )
        ) { form ->
            val values = listOf(form["tmdb"] ?: "", form["assrt"] ?: "", form["opensub"] ?: "")
            val names = listOf("TMDB Key", "ASSRT Token", "OpenSubtitles Key")
            val saved = mutableListOf<String>()
            values.forEachIndexed { i, v ->
                if (v.isNotBlank()) {
                    when (i) {
                        0 -> Prefs.setTmdbApiKey(context, v)
                        1 -> Prefs.setAssrtToken(context, v)
                        else -> Prefs.setOpenSubtitlesKey(context, v)
                    }
                    saved += names[i]
                }
            }
            status = if (saved.isEmpty()) "手机提交了，但三项都是空的，没改动"
                else "已保存：${saved.joinToString("、")}。服务已关闭"
            onSavedReload()
        }
        try {
            server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            val ip = tvLanIp()
            if (ip == null) {
                status = "没找到局域网地址，先确认电视连的是家里 Wi-Fi/网线"
                server.stop()
            } else {
                val u = "http://$ip:${server.listeningPort}/$token/"
                url = u
                qr = tvQrBitmap(u)
            }
        } catch (_: Exception) {
            status = "联动服务没起来，关掉重试"
        }
        onDispose { try { server.stop() } catch (_: Exception) {} }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("手机联动填 Key", color = MaterialTheme.colorScheme.onSurface,
            fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("手机连同一个 Wi-Fi，扫码打开页面填 TMDB Key / ASSRT Token，保存即传到电视。一次性页面，填完自动关。",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp)
        Spacer(Modifier.height(12.dp))
        qr?.let {
            Image(it.asImageBitmap(), contentDescription = "联动二维码",
                modifier = Modifier.size(220.dp).clip(RoundedCornerShape(8.dp))
                    .background(androidx.compose.ui.graphics.Color.White).padding(8.dp))
            Spacer(Modifier.height(10.dp))
        }
        url?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
        }
        Text(status, color = MaterialTheme.colorScheme.primary, fontSize = 13.5.sp)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onClose) {
            Text("关闭联动", color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
        }
    }
}

/**
 * TV 专属（0.1.7-tv 用户定）：手机扫码填 SMB/WebDAV 源，与 TV
 * 本地填写入口并存、两种都行。一次性会话随机端口＋随机令牌，
 * 提交即关，密码不进日志，同填 Key 的安全口径。归属默认自动。
 */
@Composable
fun TvPhoneSourceCard(type: SourceType, onAdd: (MediaSource) -> Unit, onClose: () -> Unit) {
    var status by remember { mutableStateOf("等待手机填写…") }
    var url by remember { mutableStateOf<String?>(null) }
    var qr by remember { mutableStateOf<Bitmap?>(null) }
    val isSmb = type == SourceType.SMB
    DisposableEffect(type) {
        val token = ByteArray(8).also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02x".format(it) }
        val fields = if (isSmb) listOf(
            TvLinkField("name", "名称（可不填）"),
            TvLinkField("host", "服务器地址，如 192.168.2.10"),
            TvLinkField("share", "共享名，如 Movies"),
            TvLinkField("path", "子路径（可不填）"),
            TvLinkField("user", "用户名（匿名可不填）"),
            TvLinkField("pass", "密码（可不填）", password = true)
        ) else listOf(
            TvLinkField("name", "名称（可不填）"),
            TvLinkField("url", "地址，如 https://192.168.2.10:8443/dav"),
            TvLinkField("user", "用户名（可不填）"),
            TvLinkField("pass", "密码（可不填）", password = true)
        )
        val server = TvPhoneLinkServer(
            token,
            if (isSmb) "极播 TV 版 · 手机填 SMB 源" else "极播 TV 版 · 手机填 WebDAV 源",
            "填好点保存就传到电视，只在本局域网内传一次。",
            fields
        ) { form ->
            val src = if (isSmb) {
                val host = (form["host"] ?: "").trim()
                val share = (form["share"] ?: "").trim()
                if (host.isEmpty() || share.isEmpty()) null else {
                    val sub = (form["path"] ?: "").trim().trim('/')
                    val root = buildString {
                        append("smb://").append(host).append('/').append(share)
                        if (sub.isNotEmpty()) append('/').append(sub)
                    }
                    val label = (form["name"] ?: "").ifBlank { "$host / $share" }
                    MediaSource(Sources.newId(), SourceType.SMB, label, root,
                        (form["user"] ?: "").trim(), form["pass"] ?: "", SourceKind.AUTO)
                }
            } else {
                val root = (form["url"] ?: "").trim()
                if (root.isEmpty()) null else {
                    val label = (form["name"] ?: "").ifBlank {
                        android.net.Uri.parse(root).host ?: root
                    }
                    MediaSource(Sources.newId(), SourceType.WEBDAV, label, root,
                        (form["user"] ?: "").trim(), form["pass"] ?: "", SourceKind.AUTO)
                }
            }
            if (src == null) {
                status = "手机提交了，但必填项是空的，没添加。关掉重开再扫"
            } else {
                status = "已添加：${src.name}。服务已关闭"
                onAdd(src)
            }
        }
        try {
            server.start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
            val ip = tvLanIp()
            if (ip == null) {
                status = "没找到局域网地址，先确认电视连的是家里 Wi-Fi/网线"
                server.stop()
            } else {
                val u = "http://$ip:${server.listeningPort}/$token/"
                url = u
                qr = tvQrBitmap(u)
            }
        } catch (_: Exception) {
            status = "联动服务没起来，关掉重试"
        }
        onDispose { try { server.stop() } catch (_: Exception) {} }
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(if (isSmb) "手机扫码填 SMB 源" else "手机扫码填 WebDAV 源",
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("手机连同一个 Wi-Fi，扫码在手机上填地址和账号，保存即传到电视建源。一次性页面，填完自动关。",
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.5.sp)
        Spacer(Modifier.height(12.dp))
        qr?.let {
            Image(it.asImageBitmap(), contentDescription = "联动二维码",
                modifier = Modifier.size(220.dp).clip(RoundedCornerShape(8.dp))
                    .background(androidx.compose.ui.graphics.Color.White).padding(8.dp))
            Spacer(Modifier.height(10.dp))
        }
        url?.let {
            Text(it, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
        }
        Text(status, color = MaterialTheme.colorScheme.primary, fontSize = 13.5.sp)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onClose) {
            Text("关闭联动", color = MaterialTheme.colorScheme.primary, fontSize = 15.sp)
        }
    }
}
