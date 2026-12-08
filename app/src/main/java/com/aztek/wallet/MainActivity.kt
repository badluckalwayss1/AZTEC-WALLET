package com.aztek.wallet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale

private val Navy = Color(0xFF0B1426)
private val Panel = Color(0xFF172640)
private val Gold = Color(0xFFE0B65C)
private val White = Color(0xFFF7F8FC)
private val Muted = Color(0xFF9EADC4)
private val Green = Color(0xFF55C69A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Gold, background = Navy, surface = Panel,
                onPrimary = Navy, onBackground = White, onSurface = White
            )) { AztekExchangeApp() }
        }
    }
}

@Composable
private fun AztekExchangeApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser?.takeIf { it.isEmailVerified }) }
    var mode by remember { mutableStateOf("Sign in") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { a ->
            val u = a.currentUser
            user = u?.takeIf { it.isEmailVerified }
            if (u != null && !u.isEmailVerified) a.signOut()
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    if (user == null) {
        Surface(Modifier.fillMaxSize(), color = Navy) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.Center) {
                Text("AZKTEK", color = Gold, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                Text("CRYPTO EXCHANGE", color = White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Secure account access", color = Muted)
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Sign in", "Sign up").forEach { item ->
                        Button(onClick = { mode = item; message = "" }, colors = ButtonDefaults.buttonColors(
                            containerColor = if (mode == item) Gold else Panel,
                            contentColor = if (mode == item) Navy else White
                        ), modifier = Modifier.weight(1f)) { Text(item) }
                    }
                }
                if (mode == "Sign up") {
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Full name") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                }
                OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text("Password (6+ characters)") },
                    singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                if (mode == "Sign up") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(confirm, { confirm = it }, Modifier.fillMaxWidth(), label = { Text("Confirm password") },
                        singleLine = true, visualTransformation = PasswordVisualTransformation())
                }
                Spacer(Modifier.height(16.dp))
                Button(enabled = !busy, onClick = {
                    val e = email.trim().lowercase(Locale.US)
                    when {
                        !e.contains("@") -> message = "Enter a valid email."
                        password.length < 6 -> message = "Password must contain at least 6 characters."
                        mode == "Sign up" && name.isBlank() -> message = "Enter your name."
                        mode == "Sign up" && confirm != password -> message = "Passwords do not match."
                        else -> {
                            busy = true; message = ""
                            if (mode == "Sign up") auth.createUserWithEmailAndPassword(e, password).addOnCompleteListener { task ->
                                val u = auth.currentUser
                                if (task.isSuccessful && u != null) {
                                    val profile = mapOf("uid" to u.uid, "displayName" to name.trim(), "email" to e,
                                        "createdAt" to FieldValue.serverTimestamp())
                                    db.collection("users").document(u.uid).set(profile).addOnCompleteListener { p ->
                                        u.sendEmailVerification().addOnCompleteListener { v ->
                                            auth.signOut(); busy = false; mode = "Sign in"; password = ""; confirm = ""
                                            message = if (p.isSuccessful && v.isSuccessful) "Account created. Verify your email, then sign in."
                                                else "Account created, but profile or verification setup failed."
                                        }
                                    }
                                } else { busy = false; message = task.exception?.localizedMessage ?: "Registration failed." }
                            } else auth.signInWithEmailAndPassword(e, password).addOnCompleteListener { task ->
                                val signed = auth.currentUser
                                if (task.isSuccessful && signed?.isEmailVerified == true) {
                                    user = signed; busy = false; message = ""
                                } else if (task.isSuccessful && signed != null) {
                                    signed.sendEmailVerification().addOnCompleteListener {
                                        auth.signOut(); busy = false; message = "Verify your email first. A new link was sent."
                                    }
                                } else { busy = false; message = task.exception?.localizedMessage ?: "Sign in failed." }
                            }
                        }
                    }
                }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)) {
                    Text(if (busy) "Please wait…" else if (mode == "Sign up") "Create account" else "Sign in")
                }
                if (mode == "Sign in") TextButton(enabled = email.contains("@") && !busy, onClick = {
                    busy = true
                    auth.sendPasswordResetEmail(email.trim()).addOnCompleteListener { t ->
                        busy = false; message = if (t.isSuccessful) "Password reset email sent." else t.exception?.localizedMessage ?: "Reset failed."
                    }
                }) { Text("Forgot password?", color = Gold) }
                if (message.isNotBlank()) Text(message, color = Gold, modifier = Modifier.padding(top = 10.dp))
                Text("Email verification is required.", color = Muted, fontSize = 12.sp)
            }
        }
    } else {
        ExchangeHome(email = user?.email.orEmpty(), onSignOut = { auth.signOut(); user = null })
    }
}

@Composable
private fun ExchangeHome(email: String, onSignOut: () -> Unit) {
    var tab by remember { mutableStateOf("Markets") }
    val tabs = listOf("Markets", "Trade", "Orders", "P2P", "Assets")
    Surface(Modifier.fillMaxSize(), color = Navy) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("AZKTEK", color = Gold, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Text("CRYPTO EXCHANGE", color = Muted, fontSize = 10.sp)
                }
                TextButton(onClick = onSignOut) { Text("Sign out", color = Gold) }
            }
            Text("Account: $email", color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 16.dp))
            Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                tabs.forEach { t ->
                    TextButton(onClick = { tab = t }, modifier = Modifier.weight(1f)) {
                        Text(t, color = if (tab == t) Gold else Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                when (tab) {
                    "Markets" -> {
                        Text("Market overview", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        StatusCard("Live market data", "Not connected yet. A verified market-data provider and backend service must be configured before displaying live prices.")
                        listOf("BTC / USDT", "ETH / USDT", "BNB / USDT", "SOL / USDT").forEach { pair ->
                            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(pair, color = White, fontWeight = FontWeight.SemiBold)
                                    Text("Awaiting live feed", color = Muted, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                    "Trade" -> {
                        Text("Spot trading", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        StatusCard("Trading engine not connected", "Buy and sell orders will be enabled only after a backend matching engine, risk controls, fees and ledger are deployed and tested. No simulated orders or balances are created.")
                    }
                    "Orders" -> {
                        Text("Order history", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        StatusCard("No trading backend connected", "Order history will load from the authenticated exchange API after it is deployed.")
                    }
                    "P2P" -> {
                        Text("P2P marketplace", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        StatusCard("P2P is not active", "P2P requires verified merchants, escrow, dispute handling, payment verification and fraud controls. No fake offers are shown.")
                    }
                    "Assets" -> {
                        Text("My assets", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        StatusCard("Custody and ledger not configured", "No deposit address or withdraw button is shown until custody, double-entry accounting, reconciliation, withdrawal approvals and compliance controls are operational.")
                    }
                }
            }
            Text("Exchange services are not yet live. Do not send funds to this app.", color = Gold, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(12.dp))
        }
    }
}

@Composable
private fun StatusCard(title: String, body: String) {
    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Gold, fontWeight = FontWeight.Bold)
            Text(body, color = White, fontSize = 13.sp)
        }
    }
}
