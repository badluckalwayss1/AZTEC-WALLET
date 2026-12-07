package com.azktek.crypto

import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

private val Ink = Color(0xFF0B0E11)
private val Panel = Color(0xFF181A20)
private val Muted = Color(0xFF848E9C)
private val Gold = Color(0xFFF0B90B)
private val Green = Color(0xFF0ECB81)
private val Red = Color(0xFFF6465D)

data class Coin(
    val id: String,
    val name: String,
    val symbol: String,
    val price: Double,
    val change: Double,
    val history: List<Double>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = darkColorScheme(
            primary = Gold, onPrimary = Ink, secondary = Gold,
            background = Ink, surface = Panel, onBackground = Color.White,
            onSurface = Color.White, surfaceVariant = Color(0xFF242830),
            onSurfaceVariant = Muted, error = Red
        )
        setContent { MaterialTheme(colorScheme = dark) { App() } }
    }

    @Composable
    fun App() {
        var signedIn by remember { mutableStateOf(false) }
        var authMode by remember { mutableStateOf("Sign up") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var demoAccountEmail by remember { mutableStateOf("") }
        var demoAccountPassword by remember { mutableStateOf("") }
        var coins by remember { mutableStateOf(emptyList<Coin>()) }
        var selected by remember { mutableStateOf("") }
        var loading by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        var page by remember { mutableStateOf("Home") }
        var sendCoin by remember { mutableStateOf("BTC") }
        var sendAmount by remember { mutableStateOf("") }
        var destination by remember { mutableStateOf("") }
        var payoutWallet by remember { mutableStateOf("bKash") }
        var payoutAmount by remember { mutableStateOf("") }
        var payoutNumber by remember { mutableStateOf("") }
        var notice by remember { mutableStateOf("") }
        var profilePhoto by remember { mutableStateOf<Bitmap?>(null) }
        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                profilePhoto = try { contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } } catch (_: Exception) { null }
            }
        }

        fun refresh() {
            loading = true
            error = ""
            lifecycleScope.launch {
                try {
                    val result = withContext(Dispatchers.IO) {
                        val raw = URL("https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&order=market_cap_desc&per_page=50&page=1&sparkline=true&price_change_percentage=24h").readText()
                        val arr = JSONArray(raw)
                        (0 until arr.length()).map { i ->
                            val o = arr.getJSONObject(i)
                            val prices = o.optJSONObject("sparkline_in_7d")?.optJSONArray("price")
                            val history = if (prices == null) emptyList() else (0 until prices.length()).map { prices.optDouble(it) }.filter { it > 0.0 }
                            Coin(o.optString("id"), o.optString("name"), o.optString("symbol").uppercase(Locale.US),
                                o.optDouble("current_price"), o.optDouble("price_change_percentage_24h"), history)
                        }
                    }
                    coins = result
                    if (selected.isBlank() && result.isNotEmpty()) selected = result.first().id
                } catch (e: Exception) {
                    error = "Market data unavailable. Check your connection and try again."
                }
                loading = false
            }
        }

        LaunchedEffect(signedIn) {
            while (signedIn) {
                delay(60_000)
                refresh()
            }
        }

        val activeCoin = coins.firstOrNull { it.id == selected } ?: coins.firstOrNull()
        val money = NumberFormat.getCurrencyInstance(Locale.US)

        if (!signedIn) {
            Column(
                Modifier.fillMaxSize().background(Ink).verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("AZKTEK", color = Gold, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black)
                Text("CRYPTO", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Your crypto market, at a glance", color = Muted)
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Sign in", "Sign up").forEach { mode ->
                        val active = authMode == mode
                        Button(
                            onClick = { authMode = mode; error = "" },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (active) Gold else Panel,
                                contentColor = if (active) Ink else Color.White
                            )
                        ) { Text(mode, fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(if (authMode == "Sign up") "Create your AZKTEK demo account" else "Welcome back",
                    color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    email, { email = it },
                    label = { Text("Email address") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    password, { password = it },
                    label = { Text("Password (at least 6 characters)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                if (authMode == "Sign up") {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        confirmPassword, { confirmPassword = it },
                        label = { Text("Confirm password") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        val cleanEmail = email.trim().lowercase(Locale.US)
                        if (!cleanEmail.contains("@") || !cleanEmail.substringAfter("@").contains(".")) {
                            error = "Enter a valid email address."
                        } else if (password.length < 6) {
                            error = "Password must be at least 6 characters."
                        } else if (authMode == "Sign up") {
                            if (password != confirmPassword) {
                                error = "Passwords do not match."
                            } else {
                                demoAccountEmail = cleanEmail
                                demoAccountPassword = password
                                authMode = "Sign in"
                                password = ""
                                confirmPassword = ""
                                error = "Demo account created. Please sign in."
                            }
                        } else if (demoAccountEmail.isNotBlank()) {
                            if (cleanEmail == demoAccountEmail && password == demoAccountPassword) {
                                signedIn = true
                                error = ""
                                refresh()
                            } else {
                                error = "Email or password is incorrect for this demo account."
                            }
                        } else {
                            error = "No demo account yet. Choose Sign up to create one."
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)
                ) {
                    Text(if (authMode == "Sign up") "Create account" else "Sign in", fontWeight = FontWeight.Bold)
                }
                if (error.isNotBlank()) {
                    Text(error, color = if (error.startsWith("Demo account created")) Green else Red,
                        modifier = Modifier.padding(top = 10.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Demo authentication only. Your demo account exists in app memory and is lost when the app process is cleared. No real account, password security, or cloud sync is provided.",
                    color = Muted, style = MaterialTheme.typography.bodySmall
                )
            }        } else {
            Scaffold(
                containerColor = Ink,
                topBar = {
                    Row(
                        Modifier.fillMaxWidth().background(Ink).padding(start = 18.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("AZKTEK", color = Gold, fontWeight = FontWeight.Black, style = MaterialTheme.typography.titleLarge)
                            Text("CRYPTO", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("●  DEMO", color = Green, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Surface(onClick = { page = "Profile" }, shape = CircleShape, color = Panel, modifier = Modifier.offset(y = 6.dp).size(56.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (profilePhoto != null) Image(profilePhoto!!.asImageBitmap(), contentDescription = "Profile picture", modifier = Modifier.fillMaxSize())
                                    else AnimatedRabbitAvatar(Modifier.fillMaxSize(), 36)
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = Panel, contentColor = Color.White) {
                        listOf("Home", "Markets", "Trade", "P2P", "Wallet", "Payout", "Profile").forEach { item ->
                            NavigationBarItem(
                                selected = page == item,
                                onClick = { page = item; notice = "" },
                                icon = { Text(when (item) { "Home" -> "⌂"; "Markets" -> "▤"; "Trade" -> "⇄"; "P2P" -> "⇆"; "Wallet" -> "▣"; "Payout" -> "৳"; else -> "●" }, color = if (page == item) Gold else Muted) },
                                label = { Text(item, color = if (page == item) Gold else Muted) },
                                colors = NavigationBarItemDefaults.colors(indicatorColor = Color(0xFF34302A))
                            )
                        }
                    }
                }
            ) { padding ->
                Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                    when (page) {
                        "Home" -> {
                            Text("Overview", color = Muted, style = MaterialTheme.typography.labelLarge)
                            Card(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                                Column(Modifier.padding(18.dp)) {
                                    Text("Estimated balance", color = Muted)
                                    Text("— USD", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                    Text("Demo wallet • no real assets connected", color = Muted, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(16.dp))
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        listOf("Deposit" to "Receive", "Withdraw" to "Send", "Trade" to "Trade").forEach { (label, target) ->
                                            Button(onClick = { page = target }, modifier = Modifier.weight(1f),
                                                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink),
                                                contentPadding = PaddingValues(horizontal = 4.dp)) { Text(label, fontWeight = FontWeight.Bold) }
                                        }
                                    }
                                }
                            }
                            if (activeCoin != null) {
                                Card(Modifier.fillMaxWidth().padding(bottom = 14.dp), colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(16.dp)) {
                                    Column(Modifier.padding(16.dp)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column {
                                                Text("LIVE MARKET MOVEMENT", color = Muted, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                Text("${activeCoin.name} (${activeCoin.symbol})", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                            }
                                            TextButton(onClick = { refresh() }, enabled = !loading) { Text(if (loading) "Updating…" else "↻ Refresh", color = Gold) }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Row(verticalAlignment = Alignment.Bottom) {
                                            Text(money.format(activeCoin.price), color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                            Spacer(Modifier.width(10.dp))
                                            Text(String.format(Locale.US, "%+.2f%%", activeCoin.change), color = if (activeCoin.change >= 0) Green else Red, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.height(12.dp))
                                        PriceChart(activeCoin.history, Modifier.fillMaxWidth().height(112.dp))
                                        Spacer(Modifier.height(6.dp))
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                            Text("7-day price trend", color = Muted, style = MaterialTheme.typography.labelSmall)
                                            Text("Auto-refresh every 60 sec", color = Muted, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Market trends", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { page = "Markets" }) { Text("More", color = Gold) }
                            }
                            MarketList(coins.take(6), money, onSelect = { selected = it; page = "Trade" })
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { page = "P2P" }, modifier = Modifier.weight(1f)) { Text("P2P trading") }
                                OutlinedButton(onClick = { page = "Help" }, modifier = Modifier.weight(1f)) { Text("Live help") }
                            }
                            if (error.isNotBlank()) Text(error, color = Red)
                            if (coins.isEmpty() && loading) Text("Loading live market data…", color = Muted)
                        }
                        "Markets" -> {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Markets", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { refresh() }, enabled = !loading) { Text(if (loading) "Loading…" else "Refresh", color = Gold) }
                            }
                            Text("Top 50 crypto assets • USD • CoinGecko", color = Muted, style = MaterialTheme.typography.bodySmall)
                            if (error.isNotBlank()) Text(error, color = Red)
                            MarketList(coins, money, onSelect = { selected = it; page = "Trade" })
                        }
                        "Trade" -> {
                            Text("Trade", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (activeCoin != null) {
                                Card(Modifier.fillMaxWidth().padding(top = 10.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                    Column(Modifier.padding(16.dp)) {
                                        Text("${activeCoin.name} / USDT", color = Muted)
                                        Text(money.format(activeCoin.price), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                        Text(String.format(Locale.US, "%+.2f%% (24h)", activeCoin.change),
                                            color = if (activeCoin.change >= 0) Green else Red)
                                        Spacer(Modifier.height(12.dp))
                                        PriceChart(activeCoin.history, Modifier.fillMaxWidth().height(170.dp))
                                        Text("7-day price history", color = Muted, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            } else Text("Market prices will appear after loading.", color = Muted)
                            Spacer(Modifier.height(14.dp))
                            Text("Trading is a visual demo only. No orders are placed and no crypto is exchanged.", color = Muted, style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { notice = "Buy is demo-only. No order was submitted." }, modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink)) { Text("Buy") }
                                Button(onClick = { notice = "Sell is demo-only. No order was submitted." }, modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White)) { Text("Sell") }
                            }
                            if (notice.isNotBlank()) Text(notice, color = Gold, modifier = Modifier.padding(top = 10.dp))
                        }
                        "P2P" -> {
                            Text("P2P Marketplace", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Peer-to-peer offers • demo listings only", color = Muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            listOf(Triple("Verified demo seller", "USDT / BDT", "৳ 121.50"), Triple("AZKTEK sample offer", "USDT / BDT", "৳ 122.00"), Triple("Community demo offer", "USDT / BDT", "৳ 120.80")).forEach { offer ->
                                Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(offer.first, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(offer.second, color = Muted, style = MaterialTheme.typography.bodySmall)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(offer.third, color = Gold, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                            Button(onClick = { notice = "P2P is a demo preview. No seller, escrow or payment is connected." }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Text("View offer") }
                                        }
                                    }
                                }
                            }
                            Text("Real P2P trading requires verified users, escrow, dispute handling, payment integrations and compliance checks. None are connected in this demo.", color = Muted, style = MaterialTheme.typography.bodySmall)
                            if (notice.isNotBlank()) Text(notice, color = Gold, modifier = Modifier.padding(top = 8.dp))
                        }
                        "Help" -> {
                            Text("Online Live Help", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("AZKTEK Support", color = Gold, fontWeight = FontWeight.Bold)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Live agent connection is not configured yet.", color = Color.White)
                                    Text("This screen is ready for a support chat service to be connected. Do not share passwords, recovery phrases or private keys.", color = Muted, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedButton(onClick = { notice = "Support chat service is not connected in this demo build." }, modifier = Modifier.fillMaxWidth()) { Text("Start live chat") }
                                    if (notice.isNotBlank()) Text(notice, color = Gold, modifier = Modifier.padding(top = 8.dp))
                                }
                            }
                        }
                        "Payout" -> {
                            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                                Text("Payout", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Withdraw crypto to a Bangladesh mobile wallet", color = Muted, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(14.dp))
                                Text("Choose e-wallet", color = Color.White, fontWeight = FontWeight.Bold)
                                listOf("bKash", "Nagad", "Rocket", "Upay").forEach { wallet ->
                                    val chosen = payoutWallet == wallet
                                    Card(
                                        onClick = { payoutWallet = wallet },
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        colors = CardDefaults.cardColors(containerColor = if (chosen) Color(0xFF302A16) else Panel)
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                            RadioButton(selected = chosen, onClick = { payoutWallet = wallet }, colors = RadioButtonDefaults.colors(selectedColor = Gold))
                                            Text(wallet, color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(payoutNumber, { payoutNumber = it }, label = { Text("Wallet mobile number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(payoutAmount, { payoutAmount = it }, label = { Text("Crypto amount (USD equivalent)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                val amountValue = payoutAmount.toDoubleOrNull()?.takeIf { it > 0.0 }
                                val feeValue = amountValue?.times(0.015)
                                Card(Modifier.fillMaxWidth().padding(vertical = 12.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text("Payout fee: 1.5%", color = Gold, fontWeight = FontWeight.Bold)
                                        Text("Estimated fee: ${feeValue?.let { money.format(it) } ?: "—"}", color = Color.White)
                                        Text("Estimated payout: ${if (amountValue != null && feeValue != null) money.format(amountValue - feeValue) else "—"}", color = Color.White)
                                    }
                                }
                                Button(
                                    onClick = {
                                        notice = if (amountValue != null && payoutNumber.isNotBlank()) {
                                            "Demo payout preview: $payoutWallet • ${money.format(amountValue)} • 1.5% fee. No crypto was withdrawn and no wallet payment was sent."
                                        } else "Enter a valid positive amount and wallet mobile number."
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)
                                ) { Text("Preview payout", fontWeight = FontWeight.Bold) }
                                if (notice.isNotBlank()) Text(notice, color = Gold, modifier = Modifier.padding(top = 10.dp))
                                Text("Demo only: bKash, Nagad, Rocket and Upay are selection options, not connected payment integrations. Real withdrawals require a secure backend, verified accounts, liquidity, compliance checks and provider approval.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp, bottom = 20.dp))
                            }
                        }
                        "Profile" -> {
                            Text("User Profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(18.dp))
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(shape = CircleShape, color = Panel, modifier = Modifier.size(116.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (profilePhoto != null) Image(profilePhoto!!.asImageBitmap(), contentDescription = "Profile picture", modifier = Modifier.fillMaxSize())
                                        else AnimatedRabbitAvatar(Modifier.fillMaxSize(), 76)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(onClick = { photoPicker.launch("image/*") }) { Text("Choose profile picture") }
                                if (profilePhoto != null) TextButton(onClick = { profilePhoto = null }) { Text("Use animated rabbit avatar", color = Gold) }
                                else Text("Your animated AZKTEK rabbit avatar", color = Gold, style = MaterialTheme.typography.bodySmall)
                                Text(email, color = Muted, modifier = Modifier.padding(top = 8.dp))
                            }
                            Spacer(Modifier.height(24.dp))
                            Button(onClick = { signedIn = false; coins = emptyList(); page = "Home"; email = ""; password = ""; notice = "" }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White)) { Text("Log out", fontWeight = FontWeight.Bold) }
                        }
                        "Wallet" -> {
                            Text("Wallet", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Card(Modifier.fillMaxWidth().padding(top = 12.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Spot wallet", color = Muted)
                                    Text("— USD", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                                    Text("No real wallet is connected.", color = Muted)
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { page = "Receive" }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Text("Receive") }
                                OutlinedButton(onClick = { page = "Send" }, modifier = Modifier.weight(1f)) { Text("Send") }
                            }
                            Text("Wallet functions are placeholders until a secure wallet and backend are integrated.", color = Muted, modifier = Modifier.padding(top = 14.dp))
                        }
                        "Send" -> {
                            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                                Text("Send crypto • Demo", style = MaterialTheme.typography.titleLarge)
                                Text("Local preview only. No cryptocurrency will be transferred.", color = Muted)
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(sendCoin, { sendCoin = it.uppercase(Locale.US) }, label = { Text("Coin symbol") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(sendAmount, { sendAmount = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(destination, { destination = it }, label = { Text("Recipient address") }, modifier = Modifier.fillMaxWidth())
                                Button(onClick = {
                                    val amount = sendAmount.toDoubleOrNull()
                                    notice = if (sendCoin.isNotBlank() && amount != null && amount > 0 && destination.isNotBlank())
                                        "Demo preview saved locally. No cryptocurrency was sent."
                                    else "Enter a coin, positive amount and destination."
                                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Text("Preview send") }
                                if (notice.isNotBlank()) Text(notice, color = Gold)
                            }
                        }
                        "Receive" -> {
                            Text("Receive crypto • Demo", style = MaterialTheme.typography.titleLarge)
                            Text("Sample only. Do not send funds to this placeholder.", color = Muted)
                            Card(Modifier.fillMaxWidth().padding(vertical = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Text("AZKTEK-DEMO-ADDRESS-NOT-ON-CHAIN", modifier = Modifier.padding(16.dp), color = Gold)
                            }
                            Text("A real deposit address and QR code require a properly integrated wallet. This demo does not generate either.", color = Muted)
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun AnimatedRabbitAvatar(modifier: Modifier = Modifier, emojiSize: Int = 64) {
        val motion = rememberInfiniteTransition(label = "rabbit-avatar")
        val tilt by motion.animateFloat(
            initialValue = -8f, targetValue = 8f,
            animationSpec = infiniteRepeatable(tween(650), repeatMode = RepeatMode.Reverse),
            label = "rabbit-tilt"
        )
        val bounce by motion.animateFloat(
            initialValue = 0f, targetValue = -5f,
            animationSpec = infiniteRepeatable(tween(500), repeatMode = RepeatMode.Reverse),
            label = "rabbit-bounce"
        )
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(
                "🐰",
                fontSize = emojiSize.sp,
                modifier = Modifier.graphicsLayer {
                    rotationZ = tilt
                    translationY = bounce
                    scaleX = 1f + (kotlin.math.abs(tilt) / 100f)
                    scaleY = 1f + (kotlin.math.abs(tilt) / 100f)
                }
            )
            Text("😜", fontSize = (emojiSize / 3).sp, modifier = Modifier.align(Alignment.BottomEnd))
        }
    }

    @Composable
    fun MarketList(list: List<Coin>, money: NumberFormat, onSelect: (String) -> Unit) {
        LazyColumn(Modifier.fillMaxWidth()) {
            items(list) { coin ->
                Surface(onClick = { onSelect(coin.id) }, color = Color.Transparent) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(coin.symbol, color = Color.White, fontWeight = FontWeight.Bold)
                            Text(coin.name, color = Muted, style = MaterialTheme.typography.bodySmall)
                        }
                        PriceChart(coin.history, Modifier.width(76.dp).height(30.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(money.format(coin.price), color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(String.format(Locale.US, "%+.2f%%", coin.change),
                                color = if (coin.change >= 0) Green else Red, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                HorizontalDivider(color = Color(0xFF292D35))
            }
        }
    }

    @Composable
    fun PriceChart(values: List<Double>, modifier: Modifier = Modifier) {
        val motion = rememberInfiniteTransition(label = "live-chart-pulse")
        val pulse by motion.animateFloat(
            initialValue = 0.78f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1000), repeatMode = RepeatMode.Reverse),
            label = "chart-pulse"
        )
        Canvas(modifier) {
            if (values.size < 2) return@Canvas
            val low = values.minOrNull() ?: return@Canvas
            val high = values.maxOrNull() ?: return@Canvas
            val range = (high - low).takeIf { it > 0.0 } ?: 1.0
            val path = Path()
            values.forEachIndexed { index, value ->
                val x = size.width * index / (values.size - 1).toFloat()
                val y = size.height - ((value - low) / range).toFloat() * size.height
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val rising = values.last() >= values.first()
            drawPath(path, color = (if (rising) Green else Red).copy(alpha = pulse), style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }
    }
}
