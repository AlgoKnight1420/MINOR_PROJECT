package com.canteen.foodordering.repositories;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.canteen.foodordering.models.CartItem;
import com.canteen.foodordering.utils.CartManager;
import com.canteen.foodordering.utils.Constants;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Manages the persistent, unified shopping cart across the entire app.
 *
 * Single source of truth with:
 * 1. Immediate in-memory reactive state (pendingCartLiveData).
 * 2. Instant local persistence via SharedPreferences (first_bite_cart).
 * 3. Background synchronization with Firebase Firestore (users/{uid}/pendingCart).
 * 4. Full preservation across Menu, Search, Categories, Favourites, and Cart screens.
 */
public class CartRepository {

    private static final String PREF_NAME = "first_bite_cart";
    private static final String KEY_PREFIX = "cart_items_";
    private static volatile CartRepository instance;

    private final Context context;
    private final SharedPreferences prefs;
    private final FirebaseFirestore db;
    private final FirebaseAuth auth;

    private final MutableLiveData<List<CartItem>> pendingCartLiveData;
    private final MutableLiveData<String> cartMessageLiveData;

    private ListenerRegistration cartListener;
    private String currentListenerUid = null;

    public CartRepository() {
        this(null);
    }

    public CartRepository(Context context) {
        this.context = context != null ? context.getApplicationContext() : null;
        this.prefs = this.context != null ? this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE) : null;
        this.db = FirebaseFirestore.getInstance();
        this.auth = FirebaseAuth.getInstance();

        this.pendingCartLiveData = new MutableLiveData<>(new ArrayList<>());
        this.cartMessageLiveData = new MutableLiveData<>();

        // Load persisted cart immediately on repository creation
        List<CartItem> localItems = loadLocalCart();
        pendingCartLiveData.setValue(localItems);

        // Keep in-memory CartManager in sync
        CartManager.getInstance().clearCart();
        for (CartItem it : localItems) {
            CartManager.getInstance().addCartItem(it);
        }
    }

    public static CartRepository getInstance(Context context) {
        if (instance == null) {
            synchronized (CartRepository.class) {
                if (instance == null) {
                    instance = new CartRepository(context);
                }
            }
        }
        return instance;
    }

    // ── Local Persistence (SharedPreferences) ─────────────────────────────────

    private String getStorageKey() {
        FirebaseUser user = auth.getCurrentUser();
        return KEY_PREFIX + ((user != null && user.getUid() != null) ? user.getUid() : "guest");
    }

    private synchronized void saveLocalCart(List<CartItem> items) {
        if (prefs == null) return;
        try {
            JSONArray array = new JSONArray();
            if (items != null) {
                for (CartItem item : items) {
                    if (item != null) {
                        array.put(item.toJson());
                    }
                }
            }
            prefs.edit().putString(getStorageKey(), array.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    private synchronized List<CartItem> loadLocalCart() {
        List<CartItem> result = new ArrayList<>();
        if (prefs == null) return result;
        try {
            String json = prefs.getString(getStorageKey(), null);
            if (json != null && !json.trim().isEmpty()) {
                JSONArray array = new JSONArray(json);
                for (int i = 0; i < array.length(); i++) {
                    JSONObject obj = array.optJSONObject(i);
                    if (obj != null) {
                        result.add(CartItem.fromJson(obj));
                    }
                }
            }
        } catch (JSONException ignored) {
        }
        return result;
    }

    // ── LiveData accessors ────────────────────────────────────────────────────

    public LiveData<List<CartItem>> getPendingCartLiveData() {
        return pendingCartLiveData;
    }

    public LiveData<String> getCartMessageLiveData() {
        return cartMessageLiveData;
    }

    // ── Real-time listener ────────────────────────────────────────────────────

    /**
     * Attaches a Firestore snapshot listener so the cart list updates in real time.
     * Safe to call multiple times.
     */
    public synchronized void listenToPendingCart() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null || user.getUid() == null) {
            // Unauthenticated/guest mode: ensure local cart is loaded and posted
            List<CartItem> localItems = loadLocalCart();
            pendingCartLiveData.setValue(localItems);
            return;
        }

        String uid = user.getUid();
        if (cartListener != null && uid.equals(currentListenerUid)) {
            return; // Already listening for this user
        }

        if (cartListener != null) {
            cartListener.remove();
            cartListener = null;
        }

        currentListenerUid = uid;

        cartListener = db.collection(Constants.COLLECTION_USERS)
                .document(uid)
                .collection(Constants.COLLECTION_PENDING_CART)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        cartMessageLiveData.setValue("Cart offline mode active");
                        return;
                    }
                    if (value != null) {
                        List<CartItem> remoteItems = new ArrayList<>();
                        for (QueryDocumentSnapshot doc : value) {
                            CartItem item = doc.toObject(CartItem.class);
                            if (item != null) {
                                item.setCartItemId(doc.getId());
                                remoteItems.add(item);
                            }
                        }
                        remoteItems.sort((a, b) -> Long.compare(a.getTimestamp(), b.getTimestamp()));

                        if (remoteItems.isEmpty()) {
                            // If remote is empty, check if we have local items to push to Firestore
                            List<CartItem> localItems = loadLocalCart();
                            if (!localItems.isEmpty()) {
                                for (CartItem localItem : localItems) {
                                    localItem.setUserId(uid);
                                    db.collection(Constants.COLLECTION_USERS)
                                            .document(uid)
                                            .collection(Constants.COLLECTION_PENDING_CART)
                                            .document(localItem.getCartItemId())
                                            .set(localItem);
                                }
                                return;
                            }
                        }

                        // Update in-memory state and local persistence
                        pendingCartLiveData.setValue(remoteItems);
                        saveLocalCart(remoteItems);

                        // Keep in-memory CartManager in sync
                        CartManager.getInstance().clearCart();
                        for (CartItem it : remoteItems) {
                            CartManager.getInstance().addCartItem(it);
                        }
                    }
                });
    }

    // ── Write operations ──────────────────────────────────────────────────────

    /**
     * Adds an item to the cart:
     * - Appends distinct products without replacing existing ones.
     * - If the same product already exists, increments its quantity.
     * - Updates LiveData, local storage, and CartManager immediately.
     * - Syncs to Firestore in background if logged in.
     */
    public synchronized void addPendingCartItem(CartItem cartItem) {
        if (cartItem == null) return;

        // Ensure valid foodId fallback
        if (cartItem.getFoodId() == null || cartItem.getFoodId().isEmpty()) {
            cartItem.setFoodId(cartItem.getFoodName());
        }

        FirebaseUser user = auth.getCurrentUser();
        if (user != null) {
            cartItem.setUserId(user.getUid());
        }

        List<CartItem> currentList = pendingCartLiveData.getValue();
        if (currentList == null) {
            currentList = new ArrayList<>(loadLocalCart());
        } else {
            currentList = new ArrayList<>(currentList);
        }

        // Check if item already exists in the cart (by foodId or foodName)
        CartItem existingItem = null;
        for (CartItem item : currentList) {
            boolean sameId = item.getFoodId() != null && item.getFoodId().equals(cartItem.getFoodId());
            boolean sameName = item.getFoodName() != null && item.getFoodName().equalsIgnoreCase(cartItem.getFoodName());
            if (sameId || sameName) {
                existingItem = item;
                break;
            }
        }

        if (existingItem != null) {
            // Same product added again: increase quantity
            int newQuantity = existingItem.getQuantity() + cartItem.getQuantity();
            existingItem.setQuantity(newQuantity);

            // Immediate local and LiveData update
            pendingCartLiveData.setValue(currentList);
            saveLocalCart(currentList);
            CartManager.getInstance().updateQuantity(existingItem.getCartItemId(), newQuantity);

            if (user != null && existingItem.getCartItemId() != null) {
                db.collection(Constants.COLLECTION_USERS)
                        .document(user.getUid())
                        .collection(Constants.COLLECTION_PENDING_CART)
                        .document(existingItem.getCartItemId())
                        .update("quantity", newQuantity)
                        .addOnSuccessListener(aVoid -> cartMessageLiveData.setValue("CART_ITEM_UPDATED"))
                        .addOnFailureListener(e -> cartMessageLiveData.setValue("Failed to update: " + e.getMessage()));
            }
        } else {
            // New distinct product: append to existing cart without removing previous items
            currentList.add(cartItem);

            // Immediate local and LiveData update
            pendingCartLiveData.setValue(currentList);
            saveLocalCart(currentList);
            CartManager.getInstance().addCartItem(cartItem);

            if (user != null && user.getUid() != null) {
                db.collection(Constants.COLLECTION_USERS)
                        .document(user.getUid())
                        .collection(Constants.COLLECTION_PENDING_CART)
                        .document(cartItem.getCartItemId())
                        .set(cartItem)
                        .addOnSuccessListener(aVoid -> cartMessageLiveData.setValue("CART_ITEM_ADDED"))
                        .addOnFailureListener(e -> cartMessageLiveData.setValue("Failed to save: " + e.getMessage()));
            }
        }
    }

    /**
     * Removes ONLY the specific cart item by its unique cartItemId.
     */
    public synchronized void removePendingCartItem(String cartItemId) {
        if (cartItemId == null) return;

        List<CartItem> currentList = pendingCartLiveData.getValue();
        if (currentList == null) {
            currentList = new ArrayList<>(loadLocalCart());
        }
        List<CartItem> updated = new ArrayList<>(currentList);
        updated.removeIf(item -> cartItemId.equals(item.getCartItemId()));

        pendingCartLiveData.setValue(updated);
        saveLocalCart(updated);
        CartManager.getInstance().removeItem(cartItemId);

        FirebaseUser user = auth.getCurrentUser();
        if (user != null && user.getUid() != null) {
            db.collection(Constants.COLLECTION_USERS)
                    .document(user.getUid())
                    .collection(Constants.COLLECTION_PENDING_CART)
                    .document(cartItemId)
                    .delete()
                    .addOnFailureListener(e ->
                            cartMessageLiveData.setValue("Failed to remove item: " + e.getMessage()));
        }
    }

    /**
     * Updates the quantity of a specific cart item.
     * If quantity <= 0, the item is deleted instead.
     */
    public synchronized void updatePendingCartItemQuantity(String cartItemId, int newQuantity) {
        if (cartItemId == null) return;

        if (newQuantity <= 0) {
            removePendingCartItem(cartItemId);
            return;
        }

        List<CartItem> currentList = pendingCartLiveData.getValue();
        if (currentList == null) {
            currentList = new ArrayList<>(loadLocalCart());
        }
        List<CartItem> updated = new ArrayList<>(currentList);
        for (CartItem item : updated) {
            if (cartItemId.equals(item.getCartItemId())) {
                item.setQuantity(newQuantity);
                break;
            }
        }

        pendingCartLiveData.setValue(updated);
        saveLocalCart(updated);
        CartManager.getInstance().updateQuantity(cartItemId, newQuantity);

        FirebaseUser user = auth.getCurrentUser();
        if (user != null && user.getUid() != null) {
            db.collection(Constants.COLLECTION_USERS)
                    .document(user.getUid())
                    .collection(Constants.COLLECTION_PENDING_CART)
                    .document(cartItemId)
                    .update("quantity", newQuantity)
                    .addOnFailureListener(e ->
                            cartMessageLiveData.setValue("Failed to update quantity: " + e.getMessage()));
        }
    }

    /**
     * Clears all items from the cart (local storage, in-memory LiveData, and Firestore).
     */
    public synchronized void clearCart() {
        pendingCartLiveData.setValue(new ArrayList<>());
        saveLocalCart(new ArrayList<>());
        CartManager.getInstance().clearCart();

        FirebaseUser user = auth.getCurrentUser();
        if (user != null && user.getUid() != null) {
            db.collection(Constants.COLLECTION_USERS)
                    .document(user.getUid())
                    .collection(Constants.COLLECTION_PENDING_CART)
                    .get()
                    .addOnSuccessListener(queryDocumentSnapshots -> {
                        for (QueryDocumentSnapshot doc : queryDocumentSnapshots) {
                            doc.getReference().delete();
                        }
                    })
                    .addOnFailureListener(e ->
                            cartMessageLiveData.setValue("Failed to clear remote cart: " + e.getMessage()));
        }
    }

    // ── Cleanup ───────────────────────────────────────────────────────────────

    public synchronized void detachListener() {
        if (cartListener != null) {
            cartListener.remove();
            cartListener = null;
            currentListenerUid = null;
        }
    }
}

