@file:OptIn(ExperimentalMaterial3Api::class)

package vn.baotien.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Green = Color(0xFF15803D)
private val Red = Color(0xFFB91C1C)

private fun money(v: Long) = NumberFormat.getInstance(Locale.getDefault()).format(v) + " ₫"
private fun fmtTime(ts: Long) = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date(ts))

private fun startOfDay(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun startOfMonth(): Long = Calendar.getInstance().apply {
    set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun open(ctx: Context, i: Intent) {
    try { ctx.startActivity(i) } catch (_: Exception) {}
}

private fun listenerOn(ctx: Context) =
    NotificationManagerCompat.getEnabledListenerPackages(ctx).contains(ctx.packageName)

private fun loadApps(ctx: Context): List<AppItem> {
    val pm = ctx.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return pm.queryIntentActivities(i, 0)
        .map { AppItem(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.name.lowercase() }
}

private val BANK_HINT = Regex(
    "(?i)bank|ngân hàng|ngan hang|momo|zalopay|vcb|bidv|vietin|techcom|mbbank|acb|tpb|vpb|agri|sacom|shb|ocb|msb|hdbank|seabank|vnpay"
)

private fun looksLikeBank(a: AppItem) = BANK_HINT.containsMatchIn(a.name) || BANK_HINT.containsMatchIn(a.pkg)

private fun installed(ctx: Context, pkg: String) = try {
    ctx.packageManager.getPackageInfo(pkg, 0); true
} catch (_: Exception) { false }

@Composable
fun App() {
    var tab by remember { mutableIntStateOf(0) }
    Scaffold(bottomBar = {
        NavigationBar {
            NavigationBarItem(tab == 0, { tab = 0 }, { Text("🏠") }, label = { Text(stringResource(R.string.nav_home)) })
            NavigationBarItem(tab == 1, { tab = 1 }, { Text("📊") }, label = { Text(stringResource(R.string.nav_tx)) })
            NavigationBarItem(tab == 2, { tab = 2 }, { Text("⚙️") }, label = { Text(stringResource(R.string.nav_settings)) })
        }
    }) { pad ->
        when (tab) {
            0 -> Home(pad)
            1 -> TxScreen(pad)
            else -> SettingsScreen(pad)
        }
    }
}

@Composable
private fun Box1(content: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        Column(Modifier.padding(14.dp), content = content)
    }
}

@Composable
private fun TxRow(t: Tx) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(t.bank, fontWeight = FontWeight.Medium)
            Text("${fmtTime(t.ts)} · ${stringResource(if (t.type == "in") R.string.type_in else R.string.type_out)}", fontSize = 12.sp)
        }
        Text(
            (if (t.type == "in") "+" else "−") + money(t.amount),
            color = if (t.type == "in") Green else Red,
            fontWeight = FontWeight.SemiBold
        )
    }
    HorizontalDivider()
}

@Composable
fun Home(pad: PaddingValues) {
    val ctx = LocalContext.current
    val db = remember { Db(ctx) }
    @Suppress("UNUSED_VARIABLE") val v = Bus.version.intValue
    val day = startOfDay()
    val inn = db.sum("in", day)
    val out = db.sum("out", day)
    val recent = db.list("all", 8)
    Column(
        Modifier.padding(pad).statusBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Text(stringResource(R.string.nav_home), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Box1 {
            Text(stringResource(R.string.today))
            Text(stringResource(R.string.today_in, money(inn)), color = Green, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.today_out, money(out)), color = Red, fontWeight = FontWeight.SemiBold)
        }
        Box1 {
            Text(stringResource(R.string.recent), fontWeight = FontWeight.Bold)
            if (recent.isEmpty()) Text(stringResource(R.string.empty), fontSize = 13.sp)
            recent.forEach { TxRow(it) }
        }
    }
}

@Composable
fun TxScreen(pad: PaddingValues) {
    val ctx = LocalContext.current
    val db = remember { Db(ctx) }
    @Suppress("UNUSED_VARIABLE") val v = Bus.version.intValue
    var filter by remember { mutableStateOf("all") }
    val month = startOfMonth()
    val list = db.list(filter, 300)
    Column(Modifier.padding(pad).statusBarsPadding().padding(16.dp)) {
        Text(stringResource(R.string.tx_title), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(filter == "all", { filter = "all" }, { Text(stringResource(R.string.f_all)) })
            FilterChip(filter == "in", { filter = "in" }, { Text(stringResource(R.string.f_in)) })
            FilterChip(filter == "out", { filter = "out" }, { Text(stringResource(R.string.f_out)) })
        }
        Spacer(Modifier.height(8.dp))
        Box1 {
            Text(stringResource(R.string.month_report), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.month_in, money(db.sum("in", month))), color = Green)
            Text(stringResource(R.string.month_out, money(db.sum("out", month))), color = Red)
        }
        LazyColumn(Modifier.weight(1f)) { items(list) { TxRow(it) } }
    }
}

private fun buildPerms(): List<Pair<String, Int>> = buildList {
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS to R.string.perm_notif)
    add(Manifest.permission.RECORD_AUDIO to R.string.perm_audio)
    add(Manifest.permission.CAMERA to R.string.perm_camera)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.READ_MEDIA_IMAGES to R.string.perm_images)
    else add(Manifest.permission.READ_EXTERNAL_STORAGE to R.string.perm_storage)
}

@Composable
fun SettingsScreen(pad: PaddingValues) {
    val ctx = LocalContext.current
    @Suppress("UNUSED_VARIABLE") val resume = Bus.resume.intValue
    var tick by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val t0 = tick
    var enabled by remember { mutableStateOf(Prefs.enabled(ctx)) }
    var voice by remember { mutableStateOf(Prefs.voice(ctx)) }
    var readAll by remember { mutableStateOf(Prefs.readAll(ctx)) }
    val speaker = remember { Speaker(ctx) }
    DisposableEffect(Unit) { onDispose { speaker.shutdown() } }
    val perms = remember { buildPerms() }
    val listenerIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tick++
        if (!listenerOn(ctx)) open(ctx, listenerIntent)
    }
    val pkgUri = Uri.parse("package:${ctx.packageName}")

    Column(
        Modifier.padding(pad).statusBarsPadding().padding(16.dp).verticalScroll(rememberScrollState())
    ) {
        Text(stringResource(R.string.settings), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))

        Box1 {
            Text(stringResource(R.string.listen_title), fontWeight = FontWeight.Bold)
            Text(stringResource(if (listenerOn(ctx)) R.string.listen_on else R.string.listen_off))
            Spacer(Modifier.height(8.dp))
            Button({ open(ctx, listenerIntent) }) { Text(stringResource(R.string.listen_open)) }
            Text(
                stringResource(R.string.listen_hint),
                fontSize = 12.sp
            )
            OutlinedButton({ open(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, pkgUri)) }) {
                Text(stringResource(R.string.app_info))
            }
        }

        Box1 {
            Text(stringResource(R.string.voice_title), fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.voice_read), Modifier.weight(1f))
                Switch(voice, { voice = it; Prefs.setVoice(ctx, it) })
            }
            Button({ speaker.say(Parser.speech(ctx, ctx.getString(R.string.test_bank), "in", 1500000)) }) { Text(stringResource(R.string.voice_test)) }
            Text(stringResource(R.string.voice_hint), fontSize = 12.sp)
        }

        Box1 {
            Text(stringResource(R.string.perm_title), fontWeight = FontWeight.Bold)
            perms.forEach { (p, label) ->
                val ok = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
                Text((if (ok) "✅ " else "❌ ") + stringResource(label))
            }
            Spacer(Modifier.height(8.dp))
            Button({ launcher.launch(perms.map { it.first }.toTypedArray()) }) { Text(stringResource(R.string.perm_all)) }
            OutlinedButton({
                open(ctx, Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkgUri))
            }) { Text(stringResource(R.string.perm_battery)) }
        }

        Box1 {
            Text(stringResource(R.string.apps_title), fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.apps_hint), fontSize = 12.sp)
            val apps = remember { loadApps(ctx) }
            var query by remember { mutableStateOf("") }
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.apps_search)) }, singleLine = true
            )
            OutlinedButton({
                enabled = enabled + apps.filter { looksLikeBank(it) }.map { it.pkg }
                Prefs.setEnabled(ctx, enabled)
            }) { Text(stringResource(R.string.apps_auto)) }
            apps.filter { query.isBlank() || it.name.contains(query, true) }.forEach { a ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(a.name)
                        Text(a.pkg, fontSize = 11.sp)
                    }
                    Switch(a.pkg in enabled, { on ->
                        enabled = if (on) enabled + a.pkg else enabled - a.pkg
                        Prefs.setEnabled(ctx, enabled)
                    })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.apps_readall))
                    Text(stringResource(R.string.apps_readall_hint), fontSize = 12.sp)
                }
                Switch(readAll, { readAll = it; Prefs.setReadAll(ctx, it) })
            }
        }

        Box1 {
            Text(stringResource(R.string.test_title), fontWeight = FontWeight.Bold)
            Button({
                val tb = ctx.getString(R.string.test_bank)
                Db(ctx).insert(Tx(0, System.currentTimeMillis(), tb, 1_500_000, "in", ctx.getString(R.string.test_body)))
                Bus.version.intValue++
                if (voice) speaker.say(Parser.speech(ctx, tb, "in", 1_500_000))
            }) { Text(stringResource(R.string.test_make)) }
        }
    }
}
