# AZTEK CRYPTO WALLET

AZTEK is an Android self-custody wallet project.

## Current implementation status

This branch adds the first real wallet foundation:

- Generates a 12-word BIP-39 recovery phrase using secure random entropy.
- Derives an Ethereum address using the BIP-44 Ethereum derivation implemented by web3j.
- Encrypts the recovery phrase with AES-256-GCM using a non-exportable Android Keystore key.
- Stores the encrypted vault in app-private internal storage.
- Supports restoring a BIP-39 phrase on the device.
- Hides the recovery phrase screen from screenshots and screen recording where Android honors FLAG_SECURE.
- Removes the old fake portfolio balances and simulated market prices.

## Not yet enabled

This is NOT yet a production-ready wallet. Do not deposit funds.

The following still need implementation and testing:

- Live native ETH and ERC-20 token balances from trusted RPC providers.
- QR-code receiving.
- Transaction fee estimation, transaction review, signing and broadcast.
- Nonce management, chain selection and transaction history.
- Additional networks and assets (Bitcoin, Solana, TRON, BNB Chain, USDT variants).
- Recovery, backup, device migration and security test coverage.
- Independent security audit and release signing.

The current address is an Ethereum BIP-44 address and can be reused on EVM-compatible networks, but balances and tokens are chain-specific.

## Security notes

- The recovery phrase is never sent to a server by this implementation.
- The phrase is encrypted locally using Android Keystore AES-GCM.
- Android app backup is disabled so the encrypted file is not silently copied without its Keystore key.
- Users must write the recovery phrase down offline. Losing it may permanently lose access to funds.
- Never commit real recovery phrases, private keys, RPC secrets or signing credentials.

## Build

Open this project in Android Studio with JDK 17 and Android SDK 35, then build the app debug variant.
