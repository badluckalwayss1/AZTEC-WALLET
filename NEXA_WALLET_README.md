# Nexa Wallet — cloud build

This branch contains the Nexa Wallet Android project archive and a GitHub Actions workflow.

## Build
1. Open the Actions tab and choose **Build Nexa Wallet APK**.
2. Run the workflow manually, or push a commit to the `nexa-wallet` branch.
3. When the run succeeds, open the run and download the **Nexa-Wallet-debug-APK** artifact.

The workflow extracts `NexaWallet_Phone_CloudBuild.zip`, builds the Android project with JDK 17 and Gradle 8.9, and uploads the debug APK.

## Important security and product status
This is an early self-custody Ethereum wallet prototype. It currently includes local wallet creation/restoration and encrypted local mnemonic storage. It is **not** a production-ready wallet: transaction signing/broadcasting, token support, comprehensive recovery testing, security review, and independent audit are still outstanding. Never use it to store real funds. Test only with testnet assets until the implementation has been independently reviewed.
