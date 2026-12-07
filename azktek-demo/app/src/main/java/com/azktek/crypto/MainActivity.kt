package com.azktek.crypto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.URL
import java.text.NumberFormat
import java.util.Locale

data class Coin(val name:String,val symbol:String,val price:Double,val change:Double)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { App() } }
    }
    @Composable fun App() {
        var signedIn by remember { mutableStateOf(false) }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        var coins by remember { mutableStateOf(emptyList<Coin>()) }
        var loading by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        fun refresh() {
            loading = true; error = ""
            lifecycleScope.launch {
                try {
                    coins = withContext(Dispatchers.IO) {
                        val raw = URL("https://api.coingecko.com/api/v3/coins/markets?vs_currency=usd&order=market_cap_desc&per_page=50&page=1&sparkline=false").readText()
                        val arr = JSONArray(raw)
                        (0 until arr.length()).map { i ->
                            val o=arr.getJSONObject(i)
                            Coin(o.optString("name"),o.optString("symbol").uppercase(Locale.US),o.optDouble("current_price"),o.optDouble("price_change_percentage_24h"))
                        }
                    }
                } catch (e:Exception) { error = "Could not load rates. Check internet and try again." }
                loading = false
            }
        }
        if (!signedIn) {
            Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement=Arrangement.Center) {
                Text("AZKTEK CRYPTO", style=MaterialTheme.typography.headlineLarge)
                Text("Demo account sign in")
                Spacer(Modifier.height(20.dp))
                OutlinedTextField(email,{email=it},label={Text("Email")}, modifier=Modifier.fillMaxWidth())
                OutlinedTextField(password,{password=it},label={Text("Password")}, modifier=Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Button(onClick={ if(email.contains("@") && password.length>=4) { signedIn=true; refresh() } else error="Enter a valid email and password (4+ characters)." }, modifier=Modifier.fillMaxWidth()) { Text("Sign in") }
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
                Text("Demo only: this sign-in is not secure authentication.")
            }
        } else {
            Column(Modifier.fillMaxSize().padding(16.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                    Text("AZKTEK CRYPTO",style=MaterialTheme.typography.headlineSmall)
                    TextButton(onClick={signedIn=false;coins= emptyList()}) { Text("Sign out") }
                }
                Text("Live market rates • USD")
                Spacer(Modifier.height(8.dp))
                Row {
                    Button(onClick={refresh()},enabled=!loading) { Text(if(loading) "Loading…" else "Refresh") }
                    Spacer(Modifier.width(8.dp))
                    Text("Top 50 by market cap",modifier=Modifier.padding(top=12.dp))
                }
                if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
                LazyColumn {
                    items(coins) { c ->
                        ListItem(
                            headlineContent={Text(c.name)},
                            supportingContent={Text(c.symbol)},
                            trailingContent={Column {
                                Text("$"+NumberFormat.getNumberInstance(Locale.US).format(c.price))
                                Text(String.format(Locale.US,"%.2f%%",c.change),color=if(c.change>=0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            }}
                        )
                        HorizontalDivider()
                    }
                }
                Text("Receive / Send are disabled in this demo. No wallet or transactions are connected.",style=MaterialTheme.typography.bodySmall)
            }
        }
    }
}
