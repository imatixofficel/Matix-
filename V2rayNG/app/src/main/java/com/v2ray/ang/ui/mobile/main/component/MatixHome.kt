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

import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.StrokeCap

@Composable
fun MatixHome(vm: MainViewModel, onAction: (MainAction) -> Unit, onNavigate: (MainDestination) -> Unit) {
    val ui by vm.uiState.collectAsState()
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


    val dark = MaterialTheme.colorScheme.background.luminance() < .5f
    val bg = if (dark) Color(0xFF0A0910) else Color(0xFFEFEDF3)
    val fg = if (dark) Color(0xFFF4F2F8) else Color(0xFF17131F)
    val sub = if (dark) Color(0xFFA9A3B8) else Color(0xFF5E5869)
    val cardColor = if (dark) Color(0xFF17151F) else Color.White
    val line = if (dark) Color(0xFF2A2734) else Color(0xFFE2DEEA)
    val accent = Color(0xFF9B55F5)
    val font = FontFamily(Font(R.font.rokh))
    val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(cardColor).border(1.dp, line, RoundedCornerShape(28.dp))
    val anim = rememberInfiniteTransition(label = "a")
    val spin by anim.animateFloat(0f, 360f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "s")
    val wave by anim.animateFloat(0f, 1f, infiniteRepeatable(tween(1800)), label = "w")
    val drift by anim.animateFloat(-30f, 30f, infiniteRepeatable(tween(14000), RepeatMode.Reverse), label = "d")
    val server = servers.firstOrNull { it.guid == ui.selectedGuid }
    fun mb(b: Long) = "%.1f MB".format(b.coerceAtLeast(0) / 1048576.0)
    fun flag(n: String) = listOf("آلمان|german|🇩🇪" to "🇩🇪", "هلند|nether|🇳🇱" to "🇳🇱", "فنلاند|finland|🇫🇮" to "🇫🇮",
        "ترکیه|turk|🇹🇷" to "🇹🇷", "فرانسه|france|🇫🇷" to "🇫🇷", "انگلیس|england|🇬🇧" to "🇬🇧", "آمریکا|united states|🇺🇸" to "🇺🇸")
        .firstOrNull { (k, _) -> k.split("|").any { n.contains(it, true) } }?.second ?: "🌐"

    @Composable
    fun T(t: String, size: Int = 15, color: Color = fg, modifier: Modifier = Modifier) =
        Text(t, modifier, color = color, fontSize = size.sp, fontFamily = font)

    @Composable
    fun Round(t: String, onClick: () -> Unit) = Box(Modifier.size(44.dp).clip(CircleShape).background(cardColor)
        .border(1.dp, line, CircleShape).clickable(onClick = onClick), Alignment.Center) { T(t, 22) }

    @Composable
    fun Item(title: String, note: String, onClick: (() -> Unit)? = null) {
        Column(card.clickable(enabled = onClick != null) { onClick?.invoke() }.padding(18.dp, 10.dp)) {
            T(title); T(note, 11, sub)
        }
    }

    @Composable
    fun ServerRow(name: String, ms: Long, selected: Boolean, onClick: () -> Unit) {
        Row(card.border(1.dp, if (selected) accent else line, RoundedCornerShape(28.dp)).clickable(onClick = onClick).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            T(flag(name), 24)
            T(name, 14, fg, Modifier.weight(1f))
            T(if (ms > 0) "$ms ms" else if (ms < 0) "قطع" else "—", 13, if (ms < 0) Color(0xFFF87171) else if (ms > 150) Color(0xFFFACC15) else Color(0xFF4ADE80))
        }
    }

    Box(Modifier.fillMaxSize().background(bg)) {
        Canvas(Modifier.fillMaxSize()) {
            val land = listOf(
                "-10,36 -5,48 8,54 20,55 15,69 40,66 100,77 180,66 135,43 122,31 108,11 98,8 80,13 67,25 48,30 43,13 23,38 -5,36",
                "-6,36 10,37 32,31 51,12 40,-3 18,-35 9,-1 -17,15", "114,-22 142,-11 153,-25 150,-37 115,-35",
                "-168,66 -95,72 -60,52 -81,25 -97,27 -87,21 -84,10 -124,40", "-80,9 -35,-7 -58,-35 -75,-50 -81,-5"
            ).map { p -> p.split(" ").map { val (x, y) = it.split(","); x.toFloat() to y.toFloat() } }
            val w = size.width * 1.6f
            val h = w * .5f
            val step = w / 92f
            var y = 0f
            while (y < h) {
                var x = 0f
                while (x < w) {
                    val lon = x / w * 360f - 180f
                    val lat = 84f - y / h * 144f
                    val hit = land.any { p ->
                        var inside = false
                        var j = p.lastIndex
                        for (i in p.indices) {
                            val (ax, ay) = p[i]
                            val (bx, by) = p[j]
                            if ((ay > lat) != (by > lat) && lon < (bx - ax) * (lat - ay) / (by - ay) + ax) inside = !inside
                            j = i
                        }
                        inside
                    }
                    if (hit) drawCircle(accent.copy(alpha = .3f), step * .24f, Offset(x - w * .2f + drift * density, size.height * .2f + y))
                    x += step
                }
                y += step
            }
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                T(listOf("Matix", "سرورها", "تنظیمات", "حساب من", "درباره")[tab], 24, fg, Modifier.weight(1f))
                if (tab < 2) {
                    Round("⛶") { onAction(MainAction.ImportQRcode) }
                    Box {
                        Round("+") { add = true }
                        DropdownMenu(add, { add = false }) {
                            DropdownMenuItem({ T("از کلیپ‌بورد") }, { add = false; onAction(MainAction.ImportClipboard) })
                            DropdownMenuItem({ T("از فایل") }, { add = false; onAction(MainAction.ImportConfigLocal) })
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (tab) {
                    0 -> {
                        Spacer(Modifier.height(28.dp))
                        Box(Modifier.size(220.dp), Alignment.Center) {
                            if (ui.isRunning || searching) Box(Modifier.size(180.dp).graphicsLayer {
                                scaleX = .85f + .35f * wave; scaleY = scaleX; alpha = 1f - wave
                            }.clip(CircleShape).background(accent.copy(alpha = .5f)))
                            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin }) {
                                val st = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                                drawArc(Color(0xFFC79BFF), -90f, 90f, false, style = st)
                                drawArc(accent, 90f, 90f, false, style = st)
                            }
                            val face = Brush.linearGradient(if (dark) listOf(Color(0xFF2A2736), Color(0xFF15131D)) else listOf(Color.White, Color(0xFFE6E4EC)))
                            Box(Modifier.size(176.dp).shadow(18.dp, CircleShape).clip(CircleShape).background(face)
                                .clickable(enabled = !searching) {
                                    if (fast && !ui.isRunning) searching = true else onAction(MainAction.ToggleService)
                                }.padding(20.dp).shadow(6.dp, CircleShape).clip(CircleShape)
                                .background(if (ui.isRunning) Brush.linearGradient(listOf(accent, Color(0xFF5B17AC))) else face), Alignment.Center) {
                                Text("⏻", fontSize = 56.sp, color = if (ui.isRunning) Color.White else sub)
                            }
                        }
                        T(if (searching) "در حال تست سرورها…" else if (ui.isRunning) "متصل · %02d:%02d:%02d".format(seconds / 3600, seconds / 60 % 60, seconds % 60) else "آماده اتصال",
                            15, if (ui.isRunning) accent else sub)
                        Spacer(Modifier.height(28.dp))
                        ServerRow(server?.profile?.remarks ?: "انتخاب سرور", server?.testDelayMillis ?: 0L, false) { tab = 1 }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(Modifier.weight(1f)) { Item("↓ دانلود", mb(down)) }
                            Column(Modifier.weight(1f)) { Item("↑ آپلود", mb(up)) }
                        }
                        Row(card.padding(18.dp, 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            T("حالت سریع", 14, fg, Modifier.weight(1f))
                            Switch(fast, { fast = it })
                        }
                    }
                    1 -> {
                        ui.groups.forEach { g ->
                            val open = g.id == ui.selectedGroupId
                            Row(card.clickable { onAction(MainAction.SelectGroup(g.id)) }.padding(16.dp, 6.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                T((if (open) "⌄ " else "‹ ") + g.remarks, 15, fg, Modifier.weight(1f))
                                if (open) {
                                    Round("↻") { onAction(MainAction.UpdateSubscriptions) }
                                    Round("⚡") { onAction(MainAction.TestRealAllServers) }
                                }
                            }
                            if (open) servers.forEach { x ->
                                ServerRow(x.profile.remarks, x.testDelayMillis, x.guid == ui.selectedGuid) {
                                    onAction(MainAction.SelectServer(x.guid))
                                    if (ui.isRunning) onAction(MainAction.RestartService)
                                }
                            }
                        }
                    }
                    2 -> {
                        T("بهبود اتصال", 12, accent)
                        Item("تنظیمات اتصال", "Fragment، Mux، Sniffing و DNS") { onNavigate(MainDestination.Settings) }
                        Item("مسیریابی", "سایت‌های داخلی مستقیم") { onNavigate(MainDestination.Routing) }
                        Item("پروکسی برنامه‌ها", "انتخاب برنامه‌ها") { onNavigate(MainDestination.PerAppProxy) }
                        T("برنامه", 12, accent)
                        Item("اشتراک‌ها", "افزودن و ویرایش") { onNavigate(MainDestination.Subscriptions) }
                        Item("پشتیبان‌گیری", "ذخیره و بازیابی") { onNavigate(MainDestination.BackupRestore) }
                        Item("گزارش خطا", "برای عیب‌یابی") { onNavigate(MainDestination.Logcat) }
                    }
                    3 -> {
                        val data = runCatching { JSONObject(account!!) }.getOrNull()
                        Item("موجودی کیف پول", "${data?.optLong("wallet") ?: 0} تومان")
                        OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(), label = { T("کد اختصاصی", 12, sub) }, singleLine = true, shape = RoundedCornerShape(28.dp))
                        Button({
                            scope.launch {
                                linking = true
                                val ok = withContext(Dispatchers.IO) { MatixSync.link(context, code) }
                                account = MatixSync.prefs(context).getString("data", null)
                                message = if (ok) "حساب وصل شد" else "اتصال ناموفق بود"
                                linking = false
                            }
                        }, Modifier.fillMaxWidth(), enabled = !linking && code.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6D25C9))) { T("اتصال حساب", 15, Color.White) }
                        if (message.isNotEmpty()) T(message, 13, if (message == "حساب وصل شد") Color(0xFF22C55E) else Color(0xFFEF4444))
                        TextButton({ runCatching { uri.openUri("https://t.me/MatixNETbot?start=app") } }) { T("دریافت کد از ربات", 13, accent) }
                        val subs = data?.optJSONArray("subs")
                        for (i in 0 until (subs?.length() ?: 0)) {
                            val x = subs!!.getJSONObject(i)
                            val days = x.optInt("days")
                            val left = (days - (System.currentTimeMillis() - x.optLong("created")) / 86400000).coerceAtLeast(0)
                            Item(x.optString("name"), "${x.optString("gb")} گیگ · $left روز مانده")
                        }
                    }
                    else -> {
                        T("به نام پروردگار", 20)
                        Image(painterResource(R.drawable.matix_logo), "Matix", Modifier.size(110.dp).clip(RoundedCornerShape(28.dp)))
                        T("Matix", 30)
                        Item("Matix چیست؟", "برنامه اتصال فروشگاه Matix")
                        Item("آموزش", "۱. از ربات کد بگیرید و در «حساب» وارد کنید.\n۲. دکمه وسط را بزنید و VPN را تأیید کنید.\n۳. اگر وصل نشد سرور دیگری انتخاب کنید.")
                        T("بر پایه v2rayNG · GPL-3.0", 11, sub)
                    }
                }
            }
            Row(card.padding(6.dp)) {
                listOf("خانه" to R.drawable.ic_routing_24dp, "سرورها" to R.drawable.ic_subscriptions_24dp, "تنظیمات" to R.drawable.ic_settings_24dp,
                    "حساب" to R.drawable.ic_per_apps_24dp, "درباره" to R.drawable.ic_about_24dp).forEachIndexed { i, (label, ic) ->
                    val tint = if (tab == i) accent else sub
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(if (tab == i) accent.copy(alpha = .22f) else Color.Transparent)
                        .clickable { tab = i }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(painterResource(ic), null, Modifier.size(22.dp), tint = tint)
                        T(label, 11, tint)
                    }
                }
            }
        }
    }
}
