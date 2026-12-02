package com.canteen.foodordering.utils;

import android.os.Handler;
import android.os.Looper;

import com.canteen.foodordering.models.CartItem;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RazorpayPaymentService {
    private static final String TAG = "RazorpayPaymentService";
    private final ExecutorService executorService = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface CreateOrderCallback {
        void onOrderCreated(String orderId, long amountInPaise, String currency, String keyId);
        void onError(String errorMessage);
    }

    public interface VerifyPaymentCallback {
        void onVerified(String paymentId, String orderId);
        void onFailed(String reason);
    }

    /**
     * Request the backend server to create a Razorpay order.
     * Calculates the payable amount server-side from cart items and converts to paise.
     */
    public void createOrder(List<CartItem> cartItems, String studentId, String studentName,
                            String studentPhone, String notes, CreateOrderCallback callback) {
        createOrder(cartItems, studentId, studentName, studentPhone, notes, null, callback);
    }

    /**
     * Request the backend server to create a Razorpay order with coupon discount validation.
     */
    public void createOrder(List<CartItem> cartItems, String studentId, String studentName,
                            String studentPhone, String notes, String couponCode, CreateOrderCallback callback) {
        executorService.execute(() -> {
            try {
                URL url = new URL(Constants.RAZORPAY_BACKEND_URL + "/api/razorpay/create-order");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; utf-8");
                conn.setRequestProperty("Accept", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000); // 10 seconds
                conn.setReadTimeout(15000);

                JSONObject requestBody = new JSONObject();
                JSONArray itemsArray = new JSONArray();

                for (CartItem item : cartItems) {
                    JSONObject itemObj = new JSONObject();
                    itemObj.put("name", item.getFoodName());
                    itemObj.put("price", item.getPrice());
                    itemObj.put("quantity", item.getQuantity());
                    itemsArray.put(itemObj);
                }

                requestBody.put("items", itemsArray);
                requestBody.put("studentId", studentId != null ? studentId : "");
                requestBody.put("studentName", studentName != null ? studentName : "");
                requestBody.put("studentPhone", studentPhone != null ? studentPhone : "");
                requestBody.put("notes", notes != null ? notes : "");
                requestBody.put("couponCode", couponCode != null ? couponCode : "");

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }

                int responseCode = conn.getResponseCode();
                InputStream is = (responseCode >= 200 && responseCode < 300) ? conn.getInputStream() : conn.getErrorStream();

                String responseStr = readStream(is);
                JSONObject responseJson = new JSONObject(responseStr);

                if (responseCode >= 200 && responseCode < 300 && responseJson.optBoolean("success", false)) {
                    String orderId = responseJson.getString("orderId");
                    long amount = responseJson.getLong("amount");
                    String currency = responseJson.optString("currency", "INR");
                    String keyId = responseJson.optString("keyId", "");

                    mainHandler.post(() -> callback.onOrderCreated(orderId, amount, currency, keyId));
                } else {
                    String error = responseJson.optString("error", "Server failed to create Razorpay order (HTTP " + responseCode + ")");
                    mainHandler.post(() -> callback.onError(error));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError("Unable to connect to Razorpay payment server at "
                        + Constants.RAZORPAY_BACKEND_URL
                        + ". Please ensure the backend server is running.\nDetails: " + e.getMessage()));
            }
        });
    }

    /**
     * Request the backend server to cryptographically verify the Razorpay payment signature
     * using HMAC SHA256 before marking the order as paid.
     */
    public void verifyPayment(String razorpayOrderId, String razorpayPaymentId,
                              String razorpaySignature, VerifyPaymentCallback callback) {
        executorService.execute(() -> {
            try {
                URL url = new URL(Constants.RAZORPAY_BACKEND_URL + "/api/razorpay/verify-payment");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json; utf-8");
                conn.setRequestProperty("Accept", "application/json");
                conn.setDoOutput(true);
                conn.setConnectTimeout(10000);
                conn.setReadTimeout(15000);

                JSONObject requestBody = new JSONObject();
                requestBody.put("razorpay_order_id", razorpayOrderId);
                requestBody.put("razorpay_payment_id", razorpayPaymentId);
                requestBody.put("razorpay_signature", razorpaySignature);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = requestBody.toString().getBytes(StandardCharsets.UTF_8);
                    os.write(input, 0, input.length);
                }

                int responseCode = conn.getResponseCode();
                InputStream is = (responseCode >= 200 && responseCode < 300) ? conn.getInputStream() : conn.getErrorStream();

                String responseStr = readStream(is);
                JSONObject responseJson = new JSONObject(responseStr);

                if (responseCode >= 200 && responseCode < 300 && responseJson.optBoolean("success", false)) {
                    mainHandler.post(() -> callback.onVerified(razorpayPaymentId, razorpayOrderId));
                } else {
                    String error = responseJson.optString("error", "Payment verification failed on server");
                    mainHandler.post(() -> callback.onFailed(error));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onFailed("Server verification error: " + e.getMessage()));
            }
        });
    }

    private String readStream(InputStream is) throws Exception {
        if (is == null) return "{}";
        BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line);
        }
        reader.close();
        return sb.toString();
    }
}
