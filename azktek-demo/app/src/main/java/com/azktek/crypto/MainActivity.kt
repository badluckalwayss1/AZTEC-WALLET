package com.azktek.crypto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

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
        setContent { MaterialTheme { App() } }
    }

    @Composable
    fun App() {
        var signedIn by remember { mutableStateOf(false) }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var coins by remember { mutableStateOf(emptyList<Coin>()) }
        var selected by remember { mutableStateOf("") }
        var loading by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        var page by remember { mutableStateOf("Market") }
        var sendCoin by remember { mutableStateOf("BTC") }
        var sendAmount by remember { mutableStateOf("") }
        var destination by remember { mutableStateOf("") }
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
                            Coin(
                                o.optString("id"),
                                o.optString("name"),
                                o.optString("symbol").uppercase(Locale.US),
                                o.optDouble("current_price"),
                                o.optDouble("price_change_percentage_24h"),
                                history
                            )
                        }
                    }
                    coins = result
                    if (selected.isBlank() && result.isNotEmpty()) selected = result.first().id
                } catch (e: Exception) {
                    error = "Could not load market data. Check your internet connection and refresh."
                }
                loading = false
            }
        }

        val activeCoin = coins.firstOrNull { it.id == selected } ?: coins.firstOrNull()
        val money = NumberFormat.getCurrencyInstance(Locale.US)

        if (!signedIn) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                Text("AZKTEK CRYPTO", style = MaterialTheme.typography.headlineLarge)
                Text("Demo account sign in")
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    if (email.contains("@") && password.length >= 4) {
                        signedIn = true
                        refresh()
                    } else error = "Enter a valid email and password (4+ characters)."
                }, modifier = Modifier.fillMaxWidth()) { Text("Sign in") }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                Text("Demo only: sign-in is not secure account authentication.")
            }
        } else {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("AZKTEK CRYPTO", style = MaterialTheme.typography.headlineSmall)
                    TextButton(onClick = { signedIn = false; coins = emptyList(); page = "Market" }) { Text("Sign out") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Market", "Send", "Receive").forEach { item ->
                        FilterChip(selected = page == item, onClick = { page = item; notice = "" }, label = { Text(item) })
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (page) {
                    "Market" -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Live crypto rates • USD", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { refresh() }, enabled = !loading) { Text(if (loading) "Loading…" else "Refresh") }
                        }
                        Text("Top 50 by market capitalization")
                        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                        if (activeCoin != null) {
                            Card(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                Column(Modifier.padding(14.dp)) {
                                    Text("${activeCoin.name} (${activeCoin.symbol})", style = MaterialTheme.typography.titleLarge)
                                    Text(money.format(activeCoin.price), style = MaterialTheme.typography.headlineMedium)
                                    Text(String.format(Locale.US, "%.2f%% in 24h", activeCoin.change),
                                        color = if (activeCoin.change >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                    Text("7-day price chart", style = MaterialTheme.typography.labelMedium)
                                    PriceChart(activeCoin.history, Modifier.fillMaxWidth().height(130.dp))
                                }
                            }
                        }
                        LazyColumn(Modifier.weight(1f)) {
                            items(coins) { c ->
                                ListItem(
                                    headlineContent = { Text(c.name) },
                                    supportingContent = { Text(c.symbol) },
                                    trailingContent = {
                                        Column {
                                            Text(money.format(c.price))
                                            Text(String.format(Locale.US, "%+.2f%%", c.change),
                                                color = if (c.change >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                HorizontalDivider()
                            }
                        }
                        Text("Market data supplied by CoinGecko. Prices may be delayed or rate-limited.", style = MaterialTheme.typography.bodySmall)
                    }
                    "Send" -> {
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            Text("Send crypto • Demo", style = MaterialTheme.typography.titleLarge)
                            Text("This form only creates a local demo preview. No coins will be sent.")
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(sendCoin, { sendCoin = it.uppercase(Locale.US) }, label = { Text("Coin symbol (e.g. BTC)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(sendAmount, { sendAmount = it }, label = { Text("Amount") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(destination, { destination = it }, label = { Text("Recipient wallet address (demo)") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(12.dp))
                            Button(onClick = {
                                val amount = sendAmount.toDoubleOrNull()
                                notice = if (sendCoin.isNotBlank() && amount != null && amount > 0 && destination.isNotBlank())
                                    "Demo request recorded locally: $sendAmount $sendCoin to $destination. No cryptocurrency was transferred."
                                else "Enter a coin, a valid positive amount, and a destination."
                            }, modifier = Modifier.fillMaxWidth()) { Text("Preview demo send") }
                            if (notice.isNotBlank()) Text(notice, modifier = Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    else -> {
                        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                            Text("Receive crypto • Demo", style = MaterialTheme.typography.titleLarge)
                            Text("This is a sample display only. Do not send funds to this placeholder.")
                            Spacer(Modifier.height(16.dp))
                            Text("Demo receiving address", style = MaterialTheme.typography.labelLarge)
                            Card(Modifier.fillMaxWidth()) {
                                Text("AZKTEK-DEMO-ADDRESS-NOT-ON-CHAIN", modifier = Modifier.padding(16.dp))
                            }
                            Text("Coin: BTC (illustrative)", modifier = Modifier.padding(top = 12.dp))
                            Text("A real receiving address and QR code require a properly integrated wallet. This demo does not generate either.")
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun PriceChart(values: List<Double>, modifier: Modifier = Modifier) {
        val lineColor = MaterialTheme.colorScheme.primary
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
            drawPath(path, color = lineColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
        }
    }
}
