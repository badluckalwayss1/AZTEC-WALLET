package com.aztek.wallet

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.web3j.crypto.Credentials
import org.web3j.crypto.RawTransaction
import org.web3j.crypto.TransactionEncoder
import org.web3j.utils.Numeric
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.util.concurrent.TimeUnit

/**
 * BNB Smart Chain TESTNET native-BNB operations only.
 * This deliberately does not handle tokens or mainnet funds.
 * Call from a worker thread; methods perform synchronous HTTPS requests.
 */
internal class BscTestnetService(
    private val rpcUrl: String = RPC_URL,
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .build()
) {
    data class SendResult(val transactionHash: String, val amountBnb: String)

    fun getBnbBalance(address: String): String {
        requireAddress(address)
        ensureTestnet()
        val wei = BigInteger(rpc("eth_getBalance", JSONArray().put(address).put("latest")).getString("result").removePrefix("0x"), 16)
        return BigDecimal(wei).movePointLeft(18).stripTrailingZeros().toPlainString()
    }

    fun sendBnb(credentials: Credentials, destination: String, amountBnb: String): SendResult {
        requireAddress(destination)
        val amount = amountBnb.toBigDecimalOrNull() ?: error("Enter a valid BNB amount")
        require(amount > BigDecimal.ZERO) { "Amount must be greater than zero" }
        val wei = amount.movePointRight(18).setScale(0, RoundingMode.UNNECESSARY).toBigIntegerExact()
        ensureTestnet()

        val from = credentials.address
        val nonce = quantity(rpc("eth_getTransactionCount", JSONArray().put(from).put("pending")))
        val gasPrice = quantity(rpc("eth_gasPrice", JSONArray()))
        val call = JSONObject()
            .put("from", from)
            .put("to", destination)
            .put("value", "0x" + wei.toString(16))
        val gasLimit = quantity(rpc("eth_estimateGas", JSONArray().put(call)))
        val fee = gasPrice.multiply(gasLimit)
        val balance = quantity(rpc("eth_getBalance", JSONArray().put(from).put("latest")))
        require(balance >= wei.add(fee)) { "Insufficient BNB for amount and network fee" }

        val tx = RawTransaction.createEtherTransaction(nonce, gasPrice, gasLimit, destination, wei)
        val signed = TransactionEncoder.signMessage(tx, CHAIN_ID, credentials)
        val raw = Numeric.toHexString(signed)
        val hash = rpc("eth_sendRawTransaction", JSONArray().put(raw)).getString("result")
        require(hash.startsWith("0x") && hash.length == 66) { "RPC returned an invalid transaction hash" }
        return SendResult(hash, amount.stripTrailingZeros().toPlainString())
    }

    private fun ensureTestnet() {
        val chainId = quantity(rpc("eth_chainId", JSONArray()))
        require(chainId == BigInteger.valueOf(CHAIN_ID)) {
            "Wrong network. Connect to BNB Smart Chain Testnet (chain ID 97)."
        }
    }

    private fun rpc(method: String, params: JSONArray): JSONObject {
        val body = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", method)
            .put("params", params)
            .toString()
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        val request = Request.Builder().url(rpcUrl).post(body).build()
        http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Blockchain RPC HTTP error: ${response.code}" }
            val parsed = JSONObject(response.body?.string() ?: error("Empty blockchain response"))
            if (parsed.has("error")) error(parsed.getJSONObject("error").optString("message", "Blockchain RPC error"))
            return parsed
        }
    }

    private fun quantity(response: JSONObject): BigInteger {
        val value = response.getString("result")
        require(value.startsWith("0x")) { "Invalid blockchain quantity" }
        return BigInteger(value.removePrefix("0x").ifEmpty { "0" }, 16)
    }

    private fun requireAddress(address: String) {
        require(address.matches(Regex("^0x[0-9a-fA-F]{40}$"))) { "Enter a valid EVM address" }
    }

    companion object {
        const val CHAIN_ID = 97L
        const val RPC_URL = "https://bsc-testnet-dataseed.bnbchain.org"
    }
}
