package com.canteen.foodordering.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.canteen.foodordering.R;
import com.canteen.foodordering.models.Category;

import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

public class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder> {
    private List<Category> categories;
    private final OnCategoryClickListener listener;
    private int selectedPosition = 0;

    public interface OnCategoryClickListener {
        void onCategoryClick(Category category);
    }

    public CategoryAdapter(List<Category> categories, OnCategoryClickListener listener) {
        this.categories = categories;
        this.listener = listener;
    }
    
    public void updateCategories(List<Category> newCategories) {
        this.categories = newCategories;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CategoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_category_chip, parent, false);
        return new CategoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CategoryViewHolder holder, int position) {
        Category category = categories.get(position);
        holder.tvCategoryName.setText(category.getName());

        String imageUrl = category.getImageUrl();
        if (imageUrl != null && !imageUrl.isEmpty()) {
            Glide.with(holder.itemView.getContext())
                 .load(imageUrl)
                 .placeholder(R.drawable.ic_restaurant_menu)
                 .into(holder.ivCategoryIcon);
            holder.ivCategoryIcon.clearColorFilter();
        } else {
            int iconRes = R.drawable.ic_restaurant_menu;
            String name = category.getName() != null ? category.getName().toLowerCase() : "";
            if (name.contains("pizza")) {
                iconRes = R.drawable.ic_category_pizza;
            } else if (name.contains("burger")) {
                iconRes = R.drawable.ic_category_burger;
            } else if (name.contains("pasta")) {
                iconRes = R.drawable.ic_category_pasta;
            } else if (name.contains("coffee")) {
                iconRes = R.drawable.ic_category_coffee;
            } else if (name.contains("beverage") || name.contains("drink")) {
                iconRes = R.drawable.ic_category_beverages;
            } else if (name.contains("snack")) {
                iconRes = R.drawable.ic_category_snacks;
            } else if (name.contains("dessert")) {
                iconRes = R.drawable.ic_category_desserts;
            } else if (name.contains("all")) {
                iconRes = R.drawable.ic_category_all;
            }
            holder.ivCategoryIcon.setImageResource(iconRes);
        }

        MaterialCardView cardView = (MaterialCardView) holder.itemView;
        if (position == selectedPosition) {
            cardView.setStrokeColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.primary));
            cardView.setStrokeWidth(4);
            holder.tvCategoryName.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.primary));
            if (imageUrl == null || imageUrl.isEmpty()) {
                holder.ivCategoryIcon.setColorFilter(ContextCompat.getColor(holder.itemView.getContext(), R.color.primary));
            }
        } else {
            cardView.setStrokeColor(ContextCompat.getColor(holder.itemView.getContext(), android.R.color.transparent));
            cardView.setStrokeWidth(0);
            holder.tvCategoryName.setTextColor(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_secondary));
            if (imageUrl == null || imageUrl.isEmpty()) {
                holder.ivCategoryIcon.setColorFilter(ContextCompat.getColor(holder.itemView.getContext(), R.color.text_secondary));
            }
        }

        holder.itemView.setOnClickListener(v -> {
            int previousPosition = selectedPosition;
            selectedPosition = holder.getAdapterPosition();
            notifyItemChanged(previousPosition);
            notifyItemChanged(selectedPosition);
            if (listener != null) {
                listener.onCategoryClick(category);
            }
        });
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    static class CategoryViewHolder extends RecyclerView.ViewHolder {
        TextView tvCategoryName;
        android.widget.ImageView ivCategoryIcon;

        public CategoryViewHolder(@NonNull View itemView) {
            super(itemView);
            tvCategoryName = itemView.findViewById(R.id.tvCategoryName);
            ivCategoryIcon = itemView.findViewById(R.id.ivCategoryIcon);
        }
    }
}
