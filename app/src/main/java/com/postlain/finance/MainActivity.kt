package com.postlain.finance

import android.app.KeyguardManager
import android.content.Intent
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
import androidx.compose.ui.platform.LocalContext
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
fun role(name: String) = if (name == "husband" || name == "A") "Anh" else "Em"

class MainActivity : ComponentActivity() {
    private lateinit var store: Store
    private val controller = AppStateController()
    private var splashDone by mutableStateOf(false)
    private var lockError by mutableStateOf("")

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        route(intent)
    }

    private fun route(i: Intent) {
        val a = i.action
        if (a == "life.advice") controller.navigate(AppRoute.Notifications)
        if (a in listOf("finance.spend", "finance.earn", "finance.food", "finance.ride")) {
            val seed = json(
                "kind" to if (a == "finance.earn") "income" else "expense",
                "category" to when (a) { "finance.food" -> "Ăn uống"; "finance.ride" -> "Đi lại"; else -> "" }
            )
            controller.update { it.copy(seed = seed, route = AppRoute.QuickEntry) }
        }
        if (a == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val uri = i.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
            if (uri?.scheme == "content" && (i.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0) {
                controller.update { it.copy(seed = json("image" to uri.toString()), route = AppRoute.QuickEntry) }
            }
        }
    }

    fun writing(): Boolean {
        val s = controller.ui.value
        return s.submitting || s.route is AppRoute.QuickEntry || s.route is AppRoute.Allocation || s.route is AppRoute.Assets
    }

    private val secured get() = Build.VERSION.SDK_INT >= 30 && AppPrefs.bioEnabled(this) && getSystemService(KeyguardManager::class.java).isDeviceSecure

    private fun unlock() {
        lockError = ""
        if (Build.VERSION.SDK_INT >= 30 && secured) {
            // BIOMETRIC_WEAK or DEVICE_CREDENTIAL enables BOTH 2D/3D Face Unlock and Fingerprint across Android phones.
            val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
            runCatching {
                BiometricPrompt.Builder(this)
                    .setTitle("Mở POSTLAIN Life")
                    .setSubtitle("Dùng Khuôn mặt, Vân tay hoặc mã khóa máy")
                    .setAllowedAuthenticators(authenticators)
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
                                    lockError = "Không mở được sinh trắc học. Bạn có thể bấm Nhập mật khẩu tài khoản bên dưới."
                                }
                            }
                            override fun onAuthenticationFailed() {
                                lockError = "Chưa nhận diện được. Hãy thử lại hoặc dùng mật khẩu."
                            }
                        }
                    )
            }.onFailure {
                lockError = "Thiết bị chưa hỗ trợ sinh trắc học này. Hãy mở bằng mật khẩu tài khoản."
            }
        } else {
            controller.update { it.copy(unlocked = true, lastBackgroundAt = 0L) }
            runSync()
        }
    }

    private fun unlockWithPassword(loginName: String, password: String) {
        if (controller.ui.value.submitting) return
        lockError = ""
        controller.update { it.copy(submitting = true) }
        lifecycleScope.launch {
            val err = withContext(Dispatchers.IO) {
                runCatching { store.login(loginName.ifBlank { "husband" }, password) }.exceptionOrNull()
            }
            val loaded = withContext(Dispatchers.IO) { runCatching { store.read() }.getOrNull() }
            if (err == null && loaded != null) {
                lockError = ""
                controller.update { it.copy(state = loaded, unlocked = true, submitting = false, lastBackgroundAt = 0L, expired = false, isError = false, message = "") }
            } else {
                lockError = "Mật khẩu chưa đúng hoặc chưa có mạng. Vui lòng kiểm tra lại."
                controller.update { it.copy(submitting = false) }
            }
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
            val mins = AppPrefs.autoLockMinutes(this)
            val graceMs = if (mins < 0) Long.MAX_VALUE else mins * 60_000L
            val awayMs = if (snap.lastBackgroundAt > 0L) System.currentTimeMillis() - snap.lastBackgroundAt else 0L
            if (secured && awayMs > graceMs) {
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
            var theme by remember { mutableIntStateOf(getPreferences(0).getInt("theme", 2)) } // Default Dark Metallic Blue-Purple-Black
            val dark = theme >= 2 || (theme == 0 && isSystemInDarkTheme())
            val ui by controller.ui.collectAsState()
            var tabLoadingTitle by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(Unit) {
                delay(520)
                splashDone = true
                if (!secured) controller.update { it.copy(unlocked = true) }
            }

            AuraTheme(dark = dark, amoled = theme == 3) {
                val p = LocalGlassPalette.current
                val logged = ui.loggedIn
                val data = ui.data
                val name = ui.loginName
                val route = ui.route
                val displayName = if (name == "wife") AppPrefs.partnerB(this@MainActivity) else AppPrefs.partnerA(this@MainActivity)

                // Smooth branded metallic micro-loading transition between primary tabs
                val switchRoute: (AppRoute) -> Unit = { target ->
                    if (target != route) {
                        val title = when (target) {
                            is AppRoute.Today -> "Không gian Hôm nay"
                            is AppRoute.Money -> "Trung tâm Tài chính"
                            is AppRoute.LifeHub -> "Cuộc sống gia đình"
                            is AppRoute.Us -> "Hồ sơ Cá nhân & Chúng ta"
                            is AppRoute.Notifications -> "Thông báo & Ngân hàng"
                            is AppRoute.Settings -> "Cài đặt hệ thống"
                            else -> null
                        }
                        controller.navigate(target)
                        if (title != null) {
                            tabLoadingTitle = title
                        }
                    }
                }
                LaunchedEffect(tabLoadingTitle) {
                    if (tabLoadingTitle != null) {
                        delay(190)
                        tabLoadingTitle = null
                    }
                }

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

                LaunchedEffect(splashDone, ui.ready, logged, ui.unlocked) {
                    if (splashDone && ui.ready && logged && !ui.unlocked && secured) {
                        unlock()
                    }
                }

                val goto: (Int) -> Unit = { tab -> switchRoute(AppRoute.fromLegacyTab(tab)) }
                val write: (JSONObject) -> Unit = { b -> runTask { store.send(b) } }
                val entry: (JSONObject) -> Unit = { s ->
                    if (s.has("op")) write(s)
                    else controller.update { it.copy(seed = s, route = AppRoute.QuickEntry, captureOpen = false) }
                }

                BackHandler(enabled = !route.isRoot && logged && ui.unlocked) {
                    switchRoute(AppRoute.Today)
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
                        onUnlock = { unlock() },
                        onPasswordUnlock = { pass -> unlockWithPassword(name, pass) }
                    )
                    return@AuraTheme
                }

                val hintsCount = ui.state.optJSONArray("hints").rows().size
                val alertCount = hintsCount + data?.optJSONArray("insights").rows().ifEmpty { data?.optJSONArray("advice").rows() }
                    .count { it.optInt("priority") >= 2 }
                val queue = ui.state.optJSONArray("queue").rows()

                val dockDestinations = remember {
                    listOf(
                        AuraDestination("Hôm nay", Icons.Rounded.Home, 0),
                        AuraDestination("Tài chính", Icons.Rounded.AccountBalanceWallet, 19),
                        AuraDestination("Ghi nhanh", Icons.Rounded.Add, 2),
                        AuraDestination("Cuộc sống", Icons.Rounded.GridView, 4),
                        AuraDestination("Cá nhân", Icons.Rounded.Person, 25)
                    )
                }
                val activeDockTab = when (route) {
                    is AppRoute.Today -> 0
                    is AppRoute.Money, is AppRoute.Ledger, is AppRoute.Allocation, is AppRoute.Assets, is AppRoute.Outlook, is AppRoute.Reports, is AppRoute.Calculator -> 19
                    is AppRoute.LifeHub, is AppRoute.LifeDomain -> 4
                    is AppRoute.Us, is AppRoute.Settings, is AppRoute.Trash -> 25
                    else -> 0
                }

                Box(Modifier.fillMaxSize()) {
                    AmbientCausticBackdrop(animate = true)

                    Column(
                        Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .padding(horizontal = 18.dp)
                    ) {
                        // Crisp Personalized Metallic Header
                        Row(
                            Modifier.fillMaxWidth().height(54.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!route.isRoot) {
                                IconButton(onClick = { switchRoute(AppRoute.Today) }) {
                                    Icon(Icons.Rounded.ArrowBack, "Quay lại", tint = p.ink)
                                }
                            }
                            Column(Modifier.weight(1f)) {
                                Text("POSTLAIN Life", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.accent, maxLines = 1)
                                Text("Xin chào $displayName", fontSize = 15.sp, color = p.ink, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Box {
                                IconButton(onClick = { switchRoute(AppRoute.Notifications) }) {
                                    Icon(Icons.Rounded.NotificationsNone, "Thông báo", tint = p.ink)
                                }
                                if (alertCount > 0) {
                                    Box(
                                        Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = 6.dp)
                                            .size(16.dp).clip(CircleShape).background(p.coral),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(alertCount.coerceAtMost(9).toString(), color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            IconButton(onClick = { switchRoute(AppRoute.Settings) }) {
                                Icon(Icons.Rounded.Settings, "Cài đặt", tint = p.ink)
                            }
                        }

                        if (ui.busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp), color = p.accent, trackColor = Color.Transparent)
                        if (ui.message.isNotEmpty()) {
                            Text(
                                ui.message,
                                color = if (ui.isError) p.coral else p.emerald,
                                fontSize = 12.5.sp,
                                modifier = Modifier.padding(vertical = 2.dp)
                            )
                        }
                        if (Updates.needPermission && route !is AppRoute.Settings) {
                            TextButton(onClick = { switchRoute(AppRoute.Settings) }) {
                                Text("Có bản mới · Mở Cài đặt", color = p.gold, fontWeight = FontWeight.Bold)
                            }
                        }
                        if (queue.isNotEmpty()) {
                            Text("Đã lưu trên máy · ${queue.size} thay đổi chờ đồng bộ", color = p.inkMuted, fontSize = 12.sp)
                        }

                        // Finance 4-Section Bar matching prototype
                        val moneySection = when (route) {
                            is AppRoute.Money -> route.section
                            is AppRoute.Ledger -> 1
                            is AppRoute.Assets -> 2
                            is AppRoute.Allocation -> 3
                            is AppRoute.Outlook, is AppRoute.Reports, is AppRoute.Calculator -> 4
                            else -> -1
                        }
                        if (moneySection >= 0) {
                            Spacer(Modifier.height(4.dp))
                            GlassSegmentedBar(
                                items = listOf("Tổng quan", "Sổ & Lịch", "Ví & Nợ", "Chia lương", "Công cụ"),
                                selectedIndex = moneySection,
                                onSelect = { idx ->
                                    controller.navigate(
                                        when (idx) {
                                            0 -> AppRoute.Money(0)
                                            1 -> AppRoute.Ledger
                                            2 -> AppRoute.Assets(0)
                                            3 -> AppRoute.Allocation
                                            else -> AppRoute.Outlook
                                        }
                                    )
                                }
                            )
                            Spacer(Modifier.height(6.dp))
                        }

                        AnimatedContent(
                            targetState = route,
                            transitionSpec = { fadeIn(tween(170)) togetherWith fadeOut(tween(110)) },
                            label = "routeScreen"
                        ) { r ->
                            when {
                                data == null -> AuraEmpty("Chưa có dữ liệu trên máy", "POSTLAIN Life sẽ tự đồng bộ khi có kết nối.")
                                r is AppRoute.Today -> TodaySpace(data, ui.state, goto, entry, write)
                                r is AppRoute.Money -> Home(data, ui.state, goto, entry) { key -> runTask { store.hint(remove = key) } }
                                r is AppRoute.LifeHub -> SpaceIndex(data, goto)
                                r is AppRoute.Us -> UsSpace(data, goto)
                                r is AppRoute.Notifications -> NotificationsScreen(
                                    data = data,
                                    state = ui.state,
                                    onApproveHint = { h -> entry(h) },
                                    onDismissHint = { key -> runTask { store.hint(remove = key) } },
                                    onOpenReminders = { switchRoute(AppRoute.Reminders) },
                                    onOpenSettings = { switchRoute(AppRoute.Settings) }
                                )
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
                                    name = name,
                                    busy = ui.submitting,
                                    change = { oldPass, newPass -> runTask("Đã đổi mật khẩu.") { store.login(name, oldPass, newPass) } },
                                    logout = { runTask { store.logout() } },
                                    theme = theme,
                                    pick = { theme = it; getPreferences(0).edit().putInt("theme", it).apply() },
                                    listen = ui.state.optBoolean("listen"),
                                    toggle = { on -> runTask { store.listen(on) } },
                                    revoke = { runTask("Đã đăng xuất thiết bị khác.") { store.revoke() } },
                                    onLockNow = { controller.update { it.copy(unlocked = false) } },
                                    onOpenReminders = { switchRoute(AppRoute.Reminders) }
                                )
                            }
                        }
                    }

                    // Floating Personalized Google-Metallic Bottom Dock
                    if (data != null && route !is AppRoute.QuickEntry && route !is AppRoute.Settings && route !is AppRoute.Notifications) {
                        Box(Modifier.align(Alignment.BottomCenter)) {
                            AuraBottomBar(
                                items = dockDestinations,
                                selectedTab = activeDockTab,
                                onSelect = { tab -> goto(tab) },
                                onCreate = { controller.openCapture(true) }
                            )
                        }
                    }

                    // Branded Metallic Loading Overlay during tab transitions
                    AnimatedVisibility(
                        visible = tabLoadingTitle != null,
                        enter = fadeIn(tween(80)),
                        exit = fadeOut(tween(150))
                    ) {
                        MetallicTabLoader(title = tabLoadingTitle ?: "POSTLAIN Life")
                    }

                    // Deep Multi-Mode Capture Sheet
                    if (ui.captureOpen && data != null) {
                        SmartCaptureSheet(
                            currentRoute = route,
                            busy = ui.submitting,
                            onClose = { controller.openCapture(false) },
                            onNavigate = { switchRoute(it) },
                            onEntry = entry,
                            onQuickSave = { b -> write(b) },
                            onBatchSave = { items ->
                                runTask("Đã lưu ${items.size} khoản.") {
                                    items.forEach { b -> store.send(b) }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable fun Heading(title: String) = Text(title, style = MaterialTheme.typography.headlineLarge, color = LocalGlassPalette.current.ink)

@Composable fun Panel(content: @Composable ColumnScope.() -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), radius = 20.dp, contentPadding = PaddingValues(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable fun Line(title: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = LocalGlassPalette.current.inkMuted, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.SemiBold, color = LocalGlassPalette.current.ink, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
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
            unfocusedContainerColor = p.surface2,
            focusedContainerColor = p.surface2,
            unfocusedIndicatorColor = Color.Transparent,
            focusedIndicatorColor = p.accent,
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
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun Settings(
    name: String,
    busy: Boolean,
    change: (String, String) -> Unit,
    logout: () -> Unit,
    theme: Int,
    pick: (Int) -> Unit,
    listen: Boolean,
    toggle: (Boolean) -> Unit,
    revoke: () -> Unit,
    onLockNow: () -> Unit,
    onOpenReminders: () -> Unit
) {
    val ctx = LocalContext.current
    val p = LocalGlassPalette.current
    var old by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    var nameA by remember { mutableStateOf(AppPrefs.partnerA(ctx)) }
    var nameB by remember { mutableStateOf(AppPrefs.partnerB(ctx)) }
    var bioOn by remember { mutableStateOf(AppPrefs.bioEnabled(ctx)) }
    var lockMin by remember { mutableIntStateOf(AppPrefs.autoLockMinutes(ctx)) }
    var bankTick by remember { mutableIntStateOf(0) }

    Form {
        AuraEyebrow("CÀI ĐẶT HỆ THỐNG")
        Heading("Cài đặt · ${if (name == "wife") nameB else nameA}")

        // 1. Theme selector
        GlassCard(radius = 22.dp) {
            AuraEyebrow("Giao diện Kim loại")
            Spacer(Modifier.height(10.dp))
            Choices(listOf("Hệ thống", "Sáng Bạc", "Xanh Tím Tối", "AMOLED Đen"), theme, pick)
        }

        // 2. Partner nicknames
        GlassCard(radius = 22.dp) {
            AuraEyebrow("Tên gọi hai vợ chồng")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) {
                    Field("Hồ sơ 1", nameA) { nameA = it; AppPrefs.setPartnerA(ctx, it) }
                }
                Box(Modifier.weight(1f)) {
                    Field("Hồ sơ 2", nameB) { nameB = it; AppPrefs.setPartnerB(ctx, it) }
                }
            }
        }

        // 3. Real 14-bank notification listener controls
        GlassCard(radius = 22.dp) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Liên kết thông báo ngân hàng thật", fontWeight = FontWeight.Bold, color = p.ink)
                    Spacer(Modifier.height(2.dp))
                    Text("Bắt biến động số dư từ 14 ngân hàng & ví VN, luôn chặn OTP/PIN và gợi ý gộp chuyển ví.", fontSize = 12.5.sp, color = p.inkMuted)
                }
                Switch(checked = listen, onCheckedChange = toggle, enabled = !busy)
            }
            Spacer(Modifier.height(10.dp))
            key(bankTick) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    banks.forEach { (pkg, bankName) ->
                        val enabled = AppPrefs.isBankEnabled(ctx, pkg)
                        GlassPill(
                            label = if (enabled) "✓ $bankName" else bankName,
                            selected = enabled,
                            onClick = {
                                AppPrefs.setBankEnabled(ctx, pkg, !enabled)
                                bankTick++
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(
                onClick = { ctx.startActivity(Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                contentPadding = PaddingValues(0.dp)
            ) {
                Text("Cấp quyền đọc thông báo ngân hàng trên Android ›", color = p.accent, fontWeight = FontWeight.Bold)
            }
        }

        // 4. Security & Auto-lock
        GlassCard(radius = 22.dp) {
            AuraEyebrow("Bảo mật & Sinh trắc học")
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Mở khóa Khuôn mặt & Vân tay", fontWeight = FontWeight.SemiBold, color = p.ink)
                    Text("Kèm mật khẩu tài khoản dự phòng ngay trên màn khóa", fontSize = 12.sp, color = p.inkMuted)
                }
                Switch(checked = bioOn, onCheckedChange = { bioOn = it; AppPrefs.setBioEnabled(ctx, it) })
            }
            Spacer(Modifier.height(10.dp))
            Text("Tự động khóa khi rời ứng dụng", fontSize = 13.sp, color = p.inkMuted)
            Spacer(Modifier.height(6.dp))
            val lockOpts = listOf(0 to "Ngay lập tức", 1 to "1 phút", 5 to "5 phút", -1 to "Tắt")
            Choices(lockOpts.map { it.second }, lockOpts.indexOfFirst { it.first == lockMin }.coerceAtLeast(0)) { idx ->
                lockMin = lockOpts[idx].first
                AppPrefs.setAutoLockMinutes(ctx, lockMin)
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = onLockNow, contentPadding = PaddingValues(0.dp)) {
                Text("Khóa ứng dụng ngay bây giờ", color = p.accent, fontWeight = FontWeight.Bold)
            }
        }

        // 5. Smart Reminders & Quiet Hours
        GlassCard(radius = 22.dp, onClick = onOpenReminders) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DuotoneIcon(Icons.Rounded.NotificationsActive, p.accent)
                Column(Modifier.weight(1f)) {
                    Text("Nhắc nhở thông minh & Giờ yên lặng", fontWeight = FontWeight.Bold, color = p.ink)
                    Text("Bật nhắc hóa đơn, việc nhà và đặt khung giờ không làm phiền", fontSize = 12.sp, color = p.inkMuted)
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = p.inkSubtle)
            }
        }

        // 6. App Update
        GlassCard(radius = 22.dp) {
            AuraEyebrow("Cập nhật ứng dụng")
            Spacer(Modifier.height(6.dp))
            UpdateSettings()
        }

        // 7. Password change
        GlassCard(radius = 22.dp) {
            Text("Đổi mật khẩu tài khoản", fontWeight = FontWeight.Bold, color = p.ink)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field("Mật khẩu hiện tại", old, true) { old = it }
                Field("Mật khẩu mới", newPass, true) { newPass = it }
                Field("Nhập lại mật khẩu mới", again, true) { again = it }
                MetallicButton(
                    text = "Lưu mật khẩu mới",
                    enabled = !busy && old.isNotEmpty() && newPass.isNotEmpty() && newPass == again && old != newPass,
                    onClick = { change(old, newPass); old = ""; newPass = ""; again = "" }
                )
            }
        }

        OutlinedButton(onClick = revoke, enabled = !busy, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Text("Đăng xuất thiết bị khác", color = p.ink)
        }
        OutlinedButton(enabled = !busy, onClick = logout, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Text("Đăng xuất và xóa bản lưu trên máy", color = p.coral, fontWeight = FontWeight.Bold)
        }
    }
}
