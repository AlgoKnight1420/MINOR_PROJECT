# Razorpay Payment Gateway Integration Guide

This guide describes how to run and configure the Razorpay Payment Gateway integration in your Cafe Food Ordering App.

---

## 1. Overview of Architecture

- **Android App (`app/`)**: Uses Razorpay Standard Checkout SDK (`com.razorpay:checkout:1.6.36`). Supports UPI, Cards, Net Banking, and Wallets.
- **Backend Service (`server/`)**: Secure Node.js / Express backend with official `razorpay` SDK.
  - Generates Razorpay Order IDs from server-side trusted calculations in paise (1 INR = 100 paise).
  - Performs HMAC SHA256 cryptographic signature verification.
  - Never exposes `RAZORPAY_KEY_SECRET` to the client.
- **Database (Cloud Firestore)**: Saves `paymentStatus = "PAID"`, `razorpayOrderId`, `razorpayPaymentId`, and `razorpaySignature` in the `orders` collection upon successful verification.

---

## 2. Setting Up Razorpay Credentials (Test Mode)

1. Sign in to your [Razorpay Dashboard](https://dashboard.razorpay.com/).
2. In the left sidebar, ensure your account is in **Test Mode**.
3. Go to **Settings** -> **API Keys**.
4. Click **Generate Test Key** (or use existing active keys).
5. Open `server/.env` in your project and insert your keys:
   ```env
   RAZORPAY_KEY_ID=rzp_test_YOUR_ACTUAL_KEY_ID
   RAZORPAY_KEY_SECRET=YOUR_ACTUAL_KEY_SECRET
   PORT=5000
   ```

> [!WARNING]
> Never commit `RAZORPAY_KEY_SECRET` to Git or expose it in client code.

---

## 3. Running the Backend Server

Open a terminal in the project directory and run:

```bash
cd server
npm start
```

The server will start on port 5000:
`http://localhost:5000`

### For Android Emulator Testing:
The Android Emulator uses `10.0.2.2` to access the host machine's `localhost`.
The app is already pre-configured to communicate with:
`http://10.0.2.2:5000`

### For Physical Android Device Testing:
If testing on a physical phone connected to your local Wi-Fi, update `Constants.RAZORPAY_BACKEND_URL` in `app/src/main/java/com/canteen/foodordering/utils/Constants.java` to your machine's local IP (e.g., `http://192.168.1.10:5000`).

---

## 4. Testing End-to-End Payment Flows

You can verify the backend anytime by running:
```bash
cd server
node test_e2e_razorpay.js
```

### Razorpay Test Payment Instruments:
When the Razorpay Checkout opens in Test Mode on the Android app:
- **UPI**: Enter `success@razorpay` for a successful UPI payment, or `failure@razorpay` to simulate a failed payment.
- **Cards**: Use standard Razorpay test card `4111 1111 1111 1111` with any future expiry date and CVV `123`. Enter OTP `1234` for success.
- **Cash at Counter**: Selecting "Cash at Counter" skips Razorpay and places the order directly as cash.
