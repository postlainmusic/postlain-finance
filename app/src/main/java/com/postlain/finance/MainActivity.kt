package com.postlain.finance

import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.postlain.finance.ui.theme.*
import kotlinx.coroutines.*
import org.json.*
import java.text.NumberFormat
import java.time.*
import java.util.Locale

val pine: Color @Composable get() = MaterialTheme.colorScheme.onBackground
val rust: Color @Composable get() = MaterialTheme.colorScheme.error
fun cash(n: Long) = NumberFormat.getIntegerInstance(Locale("vi", "VN")).format(n) + " ₫"
fun JSONArray?.rows() = (0 until (this?.length() ?: 0)).map { this!!.getJSONObject(it) }
fun today() = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).toString()
fun role(name: String) = if (name == "husband" || name == "A") "Chồng" else "Vợ"

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private val controller = AppStateController()
    private var splashDone by mutableStateOf(false)
    private var lockError by mutableStateOf("")
    private val lockGraceMs = 5 * 60 * 1000L // 5 minutes background grace

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        route(intent)
    }

    private fun route(i: android.content.Intent) {
        val a = i.action
        if (a == "life.advice") controller.navigate(AppRoute.Reminders)
        if (a in listOf("finance.spend", "finance.earn", "finance.food", "finance.ride")) {
            val seed = json(
                "kind" to if (a == "finance.earn") "income" else "expense",
                "category" to when (a) { "finance.food" -> "Ăn uống"; "finance.ride" -> "Đi lại"; else -> "" }
            )
            controller.update { it.copy(seed = seed, route = AppRoute.QuickEntry) }
        }
        if (a == android.content.Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val uri = i.getParcelableExtra<android.net.Uri>(android.content.Intent.EXTRA_STREAM)
            if (uri?.scheme == "content" && (i.flags and android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
                controller.update { it.copy(seed = json("image" to uri.toString()), route = AppRoute.QuickEntry) }
            }
        }
    }

    fun writing(): Boolean {
        val s = controller.ui.value
        return s.submitting || s.route is AppRoute.QuickEntry || s.route is AppRoute.Allocation || s.route is AppRoute.Assets
    }

    private val secured get() = Build.VERSION.SDK_INT >= 30 && getSystemService(KeyguardManager::class.java).isDeviceSecure

    private fun unlock() {
        lockError = ""
        if (Build.VERSION.SDK_INT >= 30 && secured) {
            BiometricPrompt.Builder(this)
                .setTitle("Mở POSTLAIN Life")
                .setSubtitle("Xác nhận để vào không gian gia đình")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                .build()
                .authenticate(
                    CancellationSignal(),
                    mainExecutor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                            lockError = ""
                            controller.update { it.copy(unlocked = true, lastBackgroundAt = 0L) }
                            runSync()
                        }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED) {
                                lockError = "Không mở khóa được. Chạm Mở khóa để thử lại."
                            }
                        }
                        override fun onAuthenticationFailed() {
                            lockError = "Chưa nhận diện được. Hãy thử lại."
                        }
                    }
                )
        } else {
            controller.update { it.copy(unlocked = true, lastBackgroundAt = 0L) }
            runSync()
        }
    }

    override fun onStop() {
        super.onStop()
        controller.update { it.copy(lastBackgroundAt = System.currentTimeMillis()) }
    }

    override fun onResume() {
        super.onResume()
        Updates.checkNow(this)
        val snap = controller.ui.value
        if (snap.ready && snap.loggedIn) {
            val awayMs = if (snap.lastBackgroundAt > 0L) System.currentTimeMillis() - snap.lastBackgroundAt else 0L
            if (secured && awayMs > lockGraceMs) {
                controller.update { it.copy(unlocked = false) }
            } else if (snap.unlocked && !snap.expired) {
                runSync()
            }
        }
    }

    private fun runSync() {
        if (controller.ui.value.syncing) return
        controller.update { it.copy(syncing = true) }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val err = runCatching { store.sync() }.exceptionOrNull()
                err to runCatching { store.read() }.getOrNull()
            }
            applyResult(result.first, result.second, isSyncOnly = true, success = "")
        }
    }

    private fun runTask(success: String = "", action: () -> Unit) {
        if (controller.ui.value.submitting) return
        controller.update { it.copy(submitting = true, message = "", isError = false) }
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                val err = runCatching { action() }.exceptionOrNull()
                err to runCatching { store.read() }.getOrNull()
            }
            applyResult(result.first, result.second, isSyncOnly = false, success = success)
        }
    }

    private fun applyResult(e: Throwable?, loaded: JSONObject?, isSyncOnly: Boolean, success: String) {
        val nextState = loaded ?: JSONObject()
        val expired = (e is ApiError && e.status == 401 && e.reason == "unauthorized" && nextState.has("session"))
        val msg = when {
            loaded == null -> "Không mở được bộ nhớ đã mã hóa."
            e == null -> if (isSyncOnly) controller.ui.value.message else success
            e is ApiError -> when (e.status) {
                401 -> "Kiểm tra mật khẩu hoặc đăng nhập lại."
                409 -> "Dữ liệu đã đổi. Hãy làm mới rồi kiểm tra lại."
                422 -> "Kiểm tra khoản thiếu và tỷ lệ đóng góp."
                429 -> "Thử lại sau một phút."
                else -> "Không lưu được. Kiểm tra ngày, số tiền và danh mục."
            }
            e is IllegalStateException -> "Hãy đồng bộ các khoản đang chờ trước."
            else -> "Chưa kết nối được. Các khoản có nhãn Chờ gửi đã lưu trên máy."
        }
        controller.update {
            it.copy(
                state = nextState,
                ready = true,
                syncing = if (isSyncOnly) false else it.syncing,
                submitting = if (isSyncOnly) it.submitting else false,
                expired = if (expired) true else if (e == null && nextState.has("session")) false else it.expired,
                message = msg,
                isError = e != null || loaded == null
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = Store(this)
        Reminders.schedule(this)
        runTask { }
        route(intent)
        setContent {
            val drafts = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
            var theme by remember { mutableIntStateOf(getPreferences(0).getInt("theme", 2)) } // Default Obsidian Dark
            val dark = theme >= 2 || (theme == 0 && isSystemInDarkTheme())
            val ui by controller.ui.collectAsState()

            LaunchedEffect(Unit) {
                delay(650)
                splashDone = true
                if (!secured) controller.update { it.copy(unlocked = true) }
            }

            AuraTheme(dark = dark, amoled = theme == 3) {
                val p = LocalGlassPalette.current
                val logged = ui.loggedIn
                val data = ui.data
                val name = ui.loginName
                val route = ui.route

                // Auto smart polling while unlocked on live screens
                LaunchedEffect(logged, ui.unlocked, route) {
                    while (logged && ui.unlocked && route.isRoot) {
                        delay(10000)
                        if (ui.busy || !hasWindowFocus()) continue
                        val prev = ui.state
                        val updated = withContext(Dispatchers.IO) { runCatching { store.poll(prev) }.getOrNull() }
                        if (updated != null && !ui.busy && prev === ui.state) {
                            controller.update { it.copy(state = updated) }
                        }
                    }
                }

                // Auto-trigger BiometricPrompt once splash finishes on secured devices
                LaunchedEffect(splashDone, ui.ready, logged, ui.unlocked) {
                    if (splashDone && ui.ready && logged && !ui.unlocked && secured) {
                        unlock()
                    }
                }

                val goto: (Int) -> Unit = { tab -> controller.navigateTab(tab) }
                val write: (JSONObject) -> Unit = { b -> runTask { store.send(b) } }
                val entry: (JSONObject) -> Unit = { s ->
                    if (s.has("op")) write(s)
                    else controller.update { it.copy(seed = s, route = AppRoute.QuickEntry, captureOpen = false) }
                }

                BackHandler(enabled = !route.isRoot && logged && ui.unlocked) {
                    controller.navigate(AppRoute.Today)
                }

                if (!splashDone || !ui.ready) {
                    SplashVault()
                    return@AuraTheme
                }

                if (!logged) {
                    LivingVaultLogin(
                        existing = name,
                        busy = ui.submitting,
                        errorMessage = if (ui.isError) ui.message else "",
                        onLogin = { n, pass ->
                            controller.update { it.copy(unlocked = true) }
                            runTask { store.login(n, pass) }
                        }
                    )
                    return@AuraTheme
                }

                if (!ui.unlocked) {
                    VaultLockScreen(
                        loginName = name,
                        busy = ui.submitting,
                        errorMessage = lockError,
                        onUnlock = { unlock() }
                    )
                    return@AuraTheme
                }

                val alertCount = data?.optJSONArray("insights").rows().ifEmpty { data?.optJSONArray("advice").rows() }
                    .count { it.optInt("priority") >= 2 }
                val queue = ui.state.optJSONArray("queue").rows()

                Box(Modifier.fillMaxSize()) {
                    AmbientCausticBackdrop(animate = true)

                    Column(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp)
                    ) {
                        // Minimalist Global Header
                        Row(
                            Modifier.fillMaxWidth().height(54.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!route.isRoot) {
                                IconButton(onClick = { controller.navigate(AppRoute.Today) }) {
                                    Icon(Icons.Rounded.ArrowBack, "Quay lại", tint = p.ink)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text("POSTLAIN LIFE", style = MaterialTheme.typography.labelSmall, letterSpacing = 1.6.sp, color = p.inkMuted, maxLines = 1)
                                Text(role(name), fontSize = 12.sp, color = p.ink, fontWeight = FontWeight.Medium)
                            }
                            IconButton(onClick = { controller.navigate(AppRoute.LifeHub) }) {
                                Icon(Icons.Rounded.Search, "Tìm kiếm", tint = p.ink)
                            }
                            Box {
                                IconButton(onClick = { controller.navigate(AppRoute.Reminders) }) {
                                    Icon(Icons.Rounded.NotificationsNone, "Nhắc nhở", tint = p.ink)
                                }
                                if (alertCount > 0) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).offset(x = (-8).dp, y = 8.dp)
                                            .size(8.dp).clip(CircleShape).background(p.gold)
                                    )
                                }
                            }
                            Box(
                                Modifier.size(34.dp).clip(CircleShape)
                                    .background(if (name == "wife") p.goldSoft else p.emeraldSoft)
                                    .border(0.75.dp, if (name == "wife") p.gold else p.emerald, CircleShape)
                                    .clickable { controller.navigate(AppRoute.Settings) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(role(name).take(1), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = if (name == "wife") p.gold else p.emerald)
                            }
                        }

                        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = p.emerald, trackColor = Color.Transparent)
                        if (ui.message.isNotEmpty()) {
                            Text(
                                ui.message,
                                color = if (ui.isError) p.coral else p.emerald,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        if (Updates.needPermission && route !is AppRoute.Settings) {
                            TextButton(onClick = { controller.navigate(AppRoute.Settings) }) {
                                Text("Có bản mới · Mở Cài đặt", color = p.gold)
                            }
                        }
                        if (queue.isNotEmpty()) {
                            Text("Đã lưu trên máy · ${queue.size} thay đổi chờ đồng bộ", color = p.inkMuted, fontSize = 12.sp)
                        }

                        // Money Segmented Glass Bar when inside Money ecosystem
                        val moneySection = when (route) {
                            is AppRoute.Money -> route.section
                            is AppRoute.Ledger -> 1
                            is AppRoute.Allocation -> 2
                            is AppRoute.Assets -> 3
                            is AppRoute.Outlook -> 4
                            else -> -1
                        }
                        if (moneySection >= 0) {
                            Spacer(Modifier.height(6.dp))
                            GlassSegmentedBar(
                                items = listOf("Tổng quan", "Giao dịch", "Kế hoạch", "Ví & Quỹ", "Dự báo"),
                                selectedIndex = moneySection,
                                onSelect = { idx ->
                                    controller.navigate(
                                        when (idx) {
                                            0 -> AppRoute.Money(0)
                                            1 -> AppRoute.Ledger
                                            2 -> AppRoute.Allocation
                                            3 -> AppRoute.Assets(0)
                                            else -> AppRoute.Outlook
                                        }
                                    )
                                }
                            )
                            Spacer(Modifier.height(6.dp))
                        }

                        AnimatedContent(
                            targetState = route,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                            label = "routeScreen"
                        ) { r ->
                            when {
                                data == null -> AuraEmpty("Chưa có dữ liệu trên máy", "POSTLAIN sẽ tự đồng bộ khi kết nối trở lại.")
                                r is AppRoute.Today -> TodaySpace(data, ui.state, goto, entry, write)
                                r is AppRoute.Money -> Home(data, ui.state, goto, entry) { key -> runTask { store.hint(remove = key) } }
                                r is AppRoute.LifeHub -> SpaceIndex(data, goto)
                                r is AppRoute.Us -> UsSpace(data, goto)
                                r is AppRoute.Reminders -> ReminderSettings(data)
                                r is AppRoute.Trash -> TrashScreen(data, ui.submitting, write)
                                r is AppRoute.LifeDomain -> key(r.domainKey) {
                                    val sp = spaces.first { it.key == r.domainKey }
                                    LifeModule(sp, data, ui.submitting, write, entry, goto)
                                }
                                r is AppRoute.Ledger -> Ledger(data, queue, ui.submitting, write, entry)
                                r is AppRoute.QuickEntry -> drafts.SaveableStateProvider(ui.seed.hashCode()) {
                                    Quick(data, ui.seed, ui.submitting) { b ->
                                        val hint = ui.seed.optString("key")
                                        runTask { store.send(b); if (hint.isNotEmpty()) store.hint(remove = hint) }
                                        controller.navigate(AppRoute.Ledger)
                                    }
                                }
                                r is AppRoute.Allocation -> Allocation(data, ui.submitting, write)
                                r is AppRoute.Reports -> Reports(data)
                                r is AppRoute.Outlook -> Outlook(data)
                                r is AppRoute.Calculator -> Calculator()
                                r is AppRoute.FamilyLegacy -> Family(data, ui.submitting, write, goto, entry)
                                r is AppRoute.Assets -> Assets(data, ui.submitting, write, entry, r.initial)
                                r is AppRoute.Settings -> Settings(
                                    name, ui.submitting,
                                    { oldPass, newPass -> runTask("Đã đổi mật khẩu.") { store.login(name, oldPass, newPass) } },
                                    { runTask { store.logout() } },
                                    theme, { theme = it; getPreferences(0).edit().putInt("theme", it).apply() },
                                    ui.state.optBoolean("listen"), { on -> runTask { store.listen(on) } },
                                    { runTask("Đã đăng xuất thiết bị khác.") { store.revoke() } }
                                )
                            }
                        }
                    }

                    // Peak Floating Radial Glass Orb Navigation
                    if (data != null && route !is AppRoute.QuickEntry) {
                        RadialGlassOrb(
                            currentRoute = route,
                            syncing = ui.syncing,
                            alertCount = alertCount,
                            onNavigate = { controller.navigate(it) },
                            onCreate = { controller.openCapture(true) },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }

                    // Smart Capture Modal right in place
                    if (ui.captureOpen && data != null) {
                        SmartCaptureSheet(
                            currentRoute = route,
                            busy = ui.submitting,
                            onClose = { controller.openCapture(false) },
                            onNavigate = { controller.navigate(it) },
                            onEntry = entry,
                            onQuickSave = { b -> write(b) }
                        )
                    }
                }
            }
        }
    }
}

@Composable fun Heading(title: String) = Text(title, style = MaterialTheme.typography.headlineLarge, color = pine)

@Composable fun Panel(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), radius = 20.dp, contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable fun Line(title: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = LocalGlassPalette.current.inkMuted, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.SemiBold, color = pine, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
    }
}

@Composable fun Field(title: String, value: String, password: Boolean = false, number: Boolean = false, onValue: (String) -> Unit) {
    val p = LocalGlassPalette.current
    TextField(
        value,
        { v -> if (!number || (v.all { it in '0'..'9' } && v.length <= 13)) onValue(v) },
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        label = { Text(title) },
        singleLine = true,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = when { password -> KeyboardType.Password; number -> KeyboardType.Number; else -> KeyboardType.Text }),
        colors = TextFieldDefaults.colors(
            unfocusedContainerColor = p.surface1,
            focusedContainerColor = p.surface2,
            unfocusedIndicatorColor = Color.Transparent,
            focusedIndicatorColor = p.emerald,
            unfocusedTextColor = p.ink,
            focusedTextColor = p.ink
        )
    )
}

@Composable fun Choices(labels: List<String>, index: Int, choose: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, n ->
            GlassPill(label = n, selected = index == i, onClick = { choose(i) })
        }
    }
}

@Composable fun Form(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable fun Settings(
    name: String,
    busy: Boolean,
    change: (String, String) -> Unit,
    logout: () -> Unit,
    theme: Int,
    pick: (Int) -> Unit,
    listen: Boolean,
    toggle: (Boolean) -> Unit,
    revoke: () -> Unit
) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val p = LocalGlassPalette.current
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    Form {
        AuraEyebrow("CÀI ĐẶT & BẢO MẬT")
        Heading("Cài đặt · " + role(name))
        GlassCard(radius = 22.dp) {
            AuraEyebrow("Giao diện Liquid Glass")
            Spacer(Modifier.height(8.dp))
            Choices(listOf("Hệ thống", "Sáng", "Obsidian", "AMOLED"), theme, pick)
        }
        GlassCard(radius = 22.dp) {
            AuraEyebrow("Cập nhật ứng dụng")
            Spacer(Modifier.height(6.dp))
            UpdateSettings()
        }
        GlassCard(radius = 22.dp) {
            Text("Đối chiếu thông báo ngân hàng / ví", fontWeight = FontWeight.SemiBold, color = p.ink)
            Spacer(Modifier.height(4.dp))
            Text("Hỗ trợ 14 ngân hàng & ví VN, đọc nội dung đầy đủ (bigText), tự lọc chặn mã OTP/PIN và gợi ý gộp chuyển khoản nội bộ.", fontSize = 13.sp, color = p.inkMuted)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = listen, onCheckedChange = toggle, enabled = !busy)
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) {
                    Text("Cấp quyền thông báo", color = p.emerald)
                }
            }
        }
        GlassCard(radius = 22.dp) {
            Text("Đổi mật khẩu", fontWeight = FontWeight.SemiBold, color = p.ink)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Mật khẩu hiện tại", old, true) { old = it }
                Field("Mật khẩu mới", new, true) { new = it }
                Field("Nhập lại", again, true) { again = it }
                Button(
                    enabled = !busy && old.isNotEmpty() && new.isNotEmpty() && new == again && old != new,
                    shape = RoundedCornerShape(16.dp),
                    onClick = { change(old, new); old = ""; new = ""; again = "" }
                ) { Text("Đổi mật khẩu") }
            }
        }
        OutlinedButton(onClick = revoke, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Đăng xuất thiết bị khác") }
        OutlinedButton(enabled = !busy, onClick = logout, modifier = Modifier.fillMaxWidth()) { Text("Đăng xuất và xóa bản lưu trên máy", color = p.coral) }
        Spacer(Modifier.height(84.dp))
    }
}
