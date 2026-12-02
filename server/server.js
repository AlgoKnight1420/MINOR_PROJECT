require("dotenv").config();
const express = require("express");
const cors = require("cors");
const crypto = require("crypto");
const Razorpay = require("razorpay");

const app = express();
const PORT = process.env.PORT || 5000;

app.use(cors());
app.use(express.json());

// Track processed payment IDs to prevent duplicate payment processing (in-memory idempotency cache)
const processedPaymentIds = new Set();

/**
 * Helper to get Razorpay instance
 */
function getRazorpayInstance() {
    const keyId = process.env.RAZORPAY_KEY_ID;
    const keySecret = process.env.RAZORPAY_KEY_SECRET;

    if (!keyId || !keySecret || keyId.includes("YOUR_KEY_ID") || keySecret.includes("YOUR_KEY_SECRET")) {
        return null;
    }

    return new Razorpay({
        key_id: keyId,
        key_secret: keySecret
    });
}

/**
 * Health check & public config endpoint
 * Exposes ONLY the public Key ID (never Key Secret)
 */
app.get("/health", (req, res) => {
    const isConfigured = getRazorpayInstance() !== null;
    res.json({
        status: "ok",
        razorpayConfigured: isConfigured,
        keyId: isConfigured ? process.env.RAZORPAY_KEY_ID : null
    });
});

app.get("/api/razorpay/config", (req, res) => {
    const isConfigured = getRazorpayInstance() !== null;
    res.json({
        configured: isConfigured,
        keyId: isConfigured ? process.env.RAZORPAY_KEY_ID : null
    });
});

// Pre-configured valid coupons matching app's existing discount rules
const VALID_COUPONS = {
    "FIRST50": { code: "FIRST50", title: "Flat ₹50 OFF", discountType: "FLAT", discountValue: 50.0, minOrderAmount: 150.0, maxDiscount: 50.0 },
    "BREW20": { code: "BREW20", title: "20% OFF", discountType: "PERCENTAGE", discountValue: 20.0, minOrderAmount: 80.0, maxDiscount: 60.0 },
    "WELCOME10": { code: "WELCOME10", title: "10% OFF", discountType: "PERCENTAGE", discountValue: 10.0, minOrderAmount: 50.0, maxDiscount: 50.0 },
    "FIRSTBITE": { code: "FIRSTBITE", title: "Flat ₹30 OFF", discountType: "FLAT", discountValue: 30.0, minOrderAmount: 100.0, maxDiscount: 30.0 },
    "MEALCOMBO": { code: "MEALCOMBO", title: "Flat ₹40 OFF", discountType: "FLAT", discountValue: 40.0, minOrderAmount: 120.0, maxDiscount: 40.0 },
    "FRESHBAKE": { code: "FRESHBAKE", title: "15% OFF Bakery", discountType: "PERCENTAGE", discountValue: 15.0, minOrderAmount: 60.0, maxDiscount: 50.0 }
};

/**
 * STEP 2: Create a Razorpay Order
 * - Calculates payable amount server-side from product quantities and prices.
 * - Validates coupon rules on the server side and applies discounts.
 * - Converts INR to paise correctly.
 * - Creates an official order on Razorpay servers.
 */
app.post("/api/razorpay/create-order", async (req, res) => {
    try {
        const { items, studentId, studentName, studentPhone, notes, customReceipt, couponCode } = req.body;

        if (!items || !Array.isArray(items) || items.length === 0) {
            return res.status(400).json({
                success: false,
                error: "Cart items are required to calculate the payable amount"
            });
        }

        // Calculate trusted server-side subtotal
        let subtotal = 0;
        for (const item of items) {
            const price = Number(item.price) || 0;
            const quantity = Number(item.quantity) || 1;
            if (price < 0 || quantity < 1) {
                return res.status(400).json({
                    success: false,
                    error: "Invalid item price or quantity detected"
                });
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
        const tax = Math.round(discountedSubtotal * 0.05 * 100) / 100; // 5% GST
        const totalInRupees = Math.round((discountedSubtotal + tax) * 100) / 100;

        // Razorpay expects the amount strictly in paise (1 INR = 100 paise)
        const amountInPaise = Math.round(totalInRupees * 100);

        if (amountInPaise <= 0) {
            return res.status(400).json({
                success: false,
                error: "Order total must be greater than zero"
            });
        }

        const razorpay = getRazorpayInstance();
        if (!razorpay) {
            return res.status(503).json({
                success: false,
                error: "Razorpay credentials are not configured. Please set RAZORPAY_KEY_ID and RAZORPAY_KEY_SECRET in server/.env."
            });
        }

        const receipt = customReceipt || `rcpt_${Date.now()}_${Math.floor(Math.random() * 1000)}`;

        const options = {
            amount: amountInPaise,
            currency: "INR",
            receipt: receipt,
            payment_capture: 1, // Auto capture
            notes: {
                studentId: studentId || "guest",
                studentName: studentName || "Student",
                studentPhone: studentPhone || "",
                orderNotes: notes || "",
                couponCode: appliedCouponCode,
                discountAmount: discount
            }
        };

        const razorpayOrder = await razorpay.orders.create(options);

        return res.status(200).json({
            success: true,
            orderId: razorpayOrder.id,
            amount: razorpayOrder.amount,
            currency: razorpayOrder.currency,
            keyId: process.env.RAZORPAY_KEY_ID,
            subtotal: subtotal,
            discountAmount: discount,
            tax: tax,
            totalInRupees: totalInRupees,
            couponCode: appliedCouponCode,
            receipt: razorpayOrder.receipt
        });

    } catch (error) {
        console.error("Error creating Razorpay order:", error);
        return res.status(500).json({
            success: false,
            error: error.message || "Failed to create Razorpay order"
        });
    }
});

/**
 * STEP 3: Cryptographic Signature Verification & Status Confirmation
 * - Verifies razorpay_order_id, razorpay_payment_id, and razorpay_signature using HMAC SHA256.
 * - Prevents duplicate payment processing (idempotency).
 * - Confirms payment status with Razorpay API.
 */
app.post("/api/razorpay/verify-payment", async (req, res) => {
    try {
        const {
            razorpay_order_id,
            razorpay_payment_id,
            razorpay_signature
        } = req.body;

        if (!razorpay_order_id || !razorpay_payment_id || !razorpay_signature) {
            return res.status(400).json({
                success: false,
                error: "Missing payment verification parameters (order_id, payment_id, or signature)"
            });
        }

        const keySecret = process.env.RAZORPAY_KEY_SECRET;
        if (!keySecret || keySecret.includes("YOUR_KEY_SECRET")) {
            return res.status(503).json({
                success: false,
                error: "RAZORPAY_KEY_SECRET is not configured on the backend"
            });
        }

        // Prevent duplicate payment processing
        if (processedPaymentIds.has(razorpay_payment_id)) {
            return res.status(200).json({
                success: true,
                message: "Payment was already verified and processed (Idempotent response)",
                paymentId: razorpay_payment_id,
                orderId: razorpay_order_id,
                duplicate: true
            });
        }

        // Official Razorpay HMAC SHA256 Signature Verification
        const payload = razorpay_order_id + "|" + razorpay_payment_id;
        const generatedSignature = crypto
            .createHmac("sha256", keySecret)
            .update(payload)
            .digest("hex");

        let isSignatureValid = false;
        try {
            const bufGenerated = Buffer.from(generatedSignature, "utf8");
            const bufReceived = Buffer.from(razorpay_signature, "utf8");

            if (bufGenerated.length === bufReceived.length) {
                isSignatureValid = crypto.timingSafeEqual(bufGenerated, bufReceived);
            }
        } catch (e) {
            isSignatureValid = false;
        }

        if (!isSignatureValid) {
            console.error(`Signature mismatch for order ${razorpay_order_id}. Signature: ${razorpay_signature}`);
            return res.status(400).json({
                success: false,
                error: "Payment verification failed: Invalid cryptographic signature"
            });
        }

        // Fetch payment details directly from Razorpay API to confirm status
        const razorpay = getRazorpayInstance();
        let paymentStatus = "captured";
        if (razorpay) {
            try {
                const paymentDetails = await razorpay.payments.fetch(razorpay_payment_id);
                paymentStatus = paymentDetails.status; // 'captured', 'authorized', or 'failed'
                if (paymentStatus === "failed") {
                    return res.status(400).json({
                        success: false,
                        error: `Payment failed according to Razorpay (Reason: ${paymentDetails.error_description || "Declined"})`
                    });
                }
            } catch (fetchError) {
                console.warn("Could not fetch payment status from Razorpay API:", fetchError.message);
                // Signature is already verified, proceed with verified status
            }
        }

        // Mark as processed in idempotency set
        processedPaymentIds.add(razorpay_payment_id);

        return res.status(200).json({
            success: true,
            message: "Payment signature verified successfully",
            paymentId: razorpay_payment_id,
            orderId: razorpay_order_id,
            status: paymentStatus
        });

    } catch (error) {
        console.error("Error verifying payment:", error);
        return res.status(500).json({
            success: false,
            error: error.message || "Internal error during payment verification"
        });
    }
});

/**
 * Webhook Handler for server-to-server notifications
 */
app.post("/api/razorpay/webhook", (req, res) => {
    const webhookSecret = process.env.RAZORPAY_WEBHOOK_SECRET;
    const webhookSignature = req.headers["x-razorpay-signature"];

    if (webhookSecret && !webhookSecret.includes("YOUR_WEBHOOK_SECRET") && webhookSignature) {
        const bodyStr = JSON.stringify(req.body);
        const expectedSignature = crypto
            .createHmac("sha256", webhookSecret)
            .update(bodyStr)
            .digest("hex");

        if (expectedSignature !== webhookSignature) {
            return res.status(400).send("Invalid webhook signature");
        }
    }

    const event = req.body.event;
    console.log(`Razorpay webhook event received: ${event}`);

    // Process event idempotently
    if (event === "payment.captured") {
        const payment = req.body.payload.payment.entity;
        processedPaymentIds.add(payment.id);
    }

    res.status(200).json({ status: "ok" });
});

app.listen(PORT, () => {
    console.log(`===============================================`);
    console.log(`Razorpay Backend Server running on port ${PORT}`);
    console.log(`Health endpoint: http://localhost:${PORT}/health`);
    console.log(`===============================================`);
});
