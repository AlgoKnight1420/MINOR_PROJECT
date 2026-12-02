package com.canteen.foodordering.student;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.canteen.foodordering.R;
import com.canteen.foodordering.databinding.ActivityCheckoutBinding;
import com.canteen.foodordering.models.CartItem;
import com.canteen.foodordering.models.Order;
import com.canteen.foodordering.models.User;
import com.canteen.foodordering.utils.Constants;
import com.canteen.foodordering.utils.RazorpayPaymentService;
import com.canteen.foodordering.viewmodels.AuthViewModel;
import com.canteen.foodordering.viewmodels.CartViewModel;
import com.canteen.foodordering.viewmodels.OrderViewModel;
import com.razorpay.Checkout;
import com.razorpay.PaymentData;
import com.razorpay.PaymentResultWithDataListener;

import org.json.JSONObject;

import android.widget.TextView;
import androidx.core.content.ContextCompat;
import com.canteen.foodordering.models.Coupon;
import com.canteen.foodordering.repositories.CouponRepository;

import java.util.List;

public class CheckoutActivity extends AppCompatActivity implements PaymentResultWithDataListener {
    private static final String TAG = "CheckoutActivity";

    private ActivityCheckoutBinding binding;
    private AuthViewModel authViewModel;
    private CartViewModel cartViewModel;
    private OrderViewModel orderViewModel;
    private RazorpayPaymentService razorpayPaymentService;
    private CouponRepository couponRepository;

    private User currentUserProfile;
    private Order pendingOrder;

    private Coupon appliedCoupon = null;
    private double currentDiscountAmount = 0.0;
    private double currentSubtotal = 0.0;
    private double currentTax = 0.0;
    private double currentFinalTotal = 0.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCheckoutBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Preload Razorpay Standard Checkout SDK resources
        Checkout.preload(getApplicationContext());

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        cartViewModel = new ViewModelProvider(this).get(CartViewModel.class);
        orderViewModel = new ViewModelProvider(this).get(OrderViewModel.class);
        razorpayPaymentService = new RazorpayPaymentService();
        couponRepository = new CouponRepository();

        setupCouponListeners();
        observeData();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnConfirmOrder.setOnClickListener(v -> placeOrder());
    }

    private void setupCouponListeners() {
        binding.btnApplyCoupon.setOnClickListener(v -> applyCouponManual());
        binding.btnRemoveCoupon.setOnClickListener(v -> removeCoupon());
    }

    private void observeData() {
        authViewModel.getUserProfileLiveData().observe(this, user -> {
            if (user != null) {
                currentUserProfile = user;
                binding.tvCustomerName.setText("Name: " + (user.getName() != null ? user.getName() : "Student"));
                binding.tvCustomerPhone.setText("Phone: " + (user.getPhone() != null ? user.getPhone() : "N/A"));
            }
        });

        if (authViewModel.getCurrentUser() != null) {
            authViewModel.fetchUserProfile(authViewModel.getCurrentUser().getUid());
        }

        currentSubtotal = cartViewModel.getSubtotal();
        updateBillAndOffers(currentSubtotal);

        cartViewModel.getCartLiveData().observe(this, items -> {
            currentSubtotal = cartViewModel.getSubtotal();
            updateBillAndOffers(currentSubtotal);
        });

        orderViewModel.getOrderStatusMessageLiveData().observe(this, message -> {
            binding.progressBar.setVisibility(View.GONE);
            binding.btnConfirmOrder.setEnabled(true);
            if ("ORDER_PLACED_SUCCESS".equals(message)) {
                cartViewModel.clearCart();
                Toast.makeText(this, "Order Placed Successfully! 🎉", Toast.LENGTH_LONG).show();
                Intent intent = new Intent(CheckoutActivity.this, StudentMainActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                startActivity(intent);
                finish();
            } else if (message != null) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void updateBillAndOffers(double subtotal) {
        this.currentSubtotal = subtotal;

        if (appliedCoupon != null) {
            if (subtotal < appliedCoupon.getMinOrderAmount()) {
                String removedCode = appliedCoupon.getCode();
                appliedCoupon = null;
                currentDiscountAmount = 0.0;
                Toast.makeText(this, "Coupon " + removedCode + " removed: subtotal is below minimum requirement.", Toast.LENGTH_SHORT).show();
            } else {
                currentDiscountAmount = appliedCoupon.calculateDiscount(subtotal);
            }
        } else {
            currentDiscountAmount = 0.0;
        }

        double discountedSubtotal = Math.max(0, subtotal - currentDiscountAmount);
        currentTax = Math.round(discountedSubtotal * 0.05 * 100.0) / 100.0; // 5% GST
        currentFinalTotal = Math.round((discountedSubtotal + currentTax) * 100.0) / 100.0;

        binding.tvBillSubtotal.setText(String.format("₹%.2f", subtotal));

        if (currentDiscountAmount > 0 && appliedCoupon != null) {
            binding.layoutDiscountRow.setVisibility(View.VISIBLE);
            binding.tvBillDiscount.setText(String.format("- ₹%.2f", currentDiscountAmount));
            binding.tvBillDiscountLabel.setText(String.format("Coupon Discount (%s)", appliedCoupon.getCode()));

            binding.layoutAppliedCoupon.setVisibility(View.VISIBLE);
            binding.tvAppliedCouponCode.setText(String.format("'%s' Applied! 🎉", appliedCoupon.getCode()));
            binding.tvAppliedCouponDesc.setText(String.format("You saved ₹%.2f with %s", currentDiscountAmount, appliedCoupon.getTitle()));
        } else {
            binding.layoutDiscountRow.setVisibility(View.GONE);
            binding.layoutAppliedCoupon.setVisibility(View.GONE);
        }

        binding.tvBillTax.setText(String.format("₹%.2f", currentTax));
        binding.tvBillTotal.setText(String.format("₹%.2f", currentFinalTotal));
        binding.tvCheckoutTotal.setText(String.format("₹%.2f", currentFinalTotal));

        renderAvailableOffers(subtotal);
    }

    private void renderAvailableOffers(double subtotal) {
        binding.llAvailableOffers.removeAllViews();
        List<Coupon> offers = couponRepository.getSuggestedCoupons();

        for (Coupon coupon : offers) {
            View view = getLayoutInflater().inflate(R.layout.item_checkout_coupon, binding.llAvailableOffers, false);

            TextView tvCode = view.findViewById(R.id.tvOfferCode);
            TextView tvTitle = view.findViewById(R.id.tvOfferTitle);
            TextView tvDesc = view.findViewById(R.id.tvOfferDesc);
            TextView tvConditions = view.findViewById(R.id.tvOfferConditions);
            TextView tvEligibility = view.findViewById(R.id.tvOfferEligibility);
            com.google.android.material.button.MaterialButton btnApply = view.findViewById(R.id.btnApplyOffer);

            tvCode.setText(coupon.getCode());
            tvTitle.setText(coupon.getTitle());
            tvDesc.setText(coupon.getDescription());

            StringBuilder cond = new StringBuilder();
            cond.append(String.format("Min order: ₹%.0f", coupon.getMinOrderAmount()));
            if (coupon.getMaxDiscount() > 0) {
                cond.append(String.format(" • Max discount: ₹%.0f", coupon.getMaxDiscount()));
            }
            tvConditions.setText(cond.toString());

            boolean isApplied = appliedCoupon != null && coupon.getCode().equalsIgnoreCase(appliedCoupon.getCode());
            boolean isEligible = subtotal >= coupon.getMinOrderAmount();

            if (isApplied) {
                tvEligibility.setText("Offer currently applied! 🎉");
                tvEligibility.setTextColor(ContextCompat.getColor(this, R.color.success));
                btnApply.setText("APPLIED");
                btnApply.setEnabled(false);
            } else if (isEligible) {
                double savings = coupon.calculateDiscount(subtotal);
                tvEligibility.setText(String.format("Eligible! Save ₹%.2f on this order", savings));
                tvEligibility.setTextColor(ContextCompat.getColor(this, R.color.success));
                btnApply.setText("APPLY");
                btnApply.setEnabled(true);
                btnApply.setOnClickListener(v -> applyCoupon(coupon));
            } else {
                double diff = coupon.getMinOrderAmount() - subtotal;
                tvEligibility.setText(String.format("Add ₹%.2f more food items to unlock", diff));
                tvEligibility.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
                btnApply.setText("APPLY");
                btnApply.setEnabled(false);
            }

            binding.llAvailableOffers.addView(view);
        }
    }

    private void applyCouponManual() {
        String code = binding.etCouponCode.getText().toString().trim();
        if (code.isEmpty()) {
            Toast.makeText(this, "Please enter a coupon code", Toast.LENGTH_SHORT).show();
            return;
        }

        if (appliedCoupon != null && appliedCoupon.getCode().equalsIgnoreCase(code)) {
            Toast.makeText(this, "Coupon '" + code.toUpperCase() + "' is already applied!", Toast.LENGTH_SHORT).show();
            return;
        }

        binding.progressBar.setVisibility(View.VISIBLE);
        couponRepository.validateCoupon(code, currentSubtotal, new CouponRepository.CouponValidationCallback() {
            @Override
            public void onSuccess(Coupon coupon, double discountAmount, String message) {
                binding.progressBar.setVisibility(View.GONE);
                appliedCoupon = coupon;
                binding.etCouponCode.setText("");
                updateBillAndOffers(currentSubtotal);
                Toast.makeText(CheckoutActivity.this, message, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onError(String errorMessage) {
                binding.progressBar.setVisibility(View.GONE);
                Toast.makeText(CheckoutActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    private void applyCoupon(Coupon coupon) {
        if (coupon == null) return;
        if (appliedCoupon != null && coupon.getCode().equalsIgnoreCase(appliedCoupon.getCode())) {
            Toast.makeText(this, "Coupon '" + coupon.getCode() + "' is already applied!", Toast.LENGTH_SHORT).show();
            return;
        }
        if (currentSubtotal < coupon.getMinOrderAmount()) {
            double diff = coupon.getMinOrderAmount() - currentSubtotal;
            Toast.makeText(this, String.format("Minimum order of ₹%.0f required. Add ₹%.2f more.", coupon.getMinOrderAmount(), diff), Toast.LENGTH_SHORT).show();
            return;
        }

        appliedCoupon = coupon;
        updateBillAndOffers(currentSubtotal);
        Toast.makeText(this, "Coupon '" + coupon.getCode() + "' applied! 🎉", Toast.LENGTH_SHORT).show();
    }

    private void removeCoupon() {
        if (appliedCoupon != null) {
            String removed = appliedCoupon.getCode();
            appliedCoupon = null;
            currentDiscountAmount = 0.0;
            updateBillAndOffers(currentSubtotal);
            Toast.makeText(this, "Coupon '" + removed + "' removed", Toast.LENGTH_SHORT).show();
        }
    }

    private void placeOrder() {
        List<CartItem> cartItems = cartViewModel.getCartLiveData().getValue();
        if (cartItems == null || cartItems.isEmpty()) {
            Toast.makeText(this, "Your cart is empty!", Toast.LENGTH_SHORT).show();
            return;
        }

        String notes = binding.etPickupNotes.getText().toString().trim();
        String studentId = authViewModel.getCurrentUser() != null ? authViewModel.getCurrentUser().getUid() : "";
        String studentName = currentUserProfile != null ? currentUserProfile.getName() : "Student";
        String studentPhone = currentUserProfile != null ? currentUserProfile.getPhone() : "";

        // Check selected payment option
        boolean isCash = binding.rbCash.isChecked();

        String paymentMethod;
        if (isCash) {
            paymentMethod = "Cash at Counter";
        } else if (binding.rbUPI.isChecked()) {
            paymentMethod = "UPI / QR Code (Razorpay)";
        } else if (binding.rbCard.isChecked()) {
            paymentMethod = "Card Payment (Razorpay)";
        } else {
            paymentMethod = "Campus Wallet (Razorpay)";
        }

        Order order = new Order(
                null,
                studentId,
                studentName,
                studentPhone,
                cartItems,
                currentFinalTotal,
                currentSubtotal,
                currentTax,
                "PENDING",
                System.currentTimeMillis(),
                notes,
                paymentMethod
        );
        order.setCouponCode(appliedCoupon != null ? appliedCoupon.getCode() : "");
        order.setDiscountAmount(currentDiscountAmount);

        if (isCash) {
            // Cash at Counter flow: preserved completely as before
            order.setPaymentStatus("UNPAID");
            binding.progressBar.setVisibility(View.VISIBLE);
            binding.btnConfirmOrder.setEnabled(false);
            orderViewModel.placeOrder(order);
        } else {
            // Online flow: initiates Razorpay Standard Checkout via backend
            initiateRazorpayPayment(order, cartItems, studentId, studentName, studentPhone, notes);
        }
    }

    /**
     * Creates a server-side Razorpay order and opens Razorpay Standard Checkout.
     */
    private void initiateRazorpayPayment(Order order, List<CartItem> cartItems, String studentId,
                                         String studentName, String studentPhone, String notes) {
        binding.progressBar.setVisibility(View.VISIBLE);
        binding.btnConfirmOrder.setEnabled(false);
        this.pendingOrder = order;

        String couponCodeToSend = appliedCoupon != null ? appliedCoupon.getCode() : "";

        razorpayPaymentService.createOrder(cartItems, studentId, studentName, studentPhone, notes, couponCodeToSend,
                new RazorpayPaymentService.CreateOrderCallback() {
                    @Override
                    public void onOrderCreated(String orderId, long amountInPaise, String currency, String keyId) {
                        launchRazorpayCheckout(orderId, amountInPaise, currency, keyId, studentName, studentPhone);
                    }

                    @Override
                    public void onError(String errorMessage) {
                        binding.progressBar.setVisibility(View.GONE);
                        binding.btnConfirmOrder.setEnabled(true);
                        Toast.makeText(CheckoutActivity.this, errorMessage, Toast.LENGTH_LONG).show();
                    }
                });
    }

    /**
     * Opens the official Razorpay Checkout interface with the server-created order ID and public Key ID.
     */
    private void launchRazorpayCheckout(String orderId, long amountInPaise, String currency,
                                       String keyId, String studentName, String studentPhone) {
        Checkout checkout = new Checkout();
        checkout.setKeyID(keyId);
        checkout.setImage(R.drawable.ic_restaurant_menu);

        try {
            JSONObject options = new JSONObject();
            options.put("name", "FIRST BITE Cafe");
            options.put("description", "Food Order Payment");
            options.put("order_id", orderId);
            options.put("currency", currency);
            options.put("amount", amountInPaise);
            options.put("theme.color", "#6B4226"); // Matches app primary brown

            // Prefill customer details
            JSONObject prefill = new JSONObject();
            String email = (authViewModel.getCurrentUser() != null && authViewModel.getCurrentUser().getEmail() != null)
                    ? authViewModel.getCurrentUser().getEmail() : "customer@canteen.edu";
            prefill.put("email", email);
            prefill.put("contact", studentPhone != null && !studentPhone.isEmpty() ? studentPhone : "");
            options.put("prefill", prefill);

            // Enable retry if needed
            JSONObject retryObj = new JSONObject();
            retryObj.put("enabled", true);
            retryObj.put("max_count", 3);
            options.put("retry", retryObj);

            checkout.open(CheckoutActivity.this, options);

        } catch (Exception e) {
            binding.progressBar.setVisibility(View.GONE);
            binding.btnConfirmOrder.setEnabled(true);
            Log.e(TAG, "Error in opening Razorpay Checkout: ", e);
            Toast.makeText(this, "Failed to start payment: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Callback when Razorpay payment succeeds on client side.
     * CRITICAL SECURITY: Never treats frontend callback alone as proof of successful payment.
     * Forwards razorpay_order_id, razorpay_payment_id, and razorpay_signature to backend for HMAC SHA256 verification.
     */
    @Override
    public void onPaymentSuccess(String razorpayPaymentId, PaymentData paymentData) {
        if (paymentData == null) {
            Toast.makeText(this, "Payment data unavailable for verification", Toast.LENGTH_SHORT).show();
            binding.progressBar.setVisibility(View.GONE);
            binding.btnConfirmOrder.setEnabled(true);
            return;
        }

        String orderId = paymentData.getOrderId();
        String paymentId = paymentData.getPaymentId();
        String signature = paymentData.getSignature();

        // Send to backend for cryptographic signature verification
        razorpayPaymentService.verifyPayment(orderId, paymentId, signature,
                new RazorpayPaymentService.VerifyPaymentCallback() {
                    @Override
                    public void onVerified(String verifiedPaymentId, String verifiedOrderId) {
                        if (pendingOrder != null) {
                            pendingOrder.setPaymentStatus(Constants.PAYMENT_PAID);
                            pendingOrder.setRazorpayOrderId(verifiedOrderId);
                            pendingOrder.setRazorpayPaymentId(verifiedPaymentId);
                            pendingOrder.setRazorpaySignature(signature);

                            // Place verified paid order in Firestore and clear cart
                            orderViewModel.placeOrder(pendingOrder);
                        } else {
                            binding.progressBar.setVisibility(View.GONE);
                            binding.btnConfirmOrder.setEnabled(true);
                            Toast.makeText(CheckoutActivity.this, "Payment verified, but order session expired", Toast.LENGTH_SHORT).show();
                        }
                    }

                    @Override
                    public void onFailed(String reason) {
                        binding.progressBar.setVisibility(View.GONE);
                        binding.btnConfirmOrder.setEnabled(true);
                        Toast.makeText(CheckoutActivity.this, "Security check failed: " + reason + ". Order NOT placed.", Toast.LENGTH_LONG).show();
                    }
                });
    }

    /**
     * Callback when Razorpay payment fails or is cancelled by customer.
     */
    @Override
    public void onPaymentError(int code, String response, PaymentData paymentData) {
        binding.progressBar.setVisibility(View.GONE);
        binding.btnConfirmOrder.setEnabled(true);

        if (code == Checkout.PAYMENT_CANCELED) {
            Toast.makeText(this, "Payment was cancelled. Your cart items are preserved.", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "Payment failed: " + response + ". Please retry or choose Cash at Counter.", Toast.LENGTH_LONG).show();
        }
    }
}
