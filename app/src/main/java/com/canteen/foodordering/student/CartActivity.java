package com.canteen.foodordering.student;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.canteen.foodordering.adapters.CartAdapter;
import com.canteen.foodordering.databinding.ActivityCartBinding;
import com.canteen.foodordering.models.CartItem;
import com.canteen.foodordering.models.Order;
import com.canteen.foodordering.models.User;
import com.canteen.foodordering.viewmodels.AuthViewModel;
import com.canteen.foodordering.viewmodels.CartViewModel;
import com.canteen.foodordering.viewmodels.OrderViewModel;

import java.util.ArrayList;
import java.util.Collections;

public class CartActivity extends AppCompatActivity implements CartAdapter.OnCartItemChangeListener {

    private ActivityCartBinding binding;
    private CartViewModel cartViewModel;
    private AuthViewModel authViewModel;
    private CartAdapter cartAdapter;

    private User currentUserProfile;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityCartBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        cartViewModel  = new ViewModelProvider(this).get(CartViewModel.class);
        authViewModel  = new ViewModelProvider(this).get(AuthViewModel.class);

        // Set up RecyclerView
        cartAdapter = new CartAdapter(this);
        binding.rvCartItems.setLayoutManager(new LinearLayoutManager(this));
        binding.rvCartItems.setAdapter(cartAdapter);

        // Fetch user profile
        if (authViewModel.getCurrentUser() != null) {
            authViewModel.fetchUserProfile(authViewModel.getCurrentUser().getUid());
        }
        authViewModel.getUserProfileLiveData().observe(this, user -> {
            if (user != null) {
                currentUserProfile = user;
            }
        });

        // Start listening to Firebase pendingCart
        cartViewModel.listenToPendingCart();
        observePendingCart();

        binding.btnBack.setOnClickListener(v -> finish());
        binding.btnProceedCheckout.setVisibility(View.VISIBLE);
        binding.btnProceedCheckout.setOnClickListener(v -> {
            java.util.List<CartItem> items = cartAdapter.getCartItems();
            if (items == null || items.isEmpty()) {
                Toast.makeText(this, "Your cart is empty", Toast.LENGTH_SHORT).show();
                return;
            }
            com.canteen.foodordering.utils.CartManager.getInstance().clearCart();
            for (CartItem item : items) {
                com.canteen.foodordering.utils.CartManager.getInstance().addCartItem(item);
            }
            startActivity(new android.content.Intent(CartActivity.this, CheckoutActivity.class));
        });
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Observe Firebase pendingCart
    // ─────────────────────────────────────────────────────────────────────────

    private void observePendingCart() {
        cartViewModel.getPendingCartLiveData().observe(this, items -> {
            if (items != null && !items.isEmpty()) {
                cartAdapter.setCartItems(items);
                binding.layoutEmptyCart.setVisibility(View.GONE);
                binding.cardCheckoutSummary.setVisibility(View.VISIBLE);
                updateBillSummary(items);
            } else {
                cartAdapter.setCartItems(new ArrayList<>());
                binding.layoutEmptyCart.setVisibility(View.VISIBLE);
                binding.cardCheckoutSummary.setVisibility(View.GONE);
            }
        });
    }

    private void updateBillSummary(java.util.List<CartItem> items) {
        double subtotal = 0;
        for (CartItem item : items) {
            subtotal += item.getTotalPrice();
        }
        double tax   = Math.round(subtotal * 0.05 * 100.0) / 100.0;
        double total = Math.round((subtotal + tax) * 100.0) / 100.0;

        binding.tvSubtotal.setText(String.format("₹%.2f", subtotal));
        binding.tvTax.setText(String.format("₹%.2f", tax));
        binding.tvTotalAmount.setText(String.format("₹%.2f", total));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // CartAdapter.OnCartItemChangeListener callbacks
    // ─────────────────────────────────────────────────────────────────────────

    @Override
    public void onQuantityChanged(String cartItemId, int newQuantity) {
        // Update quantity of THIS item only in Firebase
        cartViewModel.updatePendingCartItemQuantity(cartItemId, newQuantity);
    }

    @Override
    public void onItemRemoved(String cartItemId) {
        // Remove THIS item only from Firebase pendingCart
        cartViewModel.removePendingCartItem(cartItemId);
    }
}
