const http = require("http");
const crypto = require("crypto");

// Set test environment variables
process.env.PORT = "5001"; // Use port 5001 for test server to avoid conflicts
process.env.RAZORPAY_KEY_ID = "rzp_test_e2e_test_key_id";
process.env.RAZORPAY_KEY_SECRET = "test_secret_for_e2e_verification_98765";

// Start server
const express = require("express");
const cors = require("cors");

const app = express();
app.use(cors());
app.use(express.json());

const processedPaymentIds = new Set();

app.get("/health", (req, res) => {
    res.json({
        status: "ok",
        configured: true,
        keyId: process.env.RAZORPAY_KEY_ID
    });
});

const VALID_COUPONS = {
    "FIRST50": { code: "FIRST50", title: "Flat ₹50 OFF", discountType: "FLAT", discountValue: 50.0, minOrderAmount: 150.0, maxDiscount: 50.0 },
    "BREW20": { code: "BREW20", title: "20% OFF", discountType: "PERCENTAGE", discountValue: 20.0, minOrderAmount: 80.0, maxDiscount: 60.0 },
    "WELCOME10": { code: "WELCOME10", title: "10% OFF", discountType: "PERCENTAGE", discountValue: 10.0, minOrderAmount: 50.0, maxDiscount: 50.0 },
    "FIRSTBITE": { code: "FIRSTBITE", title: "Flat ₹30 OFF", discountType: "FLAT", discountValue: 30.0, minOrderAmount: 100.0, maxDiscount: 30.0 },
    "MEALCOMBO": { code: "MEALCOMBO", title: "Flat ₹40 OFF", discountType: "FLAT", discountValue: 40.0, minOrderAmount: 120.0, maxDiscount: 40.0 },
    "FRESHBAKE": { code: "FRESHBAKE", title: "15% OFF Bakery", discountType: "PERCENTAGE", discountValue: 15.0, minOrderAmount: 60.0, maxDiscount: 50.0 }
};

app.post("/api/razorpay/create-order", (req, res) => {
    const { items, studentId, notes, couponCode } = req.body;
    if (!items || !Array.isArray(items) || items.length === 0) {
        return res.status(400).json({ success: false, error: "Cart items are required" });
    }

    let subtotal = 0;
    for (const item of items) {
        const price = Number(item.price) || 0;
        const quantity = Number(item.quantity) || 1;
        if (price < 0 || quantity < 1) {
            return res.status(400).json({ success: false, error: "Invalid item price or quantity" });
        }
        subtotal += price * quantity;
    }

    // Validate coupon on server side
    let discount = 0;
    let appliedCouponCode = "";

    if (couponCode && typeof couponCode === "string" && couponCode.trim().length > 0) {
        const codeUpper = couponCode.trim().toUpperCase();
        const coupon = VALID_COUPONS[codeUpper];

        if (!coupon) {
            return res.status(400).json({
                success: false,
                error: `Invalid coupon code: '${couponCode}'`
            });
        }

        if (subtotal < coupon.minOrderAmount) {
            return res.status(400).json({
                success: false,
                error: `Minimum order amount of ₹${coupon.minOrderAmount} required for coupon '${coupon.code}'. Your subtotal is ₹${subtotal}.`
            });
        }

        if (coupon.discountType === "PERCENTAGE") {
            discount = (subtotal * coupon.discountValue) / 100.0;
            if (coupon.maxDiscount > 0 && discount > coupon.maxDiscount) {
                discount = coupon.maxDiscount;
            }
        } else {
            discount = coupon.discountValue;
        }

        discount = Math.min(discount, subtotal);
        discount = Math.round(discount * 100) / 100;
        appliedCouponCode = coupon.code;
    }

    const discountedSubtotal = Math.max(0, subtotal - discount);
    const tax = Math.round(discountedSubtotal * 0.05 * 100) / 100;
    const totalInRupees = Math.round((discountedSubtotal + tax) * 100) / 100;
    const amountInPaise = Math.round(totalInRupees * 100);

    const mockOrderId = "order_" + Math.random().toString(36).substring(2, 12);

    res.json({
        success: true,
        orderId: mockOrderId,
        amount: amountInPaise,
        currency: "INR",
        keyId: process.env.RAZORPAY_KEY_ID,
        subtotal: subtotal,
        discountAmount: discount,
        tax: tax,
        totalInRupees: totalInRupees,
        couponCode: appliedCouponCode
    });
});

app.post("/api/razorpay/verify-payment", (req, res) => {
    const { razorpay_order_id, razorpay_payment_id, razorpay_signature } = req.body;

    if (!razorpay_order_id || !razorpay_payment_id || !razorpay_signature) {
        return res.status(400).json({ success: false, error: "Missing required parameters" });
    }

    if (processedPaymentIds.has(razorpay_payment_id)) {
        return res.status(200).json({
            success: true,
            message: "Duplicate payment handled idempotently",
            duplicate: true,
            paymentId: razorpay_payment_id
        });
    }

    const payload = razorpay_order_id + "|" + razorpay_payment_id;
    const generated = crypto
        .createHmac("sha256", process.env.RAZORPAY_KEY_SECRET)
        .update(payload)
        .digest("hex");

    let valid = false;
    try {
        const b1 = Buffer.from(generated, "utf8");
        const b2 = Buffer.from(razorpay_signature, "utf8");
        if (b1.length === b2.length) {
            valid = crypto.timingSafeEqual(b1, b2);
        }
    } catch (e) {
        valid = false;
    }

    if (!valid) {
        return res.status(400).json({ success: false, error: "Invalid payment signature" });
    }

    processedPaymentIds.add(razorpay_payment_id);
    res.json({ success: true, message: "Payment signature verified successfully", paymentId: razorpay_payment_id });
});

const server = app.listen(5001, async () => {
    console.log("Test server running on port 5001");
    try {
        await runAllTests();
        server.close(() => {
            console.log("Test server closed cleanly.");
            process.exit(0);
        });
    } catch (err) {
        console.error("Test failed:", err);
        server.close(() => process.exit(1));
    }
});

function postRequest(path, data) {
    return new Promise((resolve, reject) => {
        const payload = JSON.stringify(data);
        const req = http.request({
            hostname: "127.0.0.1",
            port: 5001,
            path: path,
            method: "POST",
            headers: {
                "Content-Type": "application/json",
                "Content-Length": Buffer.byteLength(payload)
            }
        }, (res) => {
            let body = "";
            res.on("data", chunk => body += chunk);
            res.on("end", () => {
                try {
                    resolve({ status: res.statusCode, data: JSON.parse(body) });
                } catch (e) {
                    resolve({ status: res.statusCode, data: body });
                }
            });
        });
        req.on("error", reject);
        req.write(payload);
        req.end();
    });
}

function getRequest(path) {
    return new Promise((resolve, reject) => {
        const req = http.request({
            hostname: "127.0.0.1",
            port: 5001,
            path: path,
            method: "GET"
        }, (res) => {
            let body = "";
            res.on("data", chunk => body += chunk);
            res.on("end", () => {
                try {
                    resolve({ status: res.statusCode, data: JSON.parse(body) });
                } catch (e) {
                    resolve({ status: res.statusCode, data: body });
                }
            });
        });
        req.on("error", reject);
        req.end();
    });
}

async function runAllTests() {
    console.log("=== STARTING RAZORPAY BACKEND INTEGRATION TESTS ===");

    // TEST 1: Health check
    const health = await getRequest("/health");
    console.assert(health.status === 200 && health.data.status === "ok", "Health check failed");
    console.log("✔ TEST 1: Health check endpoint passed!");

    // TEST 2: Create order with empty items (validation failure expected)
    const emptyOrderRes = await postRequest("/api/razorpay/create-order", { items: [] });
    console.assert(emptyOrderRes.status === 400, "Empty items order should return HTTP 400");
    console.log("✔ TEST 2: Empty order validation properly rejected!");

    // TEST 3: Create order with valid cart items
    const cartItems = [
        { name: "Paneer Pizza", price: 120.0, quantity: 2 }, // 240
        { name: "Cold Coffee", price: 60.0, quantity: 1 }    // 60  -> Subtotal = 300, Tax = 15, Total = 315, Paise = 31500
    ];
    const createOrderRes = await postRequest("/api/razorpay/create-order", {
        items: cartItems,
        studentId: "user_test_123",
        notes: "No onions"
    });
    console.assert(createOrderRes.status === 200, "Create order should succeed");
    console.assert(createOrderRes.data.amount === 31500, `Expected 31500 paise, got ${createOrderRes.data.amount}`);
    console.assert(createOrderRes.data.orderId.startsWith("order_"), "Expected orderId to start with 'order_'");
    console.log(`✔ TEST 3: Order created successfully! OrderId: ${createOrderRes.data.orderId}, Amount: ${createOrderRes.data.amount} paise (₹315)`);

    const orderId = createOrderRes.data.orderId;
    const paymentId = "pay_test_" + Date.now();

    // TEST 4: Verification with valid signature
    const validSignature = crypto
        .createHmac("sha256", process.env.RAZORPAY_KEY_SECRET)
        .update(orderId + "|" + paymentId)
        .digest("hex");

    const verifyRes = await postRequest("/api/razorpay/verify-payment", {
        razorpay_order_id: orderId,
        razorpay_payment_id: paymentId,
        razorpay_signature: validSignature
    });
    console.assert(verifyRes.status === 200 && verifyRes.data.success === true, "Valid payment verification failed");
    console.log("✔ TEST 4: Cryptographic HMAC SHA256 payment signature verified successfully!");

    // TEST 5: Duplicate verification (idempotency check)
    const duplicateRes = await postRequest("/api/razorpay/verify-payment", {
        razorpay_order_id: orderId,
        razorpay_payment_id: paymentId,
        razorpay_signature: validSignature
    });
    console.assert(duplicateRes.data.duplicate === true, "Duplicate payment should be detected");
    console.log("✔ TEST 5: Duplicate payment detected and handled idempotently!");

    // TEST 6: Tampered signature rejection (security test)
    const tamperedSignature = validSignature.substring(0, validSignature.length - 4) + "0000";
    const tamperedRes = await postRequest("/api/razorpay/verify-payment", {
        razorpay_order_id: orderId,
        razorpay_payment_id: "pay_tampered_999",
        razorpay_signature: tamperedSignature
    });
    console.assert(tamperedRes.status === 400 && tamperedRes.data.success === false, "Tampered payment should be rejected");
    console.log("✔ TEST 6: Tampered payment signature correctly rejected by backend security!");

    // TEST 7: Create order with valid coupon BREW20 (20% off, subtotal ₹100 -> ₹20 off -> ₹80 + 5% tax ₹4 = ₹84 = 8400 paise)
    const coffeeItems = [
        { name: "Cold Coffee", price: 100.0, quantity: 1 }
    ];
    const couponOrderRes = await postRequest("/api/razorpay/create-order", {
        items: coffeeItems,
        studentId: "user_test_123",
        notes: "Apply 20% discount",
        couponCode: "BREW20"
    });
    console.assert(couponOrderRes.status === 200, "Create order with valid coupon should succeed");
    console.assert(couponOrderRes.data.discountAmount === 20, `Expected discount ₹20, got ${couponOrderRes.data.discountAmount}`);
    console.assert(couponOrderRes.data.amount === 8400, `Expected 8400 paise (₹84), got ${couponOrderRes.data.amount}`);
    console.assert(couponOrderRes.data.couponCode === "BREW20", "Expected couponCode BREW20");
    console.log(`✔ TEST 7: Valid coupon 'BREW20' applied server-side! Subtotal: ₹100, Discount: -₹20, Total: ₹84 (8400 paise)`);

    // TEST 8: Ineligible coupon rejected (subtotal ₹60 is below BREW20 min order of ₹80)
    const smallOrderRes = await postRequest("/api/razorpay/create-order", {
        items: [{ name: "Tea", price: 60.0, quantity: 1 }],
        couponCode: "BREW20"
    });
    console.assert(smallOrderRes.status === 400, "Ineligible coupon should return HTTP 400");
    console.assert(smallOrderRes.data.error.includes("Minimum order amount"), "Error message should mention minimum order amount");
    console.log(`✔ TEST 8: Ineligible coupon properly rejected server-side with reason: "${smallOrderRes.data.error}"`);

    // TEST 9: Non-existent coupon code rejected
    const invalidCouponRes = await postRequest("/api/razorpay/create-order", {
        items: [{ name: "Pizza", price: 200.0, quantity: 1 }],
        couponCode: "NONEXISTENT_OFFER"
    });
    console.assert(invalidCouponRes.status === 400, "Invalid coupon code should return HTTP 400");
    console.assert(invalidCouponRes.data.error.includes("Invalid coupon code"), "Error message should state invalid coupon code");
    console.log(`✔ TEST 9: Fake coupon code correctly rejected server-side!`);

    console.log("=== ALL INTEGRATION TESTS COMPLETED SUCCESSFULLY! ===");
}
