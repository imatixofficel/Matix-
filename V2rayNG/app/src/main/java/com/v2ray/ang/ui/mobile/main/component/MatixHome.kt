package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.v2ray.ang.R
import com.v2ray.ang.ui.MatixSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.v2ray.ang.ui.mobile.main.MainAction
import com.v2ray.ang.ui.mobile.main.MainStatus
import com.v2ray.ang.vm.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun MatixHome(vm: MainViewModel, onAction: (MainAction) -> Unit, onMenu: () -> Unit, onServers: () -> Unit) {
    val ui by vm.uiState.collectAsState()
    val c = MaterialTheme.colorScheme
    var fast by rememberSaveable { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var down by remember { mutableLongStateOf(0L) }
    var up by remember { mutableLongStateOf(0L) }
    val context = LocalContext.current
    val uri = LocalUriHandler.current
    var account by remember { mutableStateOf(MatixSync.prefs(context).getString("data", null)) }
    val servers by vm.serversForGroup(ui.selectedGroupId).collectAsState()
    var code by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var linking by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var add by remember { mutableStateOf(false) }
    var about by remember { mutableStateOf(false) }
    var seconds by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(ui.isRunning) {
        if (!ui.isRunning) seconds = 0
        while (ui.isRunning) { delay(1000); seconds++ }
    }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { MatixSync.sync(context) }
        account = MatixSync.prefs(context).getString("data", null)
    }
    LaunchedEffect(ui.isRunning) {
        val uid = android.os.Process.myUid()
        val rx = android.net.TrafficStats.getUidRxBytes(uid)
        val tx = android.net.TrafficStats.getUidTxBytes(uid)
        down = 0; up = 0
        while (ui.isRunning) {
            delay(1000)
            down = android.net.TrafficStats.getUidRxBytes(uid) - rx
            up = android.net.TrafficStats.getUidTxBytes(uid) - tx
        }
    }
    // Fast mode: real-delay test, then pick the lowest latency server
    LaunchedEffect(searching) {
        if (!searching) return@LaunchedEffect
        fun busy(s: MainStatus) = s is MainStatus.Testing || s is MainStatus.TestProgress
        val group = ui.selectedGroupId
        onAction(MainAction.TestRealAllServers)
        withTimeoutOrNull(5000) { snapshotFlow { ui.status }.first { busy(it) } }
        withTimeoutOrNull(90000) { snapshotFlow { ui.status }.first { !busy(it) } }
        delay(500)
        val best = vm.serversForGroup(group).value.filter { it.testDelayMillis > 0 }.minByOrNull { it.testDelayMillis }
        if (best != null) {
            onAction(MainAction.SelectServer(best.guid))
            delay(200)
            onAction(if (ui.isRunning) MainAction.RestartService else MainAction.ToggleService)
        }
        searching = false
    }

    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .9f else 1f, spring(dampingRatio = .4f), label = "s")
    val color by animateColorAsState(if (ui.isRunning) c.primary else c.primary.copy(alpha = .55f), tween(600), label = "c")
    val pulse by rememberInfiniteTransition(label = "p").animateFloat(
        1f, 1.18f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "p")

    val line = c.onBackground.copy(alpha = .12f)
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
        .background(c.onBackground.copy(alpha = .06f)).border(1.dp, line, RoundedCornerShape(28.dp))
    val drift by rememberInfiniteTransition(label = "m").animateFloat(
        -24f, 24f, infiniteRepeatable(tween(14000), RepeatMode.Reverse), label = "d")
    val server = servers.firstOrNull { it.guid == ui.selectedGuid }
    fun mb(b: Long) = "%.1f MB".format(b.coerceAtLeast(0) / 1048576.0)

    @Composable
    fun Item(title: String, body: String, onClick: (() -> Unit)? = null) {
        Column(card.clickable(enabled = onClick != null) { onClick?.invoke() }.padding(18.dp, 12.dp)) {
            Text(title, color = c.onBackground)
            Text(body, fontSize = 12.sp, color = c.onBackground.copy(alpha = .6f))
        }
    }

    Surface(Modifier.fillMaxSize(), color = c.background) {
        CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = FontFamily(Font(R.font.rokh)))) {
            Box {
                // Dotted world map: rough continent blobs, x, y, rx, ry in a 100x50 grid
                Canvas(Modifier.fillMaxSize()) {
                    val land = listOf(listOf(20, 14, 13, 8), listOf(31, 33, 6, 11), listOf(52, 13, 8, 5),
                        listOf(55, 28, 8, 11), listOf(72, 14, 19, 9), listOf(85, 37, 7, 4))
                    val step = size.width / 100f
                    for (x in 0..99 step 2) for (y in 0..49 step 2) {
                        if (land.any { (cx, cy, rx, ry) -> val dx = (x - cx) / rx.toFloat(); val dy = (y - cy) / ry.toFloat(); dx * dx + dy * dy < 1f })
                            drawCircle(c.primary.copy(alpha = .28f), step * .5f, Offset(x * step + drift, size.height * .2f + y * step))
                    }
                }
                Column(Modifier.safeDrawingPadding().padding(horizontal = 18.dp, vertical = 8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Matix", Modifier.weight(1f), fontSize = 26.sp, color = c.onBackground)
                        TextButton({ onAction(MainAction.ImportQRcode) }) { Text("⛶", fontSize = 24.sp) }
                        Box {
                            TextButton({ add = true }) { Text("+", fontSize = 28.sp) }
                            DropdownMenu(add, { add = false }) {
                                listOf("از کلیپ‌بورد" to MainAction.ImportClipboard, "از فایل" to MainAction.ImportConfigLocal).forEach { (t, a) ->
                                    DropdownMenuItem({ Text(t) }, { add = false; onAction(a) })
                                }
                            }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        when (tab) {
                            0 -> {
                                Spacer(Modifier.height(24.dp))
                                Box(Modifier.size(220.dp), Alignment.Center) {
                                    if (ui.isRunning || searching) Box(Modifier.size(180.dp).scale(pulse).clip(CircleShape).background(c.primary.copy(alpha = .22f)))
                                    Box(Modifier.size(180.dp).scale(scale).border(2.dp, c.primary, CircleShape).padding(12.dp)
                                        .clip(CircleShape).background(color)
                                        .clickable(press, null, enabled = !searching) {
                                            if (fast && !ui.isRunning) searching = true else onAction(MainAction.ToggleService)
                                        }, Alignment.Center) { Text("⏻", fontSize = 60.sp, color = Color.White) }
                                }
                                Text(if (searching) "در حال تست سرورها…" else if (ui.isRunning) "متصل" else "آماده اتصال", color = c.onBackground)
                                Text("%02d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60), fontSize = 28.sp, color = c.onBackground)
                                Item(server?.profile?.remarks ?: "سروری انتخاب نشده",
                                    server?.testDelayMillis?.takeIf { it > 0 }?.let { "$it ms" } ?: "برای انتخاب سرور لمس کنید", onServers)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    listOf("↓ دانلود" to mb(down), "↑ آپلود" to mb(up)).forEach { (t, v) ->
                                        Column(Modifier.weight(1f)) { Item(t, v) }
                                    }
                                }
                                Row(card.padding(18.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("حالت سریع", Modifier.weight(1f), color = c.onBackground)
                                    Switch(fast, { fast = it })
                                }
                            }
                            1 -> {
                                val data = runCatching { JSONObject(account!!) }.getOrNull()
                                Item("موجودی کیف پول", "${data?.optLong("wallet") ?: 0} تومان")
                                OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), label = { Text("کد اختصاصی") }, singleLine = true)
                                Button({
                                    scope.launch {
                                        linking = true
                                        val ok = withContext(Dispatchers.IO) { MatixSync.link(context, code) }
                                        account = MatixSync.prefs(context).getString("data", null)
                                        message = if (ok) "حساب وصل شد" else "کد نادرست است یا ارتباط برقرار نشد"
                                        linking = false
                                    }
                                }, Modifier.fillMaxWidth(), enabled = !linking && code.isNotBlank()) { Text("اتصال حساب") }
                                if (message.isNotEmpty()) Text(message, color = if (message == "حساب وصل شد") Color(0xFF22C55E) else Color(0xFFEF4444))
                                TextButton({ runCatching { uri.openUri("https://t.me/MatixNETbot?start=app") } }) { Text("دریافت کد از ربات") }
                                val subs = data?.optJSONArray("subs")
                                for (i in 0 until (subs?.length() ?: 0)) {
                                    val x = subs!!.getJSONObject(i)
                                    val days = x.optInt("days")
                                    val left = (days - (System.currentTimeMillis() - x.optLong("created")) / 86400000).coerceAtLeast(0)
                                    Item(x.optString("name"), "${x.optString("gb")} گیگ · $left روز مانده")
                                    if (days > 0) LinearProgressIndicator(
                                        progress = { 1f - (left.toFloat() / days).coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(4.dp),
                                        color = if (left > days / 2) Color(0xFF22C55E) else if (left > days / 5) Color(0xFFFACC15) else Color(0xFFEF4444))
                                }
                            }
                            else -> {
                                Text("به نام پروردگار", color = c.onBackground, fontSize = 20.sp)
                                Item("Matix چیست؟", "برنامه اتصال فروشگاه Matix؛ بر پایه v2rayNG با مجوز GPL-3.0")
                                Item("۱. اتصال حساب", "از ربات کد بگیرید و در بخش حساب وارد کنید.")
                                Item("۲. اتصال", "دکمه وسط را بزنید و اجازه VPN را تأیید کنید.")
                                Item("۳. اگر وصل نشد", "اشتراک را به‌روز کنید و سرور دیگری انتخاب کنید.")
                            }
                        }
                    }
                    Row(card.padding(4.dp)) {
                        listOf("خانه", "سرورها", "تنظیمات", "حساب", "درباره").forEachIndexed { i, t ->
                            val active = (i == 0 && tab == 0) || (i == 3 && tab == 1) || (i == 4 && tab == 2)
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(24.dp))
                                .background(if (active) c.primary.copy(alpha = .25f) else Color.Transparent)
                                .clickable {
                                    when (i) { 0 -> tab = 0; 1 -> onServers(); 2 -> onMenu(); 3 -> tab = 1; else -> tab = 2 }
                                }.padding(vertical = 12.dp), Alignment.Center) {
                                Text(t, fontSize = 12.sp, color = if (active) c.primary else c.onBackground)
                            }
                        }
                    }
                }
            }
        }
    }
}
