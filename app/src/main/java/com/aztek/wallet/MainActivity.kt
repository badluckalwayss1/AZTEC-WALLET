package com.aztek.wallet

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.DisposableEffect
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.web3j.crypto.MnemonicUtils
import java.security.SecureRandom
import java.util.concurrent.Executors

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
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold,
                    background = Navy,
                    surface = Panel,
                    onPrimary = Navy,
                    onBackground = White,
                    onSurface = White
                )
            ) {
                AztekAuthenticatedWalletApp { protect ->
                    if (protect) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }
        }
    }
}


@androidx.compose.runtime.Composable
private fun AztekAuthenticatedWalletApp(onProtectScreen: (Boolean) -> Unit) {
    val auth = remember { FirebaseAuth.getInstance() }
    val firestore = remember { FirebaseFirestore.getInstance() }
    var currentUser by remember { mutableStateOf(auth.currentUser?.takeIf { it.isEmailVerified }) }
    var mode by remember { mutableStateOf("Sign in") }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val user = firebaseAuth.currentUser
            if (user != null && user.isEmailVerified) currentUser = user
            else {
                currentUser = null
                if (user != null) firebaseAuth.signOut()
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    if (currentUser != null) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Signed in: ${currentUser?.email ?: ""}", color = Muted, fontSize = 12.sp)
                TextButton(onClick = {
                    auth.signOut()
                    currentUser = null
                    password = ""
                    mode = "Sign in"
                    message = "You have signed out."
                }) { Text("Sign out", color = Gold, fontWeight = FontWeight.Bold) }
            }
            AztekWalletApp(onProtectScreen)
        }
    } else {
        Surface(Modifier.fillMaxSize(), color = Navy) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text("AZKTEK", color = Gold, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                Text("CRYPTO", color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("Sign in to access your wallet", color = Muted)
                Spacer(Modifier.height(24.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Sign in", "Sign up").forEach { item ->
                        Button(
                            onClick = { mode = item; message = "" },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (mode == item) Gold else Panel,
                                contentColor = if (mode == item) Navy else White
                            )
                        ) { Text(item, fontWeight = FontWeight.Bold) }
                    }
                }
                Spacer(Modifier.height(16.dp))
                if (mode == "Sign up") {
                    OutlinedTextField(
                        value = fullName, onValueChange = { fullName = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Full name") }
                    )
                    Spacer(Modifier.height(10.dp))
                }
                OutlinedTextField(
                    value = email, onValueChange = { email = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Email address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, capitalization = KeyboardCapitalization.None)
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Password (at least 6 characters)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done)
                )
                if (mode == "Sign up") {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = confirmPassword, onValueChange = { confirmPassword = it },
                        modifier = Modifier.fillMaxWidth(), singleLine = true,
                        label = { Text("Confirm password") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        val cleanEmail = email.trim().lowercase(Locale.US)
                        when {
                            !cleanEmail.contains("@") || !cleanEmail.substringAfter("@").contains(".") ->
                                message = "Enter a valid email address."
                            password.length < 6 -> message = "Password must be at least 6 characters."
                            mode == "Sign up" && fullName.isBlank() -> message = "Enter your full name."
                            mode == "Sign up" && password != confirmPassword -> message = "Passwords do not match."
                            else -> {
                                busy = true
                                message = ""
                                if (mode == "Sign up") {
                                    auth.createUserWithEmailAndPassword(cleanEmail, password)
                                        .addOnCompleteListener { task ->
                                            if (task.isSuccessful) {
                                                val user = auth.currentUser
                                                if (user == null) {
                                                    busy = false
                                                    message = "Account created, but the user session could not be loaded."
                                                } else {
                                                    val profile = mapOf(
                                                        "uid" to user.uid,
                                                        "displayName" to fullName.trim(),
                                                        "email" to cleanEmail,
                                                        "createdAt" to FieldValue.serverTimestamp()
                                                    )
                                                    firestore.collection("users").document(user.uid).set(profile)
                                                        .addOnCompleteListener { profileTask ->
                                                            user.sendEmailVerification().addOnCompleteListener { verifyTask ->
                                                                auth.signOut()
                                                                busy = false
                                                                mode = "Sign in"
                                                                password = ""
                                                                confirmPassword = ""
                                                                message = if (profileTask.isSuccessful && verifyTask.isSuccessful)
                                                                    "Account created. Verify your email using the link we sent, then sign in."
                                                                else "Account created, but profile or email verification setup failed."
                                                            }
                                                        }
                                                }
                                            } else {
                                                busy = false
                                                message = task.exception?.localizedMessage ?: "Registration failed."
                                            }
                                        }
                                } else {
                                    auth.signInWithEmailAndPassword(cleanEmail, password)
                                        .addOnCompleteListener { task ->
                                            if (task.isSuccessful) {
                                                val user = auth.currentUser
                                                if (user?.isEmailVerified == true) {
                                                    currentUser = user
                                                    message = ""
                                                    busy = false
                                                } else if (user != null) {
                                                    user.sendEmailVerification().addOnCompleteListener {
                                                        auth.signOut()
                                                        message = "Please verify your email first. We sent another verification link."
                                                        busy = false
                                                    }
                                                } else {
                                                    message = "Could not load your account."
                                                    busy = false
                                                }
                                            } else {
                                                message = task.exception?.localizedMessage ?: "Sign in failed."
                                                busy = false
                                            }
                                        }
                                }
                            }
                        }
                    },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                ) { Text(if (busy) "Please wait…" else if (mode == "Sign up") "Create account" else "Sign in", fontWeight = FontWeight.Bold) }

                if (mode == "Sign in") {
                    TextButton(
                        enabled = !busy && email.contains("@"),
                        onClick = {
                            busy = true
                            auth.sendPasswordResetEmail(email.trim()).addOnCompleteListener { task ->
                                busy = false
                                message = if (task.isSuccessful) "Password reset email sent."
                                    else task.exception?.localizedMessage ?: "Could not send password reset email."
                            }
                        }
                    ) { Text("Forgot password?", color = Gold) }
                }
                if (message.isNotBlank()) {
                    Text(message, color = if (message.startsWith("Account created.")) Green else Gold, modifier = Modifier.padding(top = 8.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Email verification is required. Your wallet remains encrypted on this device. Never share your recovery phrase.",
                    color = Muted, fontSize = 12.sp
                )
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun AztekWalletApp(onProtectScreen: (Boolean) -> Unit) {
    val context = LocalContext.current
    var address by remember { mutableStateOf<String?>(null) }
    var pendingMnemonic by remember { mutableStateOf<String?>(null) }
    var restorePhrase by remember { mutableStateOf("") }
    var backupConfirmed by remember { mutableStateOf(false) }
    var screen by remember { mutableStateOf("home") }
    var message by remember { mutableStateOf<String?>(null) }
    var bnbBalance by remember { mutableStateOf<String?>(null) }
    var destination by remember { mutableStateOf("") }
    var sendAmount by remember { mutableStateOf("") }
    var confirmSend by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var lastTxHash by remember { mutableStateOf<String?>(null) }
    val worker = remember { Executors.newSingleThreadExecutor() }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val bsc = remember { BscTestnetService() }

    LaunchedEffect(Unit) {
        runCatching { WalletVault.loadAddress(context) }
            .onSuccess { address = it }
            .onFailure { message = "Wallet storage could not be opened. Restore with your recovery phrase if needed." }
    }

    SideEffect { onProtectScreen(screen == "backup" || screen == "restore") }

    Surface(modifier = Modifier.fillMaxSize(), color = Navy) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text("AZTEK", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("CRYPTO WALLET", color = Muted, fontSize = 11.sp, letterSpacing = 2.sp)
            }

            when (screen) {
                "backup" -> {
                    Text("Your recovery phrase", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Write these 12 words on paper in the correct order. Anyone with these words can control your wallet. AZTEK cannot recover them for you.",
                        color = Muted
                    )
                    Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            pendingMnemonic.orEmpty().split(" ").chunked(3).forEachIndexed { rowIndex, words ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    words.forEachIndexed { columnIndex, word ->
                                        val number = rowIndex * 3 + columnIndex + 1
                                        Surface(modifier = Modifier.weight(1f), color = Navy, shape = RoundedCornerShape(9.dp)) {
                                            Column(Modifier.padding(9.dp)) {
                                                Text(number.toString(), color = Muted, fontSize = 10.sp)
                                                Text(word, color = White, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = backupConfirmed, onCheckedChange = { backupConfirmed = it })
                        Text("I have written down my recovery phrase and stored it safely.", color = White)
                    }
                    Button(
                        onClick = {
                            val phrase = pendingMnemonic ?: return@Button
                            runCatching {
                                WalletVault.saveMnemonic(context, phrase)
                                WalletVault.loadAddress(context)
                            }.onSuccess {
                                address = it
                                pendingMnemonic = null
                                backupConfirmed = false
                                screen = "home"
                                message = "Your Ethereum-compatible wallet address is ready."
                            }.onFailure { error -> message = "Wallet security error (${error.javaClass.simpleName}): ${error.localizedMessage ?: "No additional details"}. Please update the app or try restoring on another secure device." }
                        },
                        enabled = backupConfirmed,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                    ) { Text("I've backed it up — continue", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = {
                        pendingMnemonic = null
                        backupConfirmed = false
                        screen = "home"
                    }) { Text("Cancel", color = Muted) }
                }

                "restore" -> {
                    Text("Restore wallet", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Enter your existing 12- or 24-word BIP-39 recovery phrase. It is processed on this device and encrypted before being saved.",
                        color = Muted
                    )
                    OutlinedTextField(
                        value = restorePhrase,
                        onValueChange = { restorePhrase = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 4,
                        label = { Text("Recovery phrase") },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        )
                    )
                    Button(
                        onClick = {
                            val phrase = restorePhrase.trim().lowercase().replace(Regex("\\s+"), " ")
                            if (!MnemonicUtils.validateMnemonic(phrase)) {
                                message = "That recovery phrase is not a valid BIP-39 phrase."
                            } else {
                                runCatching {
                                    WalletVault.saveMnemonic(context, phrase)
                                    WalletVault.loadAddress(context)
                                }.onSuccess {
                                    address = it
                                    restorePhrase = ""
                                    screen = "home"
                                    message = "Wallet restored on this device."
                                }.onFailure { message = "Wallet could not be restored. Check the phrase and try again." }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                    ) { Text("Restore securely", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { restorePhrase = ""; screen = "home" }) {
                        Text("Cancel", color = Muted)
                    }
                }

                else -> {
                    if (address == null) {
                        Text("Your wallet starts here", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text("Create a new self-custody Ethereum-compatible wallet or restore one you already own.", color = Muted)
                        Button(
                            onClick = {
                                runCatching { WalletEngine.newMnemonic() }
                                    .onSuccess {
                                        pendingMnemonic = it
                                        backupConfirmed = false
                                        screen = "backup"
                                        message = null
                                    }
                                    .onFailure { message = "Wallet creation failed. Please try again." }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                        ) { Text("Create new wallet", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { screen = "restore"; message = null },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Panel, contentColor = White)
                        ) { Text("Restore existing wallet") }
                    } else {
                        Text("Wallet address", color = White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Ethereum / EVM", color = Gold, fontWeight = FontWeight.Bold)
                                Text(address!!, color = White, fontSize = 14.sp)
                                Button(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("AZTEK wallet address", address))
                                        message = "Public address copied."
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                                ) { Text("Copy address") }
                            }
                        }
                        Text("BSC TESTNET", color = Green, fontWeight = FontWeight.Bold)
                        Text("Test network only · Chain ID 97 · tBNB has no real-world value", color = Muted, fontSize = 12.sp)
                        Card(colors = CardDefaults.cardColors(containerColor = Panel), shape = RoundedCornerShape(18.dp)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("BNB balance", color = Muted)
                                Text(bnbBalance?.let { "$it tBNB" } ?: "Not loaded", color = White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                Button(
                                    enabled = !busy,
                                    onClick = {
                                        busy = true
                                        worker.execute {
                                            val result = runCatching { bsc.getBnbBalance(address!!) }
                                            mainHandler.post {
                                                busy = false
                                                result.onSuccess { bnbBalance = it; message = "Testnet balance updated." }
                                                    .onFailure { error -> message = "Balance check failed: " + error.message }
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                                ) { Text(if (busy) "Please wait…" else "Refresh balance") }
                            }
                        }
                        Text("Receive BNB", color = White, fontWeight = FontWeight.Bold)
                        Text("Share the public address above with the sender. Only send BNB on BNB Smart Chain Testnet (chain ID 97).", color = Muted, fontSize = 12.sp)
                        Text("Send test BNB", color = White, fontWeight = FontWeight.Bold)
                        OutlinedTextField(
                            value = destination,
                            onValueChange = { destination = it.trim() },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Recipient 0x address") },
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = sendAmount,
                            onValueChange = { sendAmount = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Amount in BNB") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        Button(
                            enabled = !busy && destination.matches(Regex("^0x[0-9a-fA-F]{40}$")) && (sendAmount.toBigDecimalOrNull()?.let { it > java.math.BigDecimal.ZERO } == true),
                            onClick = { confirmSend = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)
                        ) { Text("Review testnet transfer", fontWeight = FontWeight.Bold) }
                        lastTxHash?.let { hash ->
                            Text("Last transaction", color = Muted)
                            Text(hash, color = Green, fontSize = 12.sp)
                        }
                        Text(
                            "This build sends native testnet BNB only. It does not support mainnet funds, USDT, QR codes or custodial accounts. Do not deposit real funds.",
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }
                }
            }

            if (confirmSend && address != null) {
                AlertDialog(
                    onDismissRequest = { confirmSend = false },
                    title = { Text("Confirm testnet transfer") },
                    text = { Text("Send $sendAmount BNB on BNB Smart Chain TESTNET to:\n$destination\n\nNetwork fees also apply. This cannot be reversed.") },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmSend = false
                            busy = true
                            message = "Preparing and broadcasting testnet transaction…"
                            worker.execute {
                                val result = runCatching {
                                    WalletVault.withCredentials(context) { credentials ->
                                        bsc.sendBnb(credentials, destination, sendAmount)
                                    }
                                }
                                mainHandler.post {
                                    busy = false
                                    result.onSuccess {
                                        lastTxHash = it.transactionHash
                                        message = "Transaction broadcast. Wait for testnet confirmation."
                                        sendAmount = ""
                                        destination = ""
                                        worker.execute {
                                            val bal = runCatching { bsc.getBnbBalance(address!!) }
                                            mainHandler.post { bal.onSuccess { bnbBalance = it } }
                                        }
                                    }.onFailure { error -> message = "Transfer failed: " + error.message }
                                }
                            }
                        }) { Text("Confirm & send") }
                    },
                    dismissButton = { TextButton(onClick = { confirmSend = false }) { Text("Cancel") } }
                )
            }
            if (message != null) Text(message!!, color = Gold, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "Never share your recovery phrase. AZTEK support will never ask for it.",
                color = Muted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

private object WalletEngine {
    fun newMnemonic(): String {
        val entropy = ByteArray(16)
        SecureRandom().nextBytes(entropy)
        return MnemonicUtils.generateMnemonic(entropy)
    }
}
