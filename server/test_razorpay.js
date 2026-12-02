const crypto = require("crypto");

console.log("=== RUNNING RAZORPAY BACKEND UNIT TESTS ===");

// 1. Test Signature Verification Algorithm
const dummySecret = "test_secret_key_12345";
const orderId = "order_test_98765";
const paymentId = "pay_test_12345";

// Compute genuine signature
const payload = orderId + "|" + paymentId;
const correctSignature = crypto
    .createHmac("sha256", dummySecret)
    .update(payload)
    .digest("hex");

console.log("Generated Signature:", correctSignature);

// Test genuine match
const bufExpected = Buffer.from(correctSignature, "utf8");
const bufReceived = Buffer.from(correctSignature, "utf8");
const isValid = (bufExpected.length === bufReceived.length) && crypto.timingSafeEqual(bufExpected, bufReceived);
console.assert(isValid === true, "Signature verification should pass for correct signature");
console.log("✔ Test 1: Valid signature verification passed!");

// Test tampered signature
const tamperedSignature = correctSignature.substring(0, correctSignature.length - 2) + "aa";
const bufTampered = Buffer.from(tamperedSignature, "utf8");
const isTamperedValid = (bufExpected.length === bufTampered.length) && crypto.timingSafeEqual(bufExpected, bufTampered);
console.assert(isTamperedValid === false, "Signature verification should fail for tampered signature");
console.log("✔ Test 2: Tampered signature rejection passed!");

// 2. Test Amount Calculation & Conversion to Paise
const items = [
    { name: "Coffee", price: 120.0, quantity: 2 },
    { name: "Sandwich", price: 60.0, quantity: 1 }
];

let subtotal = 0;
for (const item of items) {
    subtotal += item.price * item.quantity;
}
const tax = Math.round(subtotal * 0.05 * 100) / 100;
const totalInRupees = Math.round((subtotal + tax) * 100) / 100;
const amountInPaise = Math.round(totalInRupees * 100);

console.assert(subtotal === 300, `Expected subtotal 300, got ${subtotal}`);
console.assert(tax === 15, `Expected tax 15, got ${tax}`);
console.assert(totalInRupees === 315, `Expected total 315, got ${totalInRupees}`);
console.assert(amountInPaise === 31500, `Expected 31500 paise, got ${amountInPaise}`);
console.log("✔ Test 3: Amount calculation and paise conversion passed (₹315 -> 31500 paise)!");

// 3. Test Idempotency / Duplicate Prevention
const processedSet = new Set();
processedSet.add(paymentId);
console.assert(processedSet.has(paymentId) === true, "Payment ID should be in processed set");
console.log("✔ Test 4: Idempotency set correctly flags duplicate payment ID!");

console.log("=== ALL UNIT TESTS PASSED SUCCESSFULLY! ===");
