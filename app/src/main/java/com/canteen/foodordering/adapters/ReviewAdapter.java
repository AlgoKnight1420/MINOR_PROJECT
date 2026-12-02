package com.canteen.foodordering.adapters;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.canteen.foodordering.R;
import com.canteen.foodordering.databinding.ItemFoodReviewBinding;
import com.canteen.foodordering.models.Review;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class ReviewAdapter extends RecyclerView.Adapter<ReviewAdapter.ReviewViewHolder> {
    private List<Review> reviewList = new ArrayList<>();

    public void setReviewList(List<Review> list) {
        this.reviewList = list != null ? list : new ArrayList<>();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ReviewViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemFoodReviewBinding binding = ItemFoodReviewBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ReviewViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ReviewViewHolder holder, int position) {
        Review review = reviewList.get(position);
        holder.bind(review);
    }

    @Override
    public int getItemCount() {
        return reviewList.size();
    }

    static class ReviewViewHolder extends RecyclerView.ViewHolder {
        private final ItemFoodReviewBinding binding;

        public ReviewViewHolder(@NonNull ItemFoodReviewBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        public void bind(Review review) {
            String name = (review.getUserName() != null && !review.getUserName().trim().isEmpty())
                    ? review.getUserName() : "Verified Customer";
            binding.tvReviewerName.setText(name);

            if (review.getTimestamp() > 0) {
                String formattedDate = DateFormat.format("dd MMM yyyy", new Date(review.getTimestamp())).toString();
                binding.tvReviewDate.setText(formattedDate);
            } else {
                binding.tvReviewDate.setText("Recently");
            }

            double rating = review.getRating();
            binding.tvReviewRatingNumber.setText(String.format(Locale.getDefault(), "%.1f", rating));

            setStarIcon(binding.ivReviewStar1, rating >= 1.0);
            setStarIcon(binding.ivReviewStar2, rating >= 2.0);
            setStarIcon(binding.ivReviewStar3, rating >= 3.0);
            setStarIcon(binding.ivReviewStar4, rating >= 4.0);
            setStarIcon(binding.ivReviewStar5, rating >= 5.0);

            binding.tvReviewFeedback.setText(review.getFeedback() != null ? review.getFeedback() : "");
        }

        private void setStarIcon(ImageView iv, boolean filled) {
            iv.setImageResource(filled ? R.drawable.ic_star : R.drawable.ic_star_border);
        }
    }
}
