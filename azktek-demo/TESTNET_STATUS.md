# AZKTEK CRYPTO — testnet foundation

This branch makes the Android application ID consistent with the Kotlin namespace and the Firebase Android app registration: `com.azktek.crypto`.

## BNB Smart Chain testnet connectivity

`BscTestnetRpc` is a read-only JSON-RPC helper for BNB Smart Chain Testnet:
- Chain ID: 97
- RPC: https://bsc-testnet-dataseed.bnbchain.org
- Explorer: https://testnet.bscscan.com

It currently supports only `eth_chainId`. It does not create or store keys, sign transactions, broadcast transfers, or handle funds.

## Current functionality and limitations

- Firebase email/password authentication code is present; live sign-up/sign-in/sign-out still needs verification on a configured device.
- The current wallet, send, and receive screens are explicitly placeholders.
- No private-key wallet generation, encrypted key storage, BNB balance display, or BEP-20 USDT transfer is implemented.
- Custodial wallets require a separate trusted backend and secure signing/key-management infrastructure. Do not represent a Firebase profile or a client-side balance as custody.
- Do not deposit real funds. Testnet connectivity is not proof that transfers or custody work.

## Next implementation gates

1. Build and install this branch; verify Firebase authentication using a test account.
2. Add a visible network diagnostic that confirms the RPC reports chain ID 97.
3. Implement non-custodial key generation and encrypted storage only after a security review of the chosen EVM library and Android Keystore design.
4. Verify a legitimate testnet ERC-20 contract before enabling token display or transfer.
5. Build custodial services separately with audited backend signing, withdrawal controls, monitoring, and operational procedures.
