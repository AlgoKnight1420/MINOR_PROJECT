package com.canteen.foodordering.adapters;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.canteen.foodordering.R;
import com.canteen.foodordering.databinding.ItemAdminCategoryBinding;
import com.canteen.foodordering.models.Category;

import java.util.ArrayList;
import java.util.List;

public class AdminCategoryAdapter extends RecyclerView.Adapter<AdminCategoryAdapter.ViewHolder> {
    private List<Category> categories = new ArrayList<>();
    private final OnCategoryDeleteListener listener;

    public interface OnCategoryDeleteListener {
        void onDeleteClick(Category category);
    }

    public AdminCategoryAdapter(OnCategoryDeleteListener listener) {
        this.listener = listener;
    }

    public void setCategories(List<Category> categories) {
        this.categories = categories;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemAdminCategoryBinding binding = ItemAdminCategoryBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Category category = categories.get(position);
        holder.binding.tvCategoryName.setText(category.getName());
        
        String url = category.getImageUrl();
        if (url != null && !url.isEmpty()) {
            Glide.with(holder.itemView.getContext())
                 .load(url)
                 .placeholder(R.drawable.ic_restaurant_menu)
                 .into(holder.binding.ivAdminCategoryIcon);
        } else {
            holder.binding.ivAdminCategoryIcon.setImageResource(R.drawable.ic_restaurant_menu);
        }
        
        if ("0".equals(category.getId()) && "All".equals(category.getName())) {
            holder.binding.btnDelete.setVisibility(android.view.View.GONE);
        } else {
            holder.binding.btnDelete.setVisibility(android.view.View.VISIBLE);
            holder.binding.btnDelete.setOnClickListener(v -> listener.onDeleteClick(category));
        }
    }

    @Override
    public int getItemCount() {
        return categories != null ? categories.size() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ItemAdminCategoryBinding binding;

        ViewHolder(ItemAdminCategoryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
