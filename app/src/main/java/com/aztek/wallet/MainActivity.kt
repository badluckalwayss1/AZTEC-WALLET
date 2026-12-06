Kotlin

package com.aztek.wallet

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Navy = Color(0xFF101B32)
private val Gold = Color(0xFFD5AC54)
private val Panel = Color(0xFF1D2B45)
private val White = Color(0xFFFFFFFF)
private val Muted = Color(0xFF9EABC0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                AztekDashboard()
            }
        }
    }
}

@Composable
fun AztekDashboard() {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Navy
    ) {
        LazyColumn(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Text(
                            "AZTEK",
                            color = Gold,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "CRYPTO WALLET",
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }

                    Text("◉", color = Gold, fontSize = 28.sp)
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Panel,
                            RoundedCornerShape(20.dp)
                        )
                        .padding(22.dp)
                ) {
                    Text(
                        "DEMO PORTFOLIO BALANCE",
                        color = Muted,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        "\$12,450.00",
                        color = White,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Illustrative demo balance",
                        color = Gold,
                        fontSize = 12.sp
                    )

                    Spacer(Modifier.height(22.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ActionButton("Receive", Modifier.weight(1f))
@Composable
fun ActionButton(
    label: String,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = { },
        modifier = modifier,
        colors = ButtonDefaults.buttonColors(
            containerColor = Gold,
            contentColor = Navy
        )
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

            item { AssetCard("₿", "Bitcoin", "BTC", "$8,250.00") }
            item { AssetCard("◆", "Ethereum", "ETH", "$3,200.00") }
            item { AssetCard("₮", "Tether", "USDT", "\$1,000.00") }

            item {
                Text(
                    "Markets",
                    color = White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            item { AssetCard("₿", "Bitcoin Market", "BTC/USDT", "Demo") }
            item { AssetCard("◆", "Ethereum Market", "ETH/USDT", "Demo") }

            item {
                Text(
                    "AZTEK WALLET · DEMO VERSION",
                    color = Muted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            }
        }
    }
}

@Composable
fun ActionButton(label: String) {
    Button(
        onClick = { },
        colors = ButtonDefaults.buttonColors(
            containerColor = Gold,
            contentColor = Navy
        ),
        modifier = Modifier.weight(1f)
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun AssetCard(
    symbol: String,
    name: String,
    ticker: String,
    amount: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Panel, RoundedCornerShape(16.dp))
            .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            symbol,
            color = Gold,
            fontSize = 27.sp
        )

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(name, color = White, fontWeight = FontWeight.Bold)
            Text(ticker, color = Muted, fontSize = 12.sp)
        }

        Text(
            amount,
            color = White,
            fontWeight = FontWeight.Bold
        )
    }
}
