package com.canteen.foodordering.utils;

public class Constants {
    // Firestore Collections
    public static final String COLLECTION_USERS = "users";
    public static final String COLLECTION_FOOD = "food_items";
    public static final String COLLECTION_ORDERS = "orders";
    public static final String COLLECTION_COUPONS = "coupons";
    public static final String COLLECTION_PENDING_CART = "pendingCart";
    public static final String COLLECTION_REVIEWS = "reviews";
    public static final String COLLECTION_CATEGORIES = "categories";

    // User Roles
    public static final String ROLE_STUDENT = "student";
    public static final String ROLE_ADMIN = "admin";

    // Order Statuses
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_PREPARING = "PREPARING";
    public static final String STATUS_READY = "READY";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_CANCELLED = "CANCELLED";

    // Payment Statuses
    public static final String PAYMENT_PENDING = "PENDING";
    public static final String PAYMENT_PAID = "PAID";
    public static final String PAYMENT_FAILED = "FAILED";

    // Razorpay Backend Base URL (Defaults to 10.0.2.2:5000 for local Android emulator, or localhost/LAN)
    public static final String RAZORPAY_BACKEND_URL = "http://10.0.2.2:5000";

    // Food Categories
    public static final String[] CATEGORIES = {"All", "Pizza", "Burger", "Pasta", "Coffee", "Beverages", "Snacks", "Desserts", "Meals"};
}
