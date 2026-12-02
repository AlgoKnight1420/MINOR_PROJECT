package com.canteen.foodordering.admin;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.canteen.foodordering.adapters.AdminCategoryAdapter;
import com.canteen.foodordering.databinding.ActivityAdminCategoriesBinding;
import com.canteen.foodordering.viewmodels.CategoryViewModel;

public class AdminCategoriesActivity extends AppCompatActivity {
    private ActivityAdminCategoriesBinding binding;
    private CategoryViewModel categoryViewModel;
    private AdminCategoryAdapter adapter;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityAdminCategoriesBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        categoryViewModel = new ViewModelProvider(this).get(CategoryViewModel.class);

        binding.toolbar.setNavigationOnClickListener(v -> finish());

        adapter = new AdminCategoryAdapter(category -> {
            categoryViewModel.deleteCategory(category.getId());
            Toast.makeText(this, "Category deleted", Toast.LENGTH_SHORT).show();
        });
        binding.rvCategories.setAdapter(adapter);

        binding.progressBar.setVisibility(View.VISIBLE);
        categoryViewModel.getCategoriesLiveData().observe(this, categories -> {
            binding.progressBar.setVisibility(View.GONE);
            adapter.setCategories(categories);
        });

        binding.btnAddCategory.setOnClickListener(v -> {
            String name = binding.etCategoryName.getText().toString().trim();
            String imageUrl = binding.etCategoryImageUrl.getText().toString().trim();
            if (name.isEmpty()) {
                binding.etCategoryName.setError("Name is required");
                return;
            }
            categoryViewModel.addCategory(name, imageUrl);
            binding.etCategoryName.setText("");
            binding.etCategoryImageUrl.setText("");
            Toast.makeText(this, "Category added", Toast.LENGTH_SHORT).show();
        });

        binding.btnSeedCategories.setOnClickListener(v -> {
            String[][] defaults = {
                {"Breakfast", "https://images.unsplash.com/photo-1533089860892-a7c6f0a88666?w=400&q=80"},
                {"Lunch", "https://images.unsplash.com/photo-1546069901-ba9599a7e63c?w=400&q=80"},
                {"Dinner", "https://images.unsplash.com/photo-1555939594-58d7cb561ad1?w=400&q=80"},
                {"Burgers", "https://images.unsplash.com/photo-1568901346375-23c9450c58cd?w=400&q=80"},
                {"Pizza", "https://images.unsplash.com/photo-1513104890138-7c749659a591?w=400&q=80"},
                {"Sandwiches", "https://images.unsplash.com/photo-1528735602780-2552fd46c7af?w=400&q=80"},
                {"Snacks", "https://images.unsplash.com/photo-1599490659213-e2b9527bd087?w=400&q=80"},
                {"Pasta", "https://images.unsplash.com/photo-1473093295043-cdd812d0e601?w=400&q=80"},
                {"Desserts", "https://images.unsplash.com/photo-1551024601-bec78aea704b?w=400&q=80"},
                {"Beverages", "https://images.unsplash.com/photo-1544145945-f90425340c7e?w=400&q=80"},
                {"Drinks & Shakes", "https://images.unsplash.com/photo-1572490122747-3968b75bb827?w=400&q=80"},
                {"Indian Street Food", "https://images.unsplash.com/photo-1601050690597-df0568f70950?w=400&q=80"}
            };
            for (String[] cat : defaults) {
                categoryViewModel.addCategory(cat[0], cat[1]);
            }
            Toast.makeText(this, "12 Default categories added!", Toast.LENGTH_SHORT).show();
        });
    }
}
