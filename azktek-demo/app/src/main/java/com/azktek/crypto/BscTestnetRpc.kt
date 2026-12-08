package com.azktek.crypto

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Read-only BNB Smart Chain Testnet JSON-RPC client.
 * This client cannot sign or broadcast transactions.
 */
object BscTestnetRpc {
    const val CHAIN_ID = 97L
    const val RPC_URL = "https://bsc-testnet-dataseed.bnbchain.org"
    const val EXPLORER_URL = "https://testnet.bscscan.com"

    fun getChainId(): Long {
        val connection = (URL(RPC_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 10_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
        }
        try {
            val payload = JSONObject()
                .put("jsonrpc", "2.0")
                .put("method", "eth_chainId")
                .put("params", org.json.JSONArray())
                .put("id", 1)
                .toString()
            connection.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
            val response = stream?.bufferedReader()?.use { it.readText() }
                ?: error("BNB testnet RPC returned HTTP ${connection.responseCode}")
            val json = JSONObject(response)
            if (json.has("error")) {
                error(json.getJSONObject("error").optString("message", "RPC request failed"))
            }
            val result = json.getString("result")
            return result.removePrefix("0x").toLong(16)
        } finally {
            connection.disconnect()
        }
    }
}
