package com.canteen.foodordering.models;

import java.io.Serializable;
import java.util.UUID;

public class CartItem implements Serializable {
    private String cartItemId; // unique per cart row (UUID)
    private String userId;     // owner — used to filter the top-level pendingCart collection
    private String foodId;
    private String foodName;
    private double price;
    private int quantity;
    private String imageUrl;
    private long timestamp;

    public CartItem() {
        this.cartItemId = UUID.randomUUID().toString();
        this.timestamp = System.currentTimeMillis();
    }

    public CartItem(String foodId, String foodName, double price, int quantity, String imageUrl) {
        this.cartItemId = UUID.randomUUID().toString();
        this.foodId = foodId;
        this.foodName = foodName;
        this.price = price;
        this.quantity = quantity;
        this.imageUrl = imageUrl;
        this.timestamp = System.currentTimeMillis();
    }

    public String getCartItemId() {
        return cartItemId;
    }

    public void setCartItemId(String cartItemId) {
        this.cartItemId = cartItemId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getFoodId() {
        return foodId;
    }

    public void setFoodId(String foodId) {
        this.foodId = foodId;
    }

    public String getFoodName() {
        return foodName;
    }

    public void setFoodName(String foodName) {
        this.foodName = foodName;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }

    public double getTotalPrice() {
        return price * quantity;
    }

    public org.json.JSONObject toJson() {
        org.json.JSONObject obj = new org.json.JSONObject();
        try {
            obj.put("cartItemId", cartItemId);
            obj.put("userId", userId);
            obj.put("foodId", foodId);
            obj.put("foodName", foodName);
            obj.put("price", price);
            obj.put("quantity", quantity);
            obj.put("imageUrl", imageUrl);
            obj.put("timestamp", timestamp);
        } catch (org.json.JSONException ignored) {}
        return obj;
    }

    public static CartItem fromJson(org.json.JSONObject obj) {
        CartItem item = new CartItem();
        if (obj == null) return item;
        item.setCartItemId(obj.optString("cartItemId", java.util.UUID.randomUUID().toString()));
        item.setUserId(obj.optString("userId", ""));
        item.setFoodId(obj.optString("foodId", ""));
        item.setFoodName(obj.optString("foodName", ""));
        item.setPrice(obj.optDouble("price", 0.0));
        item.setQuantity(obj.optInt("quantity", 1));
        item.setImageUrl(obj.optString("imageUrl", ""));
        item.setTimestamp(obj.optLong("timestamp", System.currentTimeMillis()));
        return item;
    }
}
