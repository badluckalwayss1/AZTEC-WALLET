package com.azktek.crypto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.platform.LocalContext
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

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
        val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
        val firestore = remember { runCatching { FirebaseFirestore.getInstance() }.getOrNull() }
        var signedIn by remember { mutableStateOf(auth?.currentUser?.isEmailVerified == true) }
        var authMode by remember { mutableStateOf("Sign up") }
        var displayName by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var confirmPassword by remember { mutableStateOf("") }
        var authBusy by remember { mutableStateOf(false) }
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
                Text(if (authMode == "Sign up") "Create your AZKTEK account" else "Welcome back",
                    color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                if (authMode == "Sign up") {
                    OutlinedTextField(displayName, { displayName = it }, label = { Text("Full name") },
                        modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(10.dp))
                }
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
                        if (auth == null || firestore == null) {
                            error = "Firebase is not configured yet. Add google-services.json after creating your Firebase project."
                        } else if (!cleanEmail.contains("@") || !cleanEmail.substringAfter("@").contains(".")) {
                            error = "Enter a valid email address."
                        } else if (password.length < 6) {
                            error = "Password must be at least 6 characters."
                        } else if (authMode == "Sign up" && displayName.isBlank()) {
                            error = "Enter your full name."
                        } else if (authMode == "Sign up" && password != confirmPassword) {
                            error = "Passwords do not match."
                        } else {
                            authBusy = true
                            error = ""
                            if (authMode == "Sign up") {
                                auth.createUserWithEmailAndPassword(cleanEmail, password)
                                    .addOnCompleteListener { task ->
                                        if (task.isSuccessful) {
                                            val user = auth.currentUser
                                            if (user == null) {
                                                error = "Account created, but user session could not be loaded."
                                                authBusy = false
                                            } else {
                                                val profile = mapOf(
                                                    "uid" to user.uid,
                                                    "displayName" to displayName.trim(),
                                                    "email" to cleanEmail,
                                                    "createdAt" to FieldValue.serverTimestamp()
                                                )
                                                firestore.collection("users").document(user.uid).set(profile)
                                                    .addOnCompleteListener { saveTask ->
                                                        user.sendEmailVerification().addOnCompleteListener { verifyTask ->
                                                            authBusy = false
                                                            if (saveTask.isSuccessful && verifyTask.isSuccessful) {
                                                                auth.signOut()
                                                                authMode = "Sign in"
                                                                password = ""
                                                                confirmPassword = ""
                                                                error = "Account created. Verify your email using the link we sent, then sign in."
                                                            } else {
                                                                error = "Account created, but profile or verification setup failed."
                                                            }
                                                        }
                                                    }
                                            }
                                        } else {
                                            authBusy = false
                                            error = task.exception?.localizedMessage ?: "Registration failed."
                                        }
                                    }
                            } else {
                                auth.signInWithEmailAndPassword(cleanEmail, password)
                                    .addOnCompleteListener { task ->
                                        if (task.isSuccessful) {
                                            val user = auth.currentUser
                                            if (user?.isEmailVerified == true) {
                                                signedIn = true
                                                error = ""
                                                refresh()
                                            } else if (user != null) {
                                                user.sendEmailVerification().addOnCompleteListener {
                                                    auth.signOut()
                                                    error = "Please verify your email first. We sent another verification link."
                                                }
                                            } else {
                                                error = "Could not load your account."
                                            }
                                        } else {
                                            error = task.exception?.localizedMessage ?: "Sign in failed."
                                        }
                                        authBusy = false
                                    }
                            }
                        }
                    },
                    enabled = !authBusy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)
                ) {
                    Text(if (authBusy) "Please wait…" else if (authMode == "Sign up") "Create account" else "Sign in",
                        fontWeight = FontWeight.Bold)
                }
                if (authMode == "Sign in") {
                    TextButton(
                        enabled = !authBusy && email.contains("@"),
                        onClick = {
                            val cleanEmail = email.trim()
                            if (auth == null) error = "Firebase is not configured yet."
                            else {
                                authBusy = true
                                auth.sendPasswordResetEmail(cleanEmail).addOnCompleteListener { task ->
                                    authBusy = false
                                    error = if (task.isSuccessful) "Password reset email sent." else
                                        (task.exception?.localizedMessage ?: "Could not send password reset email.")
                                }
                            }
                        }
                    ) { Text("Forgot password?", color = Gold) }
                }
                if (error.isNotBlank()) {
                    Text(error, color = if (error.startsWith("Account created.")) Green else Red,
                        modifier = Modifier.padding(top = 10.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    "Accounts use Firebase Authentication. Email verification is required. Private profile data is stored under your unique account ID.",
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
                            Text(auth?.currentUser?.email ?: "Account", color = Muted, style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = {
                                auth?.signOut()
                                signedIn = false
                                page = "Home"
                                authMode = "Sign in"
                                password = ""
                                error = "You have signed out."
                            }) { Text("Sign out", color = Gold) }
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = Panel, contentColor = Color.White) {
                        listOf("Home", "Trade", "P2P", "Wallet").forEach { item ->
                            NavigationBarItem(
                                selected = page == item,
                                onClick = { page = item; notice = "" },
                                icon = { Text(when (item) { "Home" -> "⌂"; "Trade" -> "⇄"; "P2P" -> "⇆"; else -> "▣" }, color = if (page == item) Gold else Muted) },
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
                                    Text("Preview wallet • no real assets connected", color = Muted, style = MaterialTheme.typography.bodySmall)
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
                            Text("Market trends", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            MarketList(coins.take(6), money, onSelect = { selected = it; page = "Trade" })
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { page = "P2P" }, modifier = Modifier.weight(1f)) { Text("P2P trading") }
                                OutlinedButton(onClick = { page = "Help" }, modifier = Modifier.weight(1f)) { Text("Live help") }
                            }
                            if (error.isNotBlank()) Text(error, color = Red)
                            if (coins.isEmpty() && loading) Text("Loading live market data…", color = Muted)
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
                            Text("Trading is a visual preview only. No orders are placed and no crypto is exchanged.", color = Muted, style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { notice = "Buy is preview-only. No order was submitted." }, modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Green, contentColor = Ink)) { Text("Buy") }
                                Button(onClick = { notice = "Sell is preview-only. No order was submitted." }, modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = Red, contentColor = Color.White)) { Text("Sell") }
                            }
                            if (notice.isNotBlank()) Text(notice, color = Gold, modifier = Modifier.padding(top = 10.dp))
                        }
                        "P2P" -> {
                            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 32.dp)) {
                            Text("P2P Marketplace", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Peer-to-peer offers • preview listings only", color = Muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
                            listOf(Triple("Verified preview seller", "USDT / BDT", "৳ 121.50"), Triple("AZKTEK sample offer", "USDT / BDT", "৳ 122.00"), Triple("Community preview offer", "USDT / BDT", "৳ 120.80")).forEach { offer ->
                                Card(Modifier.fillMaxWidth().padding(bottom = 10.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                    Column(Modifier.padding(14.dp)) {
                                        Text(offer.first, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(offer.second, color = Muted, style = MaterialTheme.typography.bodySmall)
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(offer.third, color = Gold, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                            Button(onClick = { notice = "P2P is not connected yet. No seller, escrow or payment is connected." }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Text("View offer") }
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            HorizontalDivider(color = Color(0xFF292D35))
                            Spacer(Modifier.height(14.dp))
                            Text("Payout", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Withdraw crypto to a Bangladesh mobile wallet", color = Muted, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(12.dp))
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
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(payoutNumber, { payoutNumber = it }, label = { Text("Wallet mobile number") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(8.dp))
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
                                        "Payout preview: $payoutWallet • ${money.format(amountValue)} • 1.5% fee. No crypto was withdrawn and no wallet payment was sent."
                                    } else "Enter a valid positive amount and wallet mobile number."
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)
                            ) { Text("Preview payout", fontWeight = FontWeight.Bold) }
                            Text("Preview only: bKash, Nagad, Rocket and Upay are selection options, not connected payment integrations. Real withdrawals require a secure backend, verified accounts, liquidity, compliance checks and provider approval.", color = Muted, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 12.dp, bottom = 20.dp))
                            Text("Real P2P trading requires verified users, escrow, dispute handling, payment integrations and compliance checks. None are connected in this preview.", color = Muted, style = MaterialTheme.typography.bodySmall)
                            if (notice.isNotBlank()) Text(notice, color = Gold, modifier = Modifier.padding(top = 8.dp))
                            }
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
                                    OutlinedButton(onClick = { notice = "Support chat service is not connected in this preview build." }, modifier = Modifier.fillMaxWidth()) { Text("Start live chat") }
                                    if (notice.isNotBlank()) Text(notice, color = Gold, modifier = Modifier.padding(top = 8.dp))
                                }
                            }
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
                                Text("Send crypto • Preview", style = MaterialTheme.typography.titleLarge)
                                Text("Local preview only. No cryptocurrency will be transferred.", color = Muted)
                                Spacer(Modifier.height(12.dp))
                                OutlinedTextField(sendCoin, { sendCoin = it.uppercase(Locale.US) }, label = { Text("Coin symbol") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(sendAmount, { sendAmount = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(destination, { destination = it }, label = { Text("Recipient address") }, modifier = Modifier.fillMaxWidth())
                                Button(onClick = {
                                    val amount = sendAmount.toDoubleOrNull()
                                    notice = if (sendCoin.isNotBlank() && amount != null && amount > 0 && destination.isNotBlank())
                                        "Preview saved locally. No cryptocurrency was sent."
                                    else "Enter a coin, positive amount and destination."
                                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Ink)) { Text("Preview send") }
                                if (notice.isNotBlank()) Text(notice, color = Gold)
                            }
                        }
                        "Receive" -> {
                            Text("Receive crypto • Preview", style = MaterialTheme.typography.titleLarge)
                            Text("Sample only. Do not send funds to this placeholder.", color = Muted)
                            Card(Modifier.fillMaxWidth().padding(vertical = 16.dp), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Text("AZKTEK-PREVIEW-ADDRESS-NOT-ON-CHAIN", modifier = Modifier.padding(16.dp), color = Gold)
                            }
                            Text("A real deposit address and QR code require a properly integrated wallet. This preview does not generate either.", color = Muted)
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
