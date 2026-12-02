package com.canteen.foodordering.student;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.canteen.foodordering.adapters.CategoryAdapter;
import com.canteen.foodordering.adapters.PromoBannerAdapter;
import com.canteen.foodordering.adapters.StudentFoodAdapter;
import com.canteen.foodordering.databinding.FragmentStudentHomeBinding;
import com.canteen.foodordering.models.CartItem;
import com.canteen.foodordering.models.Category;
import com.canteen.foodordering.models.FoodItem;
import com.canteen.foodordering.models.PromoBanner;
import com.canteen.foodordering.utils.Constants;
import com.canteen.foodordering.viewmodels.AuthViewModel;
import com.canteen.foodordering.viewmodels.CartViewModel;
import com.canteen.foodordering.viewmodels.FoodViewModel;
import com.canteen.foodordering.viewmodels.CategoryViewModel;

import java.util.ArrayList;
import java.util.List;

public class StudentHomeFragment extends Fragment implements StudentFoodAdapter.OnFoodItemClickListener {
    private FragmentStudentHomeBinding binding;
    private FoodViewModel foodViewModel;
    private CartViewModel cartViewModel;
    private AuthViewModel authViewModel;
    private CategoryViewModel categoryViewModel;
    private StudentFoodAdapter foodAdapter;
    private CategoryAdapter categoryAdapter;
    private PromoBannerAdapter promoBannerAdapter;

    private List<FoodItem> allFoodItems = new ArrayList<>();
    private List<String> userFavoriteIds = new ArrayList<>();
    private String selectedCategory = "All";
    private String searchQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentStudentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        foodViewModel = new ViewModelProvider(requireActivity()).get(FoodViewModel.class);
        cartViewModel = new ViewModelProvider(requireActivity()).get(CartViewModel.class);
        authViewModel = new ViewModelProvider(requireActivity()).get(AuthViewModel.class);
        categoryViewModel = new ViewModelProvider(requireActivity()).get(CategoryViewModel.class);

        setupPromoBanners();
        setupCategoriesRecyclerView();
        setupFoodRecyclerView();
        setupSearch();
        observeViewModels();

        binding.fabFavorites.setOnClickListener(v -> {
            getParentFragmentManager().beginTransaction()
                    .replace(com.canteen.foodordering.R.id.fragmentContainer, new StudentFavoritesFragment())
                    .addToBackStack(null)
                    .commit();
        });
    }

    @Override
    public void onResume() {
        super.onResume();
        if (authViewModel != null && authViewModel.getCurrentUser() != null) {
            authViewModel.fetchUserProfile(authViewModel.getCurrentUser().getUid());
        }
        if (getContext() != null) {
            userFavoriteIds = new ArrayList<>(com.canteen.foodordering.utils.FavoritesManager.getInstance(requireContext()).getFavoriteIds());
            filterAndDisplayItems();
        }
    }

    private void setupPromoBanners() {
        List<PromoBanner> banners = new ArrayList<>();
        banners.add(new PromoBanner("20% OFF Morning Brews", "Special discount on all cold coffee & lattes", "BREW20", ""));
        banners.add(new PromoBanner("Combo Meal Offer", "Buy any Sandwich & Get Iced Tea at ₹49", "MEALCOMBO", ""));
        banners.add(new PromoBanner("Fresh Artisanal Bakery", "Freshly baked croissants & cookies daily", "FRESHBAKE", ""));

        promoBannerAdapter = new PromoBannerAdapter(banners);
        binding.rvPromoBanners.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        binding.rvPromoBanners.setAdapter(promoBannerAdapter);
    }

    private void setupCategoriesRecyclerView() {
        binding.rvCategories.setLayoutManager(new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false));
        
        List<Category> defaultCategories = new ArrayList<>();
        defaultCategories.add(new Category("0", "All", true, ""));
        defaultCategories.add(new Category("1", "Breakfast", false, "https://images.unsplash.com/photo-1533089860892-a7c6f0a88666?w=400&q=80"));
        defaultCategories.add(new Category("2", "Lunch", false, "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=400&q=80"));
        defaultCategories.add(new Category("3", "Dinner", false, "https://images.unsplash.com/photo-1555939594-58d7cb561ad1?w=400&q=80"));
        defaultCategories.add(new Category("4", "Burgers", false, "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=400&q=80"));
        defaultCategories.add(new Category("5", "Pizza", false, "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=400&q=80"));
        defaultCategories.add(new Category("6", "Sandwiches", false, "https://images.unsplash.com/photo-1528735602780-2552fd46c7af?w=400&q=80"));
        defaultCategories.add(new Category("7", "Snacks", false, "https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=400&q=80"));
        defaultCategories.add(new Category("8", "Pasta", false, "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?w=400&q=80"));
        defaultCategories.add(new Category("9", "Desserts", false, "https://images.unsplash.com/photo-1551024601-bec78aea704b?w=400&q=80"));
        defaultCategories.add(new Category("10", "Beverages", false, "https://images.unsplash.com/photo-1544145945-f90425340c7e?w=400&q=80"));
        defaultCategories.add(new Category("11", "Drinks & Shakes", false, "https://images.unsplash.com/photo-1572490122747-3968b75bb827?w=400&q=80"));
        defaultCategories.add(new Category("12", "Indian Street Food", false, "https://images.unsplash.com/photo-1601050690597-df0568f70950?w=400&q=80"));

        categoryAdapter = new CategoryAdapter(defaultCategories, category -> {
            selectedCategory = category.getName();
            filterAndDisplayItems();
        });
        binding.rvCategories.setAdapter(categoryAdapter);
        
        // Optionally update with Firebase data if available
        categoryViewModel.getCategoriesLiveData().observe(getViewLifecycleOwner(), categories -> {
            if (categories != null && categories.size() > 1) { // More than just 'All'
                if (!categories.isEmpty() && selectedCategory.equals("All")) {
                    for (int i = 0; i < categories.size(); i++) {
                        categories.get(i).setSelected(categories.get(i).getName().equals(selectedCategory));
                    }
                }
                categoryAdapter.updateCategories(categories);
            }
        });
    }

    private void setupFoodRecyclerView() {
        foodAdapter = new StudentFoodAdapter(this);
        binding.rvFoodItems.setLayoutManager(new GridLayoutManager(requireContext(), 2));
        binding.rvFoodItems.setAdapter(foodAdapter);
    }

    private void setupSearch() {
        binding.etSearchFood.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s.toString().trim().toLowerCase();
                filterAndDisplayItems();
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });
    }

    private void observeViewModels() {
        binding.progressBar.setVisibility(View.VISIBLE);

        com.canteen.foodordering.utils.FavoritesManager favoritesManager =
                com.canteen.foodordering.utils.FavoritesManager.getInstance(requireContext());

        favoritesManager.getFavoritesLiveData().observe(getViewLifecycleOwner(), favs -> {
            userFavoriteIds = new ArrayList<>(favs);
            filterAndDisplayItems();
        });

        authViewModel.getUserProfileLiveData().observe(getViewLifecycleOwner(), user -> {
            if (user != null) {
                binding.tvStudentHeaderName.setText(user.getName() != null ? user.getName() : "FIRST BITE");
                favoritesManager.syncWithFirebaseUser(user.getUid(), user.getFavoriteIds());
            }
        });

        if (authViewModel.getCurrentUser() != null) {
            authViewModel.fetchUserProfile(authViewModel.getCurrentUser().getUid());
        }

        foodViewModel.getFoodItemsLiveData().observe(getViewLifecycleOwner(), items -> {
            binding.progressBar.setVisibility(View.GONE);
            allFoodItems = items != null ? items : new ArrayList<>();
            filterAndDisplayItems();
        });
    }

    private void filterAndDisplayItems() {
        List<FoodItem> filtered = new ArrayList<>();
        String target = selectedCategory != null ? selectedCategory.trim().toLowerCase() : "all";

        for (FoodItem item : allFoodItems) {
            if (!item.isAvailable()) continue;

            String cat = item.getCategory() != null ? item.getCategory().toLowerCase() : "";
            String name = item.getName() != null ? item.getName().toLowerCase() : "";
            String desc = item.getDescription() != null ? item.getDescription().toLowerCase() : "";

            boolean matchesCategory = "all".equals(target) ||
                    cat.equals(target) ||
                    cat.contains(target) ||
                    name.contains(target) ||
                    (target.equals("beverages") && (cat.contains("drink") || name.contains("drink") || name.contains("shake") || name.contains("tea") || name.contains("juice"))) ||
                    (target.equals("coffee") && (cat.contains("brew") || name.contains("latte") || name.contains("cappuccino") || name.contains("espresso") || name.contains("coffee"))) ||
                    (target.equals("snacks") && (cat.contains("bakery") || name.contains("sandwich") || name.contains("cookie") || name.contains("croissant") || name.contains("fries") || name.contains("snack"))) ||
                    (target.equals("desserts") && (cat.contains("sweet") || name.contains("cake") || name.contains("pastry") || name.contains("ice cream") || name.contains("dessert")));

            boolean matchesSearch = searchQuery.isEmpty() ||
                    name.contains(searchQuery) ||
                    desc.contains(searchQuery);

            if (matchesCategory && matchesSearch) {
                item.setFavorite(userFavoriteIds.contains(item.getId()));
                filtered.add(item);
            }
        }

        foodAdapter.setFoodList(filtered);
        binding.layoutEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onItemClick(FoodItem foodItem) {
        if (foodItem != null && getContext() != null) {
            android.content.Intent intent = new android.content.Intent(requireContext(), ProductDetailActivity.class);
            intent.putExtra("FOOD_ITEM", foodItem);
            startActivity(intent);
        }
    }

    @Override
    public void onAddToCartClick(FoodItem foodItem) {
        if (foodItem == null) return;
        String foodId = (foodItem.getId() != null && !foodItem.getId().isEmpty())
                ? foodItem.getId() : foodItem.getName();
        CartItem cartItem = new CartItem(
                foodId,
                foodItem.getName(),
                foodItem.getPrice(),
                1,
                foodItem.getImageUrl()
        );
        cartViewModel.addPendingCartItem(cartItem);
        Toast.makeText(requireContext(), foodItem.getName() + " added to cart successfully! 🛒", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onFavoriteClick(FoodItem foodItem) {
        if (foodItem == null || foodItem.getId() == null) return;
        boolean isNowFav = com.canteen.foodordering.utils.FavoritesManager.getInstance(requireContext())
                .toggleFavorite(foodItem.getId());
        foodViewModel.toggleFavorite(foodItem.getId(), !isNowFav);
        if (isNowFav) {
            Toast.makeText(requireContext(), "Added to Favorites! ❤️", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(requireContext(), "Removed from Favorites", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
