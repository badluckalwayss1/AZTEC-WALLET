# Firebase setup for AZKTEK CRYPTO

Android application ID: `com.aztek.crypto`

## Firebase Console steps
1. Open https://console.firebase.google.com/ and create a project.
2. Add an Android app with package name `com.aztek.crypto` (the Android application ID).
3. Download `google-services.json` and place it at `azktek-demo/app/google-services.json`.
4. In Authentication > Sign-in method, enable Email/Password.
5. In Firestore Database, create a database and deploy the rules from `firestore.rules`.

## Security model
- Firebase Authentication UID is the owner key for user data.
- A user can read only `users/{theirUid}`.
- User profile creation/update is restricted to basic profile fields.
- Wallet balances and ledger entries are client read-only; all writes are denied until trusted server-side transaction functions are implemented.
- All unspecified collections are denied by default.

## Important
The Firebase Android configuration file contains app configuration, not an Admin SDK private key. Never commit service-account private keys, admin credentials, passwords, or signing keys.
Firestore rules do not make client-submitted wallet balances trustworthy. Deposits, withdrawals, swaps, escrow, and payout status must be validated and written by trusted backend code. Do not enable real-money or crypto operations until that backend and its operational controls have been reviewed.
