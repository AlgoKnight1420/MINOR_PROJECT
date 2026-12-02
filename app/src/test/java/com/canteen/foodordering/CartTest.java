package com.canteen.foodordering;

import com.canteen.foodordering.models.CartItem;

import org.json.JSONObject;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

public class CartTest {

    @Test
    public void testAddToCart_AppendDistinctItems() {
        List<CartItem> cart = new ArrayList<>();

        // 1. Add Burger
        CartItem burger = new CartItem("food_burger", "Crispy Burger", 80.0, 1, "burger.jpg");
        cart.add(burger);

        assertEquals(1, cart.size());
        assertEquals("Crispy Burger", cart.get(0).getFoodName());
        assertEquals(80.0, cart.get(0).getTotalPrice(), 0.001);

        // 2. Add Cold Drink without removing Burger
        CartItem drink = new CartItem("food_drink", "Cold Coffee", 50.0, 1, "coffee.jpg");
        cart.add(drink);

        assertEquals(2, cart.size());
        assertEquals("Crispy Burger", cart.get(0).getFoodName());
        assertEquals("Cold Coffee", cart.get(1).getFoodName());
    }

    @Test
    public void testAddToCart_IncreaseQuantityForSameItem() {
        List<CartItem> cart = new ArrayList<>();

        // Add Burger
        CartItem burger1 = new CartItem("food_burger", "Crispy Burger", 80.0, 1, "burger.jpg");
        cart.add(burger1);

        // Add Cold Drink
        CartItem drink = new CartItem("food_drink", "Cold Coffee", 50.0, 1, "coffee.jpg");
        cart.add(drink);

        // Add Burger again -> should find existing and increase quantity
        CartItem existingBurger = null;
        for (CartItem item : cart) {
            if ("food_burger".equals(item.getFoodId())) {
                existingBurger = item;
                break;
            }
        }
        assertNotNull(existingBurger);
        existingBurger.setQuantity(existingBurger.getQuantity() + 1);

        assertEquals(2, cart.size());
        assertEquals(2, existingBurger.getQuantity());
        assertEquals(160.0, existingBurger.getTotalPrice(), 0.001);

        // Calculate subtotal
        double subtotal = 0;
        int totalItems = 0;
        for (CartItem item : cart) {
            subtotal += item.getTotalPrice();
            totalItems += item.getQuantity();
        }

        assertEquals(3, totalItems);
        assertEquals(210.0, subtotal, 0.001); // 160 + 50
    }

    @Test
    public void testCartItem_JsonSerialization() {
        CartItem original = new CartItem("food_123", "Cheese Pizza", 150.0, 2, "pizza.jpg");
        JSONObject json = original.toJson();

        CartItem restored = CartItem.fromJson(json);

        assertEquals(original.getCartItemId(), restored.getCartItemId());
        assertEquals(original.getFoodId(), restored.getFoodId());
        assertEquals(original.getFoodName(), restored.getFoodName());
        assertEquals(original.getPrice(), restored.getPrice(), 0.001);
        assertEquals(original.getQuantity(), restored.getQuantity());
        assertEquals(original.getImageUrl(), restored.getImageUrl());
        assertEquals(300.0, restored.getTotalPrice(), 0.001);
    }
}
