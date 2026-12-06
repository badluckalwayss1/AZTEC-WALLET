package com.aztek.wallet

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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
                AztekDashboard(
                    onDemoAction = { action ->
                        Toast.makeText(
                            this,
                            "$action is unavailable in this demo wallet.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }
    }
}

private data class WalletAsset(
    val symbol: String,
    val name: String,
    val ticker: String,
    val balance: String,
    val change: String
)

private val demoAssets = listOf(
    WalletAsset("₿", "Bitcoin", "BTC", "\$8,250.00", "+2.4%"),
    WalletAsset("◆", "Ethereum", "ETH", "\$3,200.00", "+1.8%"),
    WalletAsset("₮", "Tether", "USDT", "$1,000.00", "0.0%")
)

@Composable
private fun AztekDashboard(onDemoAction: (String) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Navy
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "AZTEK",
                            color = Gold,
                            fontSize = 29.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "CRYPTO WALLET",
                            color = Muted,
                            fontSize = 11.sp,
                            letterSpacing = 2.sp
                        )
                    }
                    Surface(color = Panel, shape = CircleShape) {
                        Text(
                            text = "A",
                            color = Gold,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 17.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel)
                ) {
                    Column(modifier = Modifier.padding(22.dp)) {
                        Text(
                            text = "TOTAL PORTFOLIO VALUE",
                            color = Muted,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "\$12,450.00",
                            color = White,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Illustrative demo balance",
                            color = Gold,
                            fontSize = 12.sp
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            DemoButton(
                                label = "Receive",
                                modifier = Modifier.weight(1f),
                                onClick = { onDemoAction("Receive") }
                            )
                            DemoButton(
                                label = "Send",
                                modifier = Modifier.weight(1f),
                                onClick = { onDemoAction("Send") }
                            )
                        }
                    }
                }
            }

            item { SectionHeading("My assets") }

            items(demoAssets) { asset ->
                AssetCard(asset)
            }

            item { SectionHeading("Market overview") }

            item {
                MarketCard(
                    symbol = "₿",
                    name = "Bitcoin",
                    ticker = "BTC / USDT",
                    price = "\$67,420.00",
                    change = "+2.4%"
                )
            }

            item {
                MarketCard(
                    symbol = "◆",
                    name = "Ethereum",
                    ticker = "ETH / USDT",
                    price = "\$3,480.00",
                    change = "+1.8%"
                )
            }

            item {
                Text(
                    text = "DEMO DATA ONLY • NOT CONNECTED TO A BLOCKCHAIN OR EXCHANGE",
                    color = Muted,
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(top = 4.dp, bottom = 28.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String) {
    Text(
        text = title,
        color = White,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun DemoButton(
    label: String,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Gold,
            contentColor = Navy
        )
    ) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AssetCard(asset: WalletAsset) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = asset.symbol,
                color = Gold,
                fontSize = 27.sp,
                modifier = Modifier.padding(end = 14.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(asset.name, color = White, fontWeight = FontWeight.SemiBold)
                Text(asset.ticker, color = Muted, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(asset.balance, color = White, fontWeight = FontWeight.Bold)
                Text(asset.change, color = Green, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun MarketCard(
    symbol: String,
    name: String,
    ticker: String,
    price: String,
    change: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = symbol,
                color = Gold,
                fontSize = 26.sp,
                modifier = Modifier.padding(end = 14.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(name, color = White, fontWeight = FontWeight.SemiBold)
                Text(ticker, color = Muted, fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(price, color = White, fontWeight = FontWeight.Bold)
                Text(change, color = Green, fontSize = 12.sp)
            }
        }
    }
}
