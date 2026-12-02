package com.canteen.foodordering.student;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.bumptech.glide.Glide;
import com.canteen.foodordering.R;
import com.canteen.foodordering.adapters.ReviewAdapter;
import com.canteen.foodordering.databinding.ActivityProductDetailBinding;
import com.canteen.foodordering.models.CartItem;
import com.canteen.foodordering.models.FoodItem;
import com.canteen.foodordering.models.Review;
import com.canteen.foodordering.repositories.ReviewRepository;
import com.canteen.foodordering.viewmodels.AuthViewModel;
import com.canteen.foodordering.viewmodels.CartViewModel;
import com.canteen.foodordering.viewmodels.FoodViewModel;
import com.google.firebase.auth.FirebaseUser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class ProductDetailActivity extends AppCompatActivity {
    private ActivityProductDetailBinding binding;
    private FoodViewModel foodViewModel;
    private CartViewModel cartViewModel;
    private AuthViewModel authViewModel;
    private ReviewRepository reviewRepository;
    private ReviewAdapter reviewAdapter;

    private FoodItem foodItem;
    private int quantity = 1;
    private double sizeExtraPrice = 0.0;
    private String selectedSize = "Regular";
    private double extraCheesePrice = 0.0;
    private double extraMushroomPrice = 0.0;
    private boolean isFavorite = false;
    private List<String> userFavoriteIds = new ArrayList<>();

    private int selectedStarRating = 0;
    private String currentUserName = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityProductDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        foodViewModel = new ViewModelProvider(this).get(FoodViewModel.class);
        cartViewModel = new ViewModelProvider(this).get(CartViewModel.class);
        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        reviewRepository = new ReviewRepository();

        if (getIntent().hasExtra("FOOD_ITEM")) {
            foodItem = (FoodItem) getIntent().getSerializableExtra("FOOD_ITEM");
        }

        if (foodItem == null) {
            Toast.makeText(this, "Item details unavailable", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        setupViews();
        setupListeners();
        observeFavorites();
        setupReviewSystem();
    }

    private void setupViews() {
        binding.tvDetailName.setText(foodItem.getName());
        binding.tvDetailDescription.setText(foodItem.getDescription());
        binding.tvBasePrice.setText(String.format("₹%.2f", foodItem.getPrice()));

        // Display genuine rating or "No reviews yet"
        updateHeaderRating(foodItem.getRating(), foodItem.getReviewCount());

        if (foodItem.getImageUrl() != null && !foodItem.getImageUrl().isEmpty()) {
            Glide.with(this)
                    .load(foodItem.getImageUrl())
                    .placeholder(R.drawable.ic_food_placeholder)
                    .error(R.drawable.ic_food_placeholder)
                    .into(binding.ivDetailHeroImage);
        } else {
            binding.ivDetailHeroImage.setImageResource(R.drawable.ic_food_placeholder);
        }

        updateCalculatedPrice();
    }

    private void setupListeners() {
        binding.btnBack.setOnClickListener(v -> finish());

        binding.rgSize.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbSizeMedium) {
                selectedSize = "Medium";
                sizeExtraPrice = 40.0;
            } else if (checkedId == R.id.rbSizeLarge) {
                selectedSize = "Large";
                sizeExtraPrice = 80.0;
            } else {
                selectedSize = "Regular";
                sizeExtraPrice = 0.0;
            }
            updateCalculatedPrice();
        });

        binding.cbExtraCheese.setOnCheckedChangeListener((buttonView, isChecked) -> {
            extraCheesePrice = isChecked ? 20.0 : 0.0;
            updateCalculatedPrice();
        });

        binding.cbExtraMushroom.setOnCheckedChangeListener((buttonView, isChecked) -> {
            extraMushroomPrice = isChecked ? 20.0 : 0.0;
            updateCalculatedPrice();
        });

        binding.btnDecreaseQty.setOnClickListener(v -> {
            if (quantity > 1) {
                quantity--;
                binding.tvQuantity.setText(String.valueOf(quantity));
                updateCalculatedPrice();
            }
        });

        binding.btnIncreaseQty.setOnClickListener(v -> {
            quantity++;
            binding.tvQuantity.setText(String.valueOf(quantity));
            updateCalculatedPrice();
        });

        binding.btnAddToCart.setOnClickListener(v -> handleAddToCart());

        binding.btnFavorite.setOnClickListener(v -> toggleFavorite());
    }

    private void observeFavorites() {
        com.canteen.foodordering.utils.FavoritesManager favManager =
                com.canteen.foodordering.utils.FavoritesManager.getInstance(this);

        favManager.getFavoritesLiveData().observe(this, favs -> {
            isFavorite = favs.contains(foodItem.getId());
            updateFavoriteIcon();
        });

        authViewModel.getUserProfileLiveData().observe(this, user -> {
            if (user != null) {
                favManager.syncWithFirebaseUser(user.getUid(), user.getFavoriteIds());
                if (user.getName() != null && !user.getName().trim().isEmpty()) {
                    currentUserName = user.getName().trim();
                }
            }
        });

        if (authViewModel.getCurrentUser() != null) {
            authViewModel.fetchUserProfile(authViewModel.getCurrentUser().getUid());
        }
    }

    private void toggleFavorite() {
        boolean isNowFav = com.canteen.foodordering.utils.FavoritesManager.getInstance(this)
                .toggleFavorite(foodItem.getId());
        foodViewModel.toggleFavorite(foodItem.getId(), !isNowFav);
        isFavorite = isNowFav;
        updateFavoriteIcon();
        Toast.makeText(this, isFavorite ? "Added to Favorites!" : "Removed from Favorites", Toast.LENGTH_SHORT).show();
    }

    private void updateFavoriteIcon() {
        if (isFavorite) {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_filled);
        } else {
            binding.btnFavorite.setImageResource(R.drawable.ic_favorite_border);
        }
    }

    private void updateCalculatedPrice() {
        double unitPrice = foodItem.getPrice() + sizeExtraPrice + extraCheesePrice + extraMushroomPrice;
        double totalPrice = unitPrice * quantity;
        binding.tvTotalPrice.setText(String.format("₹%.2f", totalPrice));
    }

    private void handleAddToCart() {
        double unitPrice = foodItem.getPrice() + sizeExtraPrice + extraCheesePrice + extraMushroomPrice;
        
        StringBuilder customizations = new StringBuilder(selectedSize);
        if (extraCheesePrice > 0) customizations.append(", Extra Cheese");
        if (extraMushroomPrice > 0) customizations.append(", Extra Mushroom");

        String customizedName = foodItem.getName() + " (" + customizations.toString() + ")";

        String foodId = (foodItem.getId() != null && !foodItem.getId().isEmpty())
                ? foodItem.getId() : foodItem.getName();

        CartItem cartItem = new CartItem(
                foodId,
                customizedName,
                unitPrice,
                quantity,
                foodItem.getImageUrl()
        );

        cartViewModel.addPendingCartItem(cartItem);
        Toast.makeText(this, foodItem.getName() + " added to cart successfully! 🛒", Toast.LENGTH_SHORT).show();
        finish();
    }

    // ==========================================
    // RATING & REVIEW SYSTEM IMPLEMENTATION
    // ==========================================

    private void setupReviewSystem() {
        // Setup RecyclerView for actual customer reviews
        reviewAdapter = new ReviewAdapter();
        binding.rvCustomerReviews.setLayoutManager(new LinearLayoutManager(this));
        binding.rvCustomerReviews.setAdapter(reviewAdapter);

        // Setup interactive 1 to 5 star rating selection
        setupStarRatingPicker();

        // Setup Submit button listener
        binding.btnSubmitReview.setOnClickListener(v -> handleSubmitReview());

        // Check user eligibility based on auth and order history
        checkUserReviewEligibility();

        // Listen for live customer reviews from Firestore
        listenToProductReviews();
    }

    private void setupStarRatingPicker() {
        binding.btnStar1.setOnClickListener(v -> setStarRating(1));
        binding.btnStar2.setOnClickListener(v -> setStarRating(2));
        binding.btnStar3.setOnClickListener(v -> setStarRating(3));
        binding.btnStar4.setOnClickListener(v -> setStarRating(4));
        binding.btnStar5.setOnClickListener(v -> setStarRating(5));
        setStarRating(0);
    }

    private void setStarRating(int rating) {
        selectedStarRating = rating;

        binding.btnStar1.setImageResource(rating >= 1 ? R.drawable.ic_star : R.drawable.ic_star_border);
        binding.btnStar2.setImageResource(rating >= 2 ? R.drawable.ic_star : R.drawable.ic_star_border);
        binding.btnStar3.setImageResource(rating >= 3 ? R.drawable.ic_star : R.drawable.ic_star_border);
        binding.btnStar4.setImageResource(rating >= 4 ? R.drawable.ic_star : R.drawable.ic_star_border);
        binding.btnStar5.setImageResource(rating >= 5 ? R.drawable.ic_star : R.drawable.ic_star_border);

        switch (rating) {
            case 1:
                binding.tvRatingSelectedLabel.setText("1 Star - Needs Improvement");
                break;
            case 2:
                binding.tvRatingSelectedLabel.setText("2 Stars - Fair");
                break;
            case 3:
                binding.tvRatingSelectedLabel.setText("3 Stars - Good");
                break;
            case 4:
                binding.tvRatingSelectedLabel.setText("4 Stars - Very Good");
                break;
            case 5:
                binding.tvRatingSelectedLabel.setText("5 Stars - Excellent");
                break;
            default:
                binding.tvRatingSelectedLabel.setText("Tap a star to rate");
                break;
        }
    }

    /**
     * Checks if the user is authenticated, has ordered this food item,
     * and has not already submitted a review (to prevent duplicate reviews).
     */
    private void checkUserReviewEligibility() {
        FirebaseUser currentUser = authViewModel.getCurrentUser();

        if (currentUser == null) {
            binding.layoutReviewForm.setVisibility(View.GONE);
            binding.tvReviewStatusMessage.setVisibility(View.VISIBLE);
            binding.tvReviewStatusMessage.setText("Please log in to rate and review this food item.");
            return;
        }

        reviewRepository.checkReviewEligibility(currentUser.getUid(), foodItem.getId(),
                new ReviewRepository.EligibilityCallback() {
                    @Override
                    public void onEligibilityChecked(boolean hasOrdered, boolean alreadyReviewed, Review existingReview) {
                        if (alreadyReviewed) {
                            binding.layoutReviewForm.setVisibility(View.GONE);
                            binding.tvReviewStatusMessage.setVisibility(View.VISIBLE);
                            binding.tvReviewStatusMessage.setText("✓ You have already reviewed this item. Thank you for your feedback!");
                        } else if (!hasOrdered) {
                            binding.layoutReviewForm.setVisibility(View.GONE);
                            binding.tvReviewStatusMessage.setVisibility(View.VISIBLE);
                            binding.tvReviewStatusMessage.setText("Only customers who have ordered this item can leave a review.");
                        } else {
                            binding.layoutReviewForm.setVisibility(View.VISIBLE);
                            binding.tvReviewStatusMessage.setVisibility(View.GONE);
                        }
                    }

                    @Override
                    public void onError(String errorMessage) {
                        // In case of network check failure, keep form visible to allow submission attempt
                        binding.layoutReviewForm.setVisibility(View.VISIBLE);
                        binding.tvReviewStatusMessage.setVisibility(View.GONE);
                    }
                });
    }

    /**
     * Submits customer rating and review with strict validation.
     */
    private void handleSubmitReview() {
        FirebaseUser currentUser = authViewModel.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this, "Please log in to submit a review", Toast.LENGTH_SHORT).show();
            return;
        }

        if (selectedStarRating < 1 || selectedStarRating > 5) {
            Toast.makeText(this, "Please select a star rating (1 to 5 stars)", Toast.LENGTH_SHORT).show();
            return;
        }

        String feedback = binding.etReviewFeedback.getText().toString().trim();
        if (feedback.isEmpty()) {
            binding.etReviewFeedback.setError("Please write your feedback before submitting");
            binding.etReviewFeedback.requestFocus();
            return;
        }

        if (feedback.length() < 3) {
            binding.etReviewFeedback.setError("Feedback must be at least 3 characters long");
            binding.etReviewFeedback.requestFocus();
            return;
        }

        binding.btnSubmitReview.setEnabled(false);
        binding.btnSubmitReview.setText("Submitting...");

        String reviewerName = !currentUserName.isEmpty() ? currentUserName :
                (currentUser.getDisplayName() != null && !currentUser.getDisplayName().isEmpty() ?
                        currentUser.getDisplayName() : "Customer");

        Review review = new Review(
                null,
                foodItem.getId(),
                foodItem.getName(),
                currentUser.getUid(),
                reviewerName,
                selectedStarRating,
                feedback,
                System.currentTimeMillis()
        );

        reviewRepository.submitReview(review, new ReviewRepository.SubmitCallback() {
            @Override
            public void onSuccess(double newAverageRating, int newReviewCount) {
                binding.btnSubmitReview.setEnabled(true);
                binding.btnSubmitReview.setText("Submit Review");
                binding.etReviewFeedback.setText("");
                setStarRating(0);

                Toast.makeText(ProductDetailActivity.this, "Review submitted successfully! ⭐", Toast.LENGTH_LONG).show();

                // Update food item local reference
                foodItem.setRating(newAverageRating);
                foodItem.setReviewCount(newReviewCount);
                updateHeaderRating(newAverageRating, newReviewCount);

                // Recheck eligibility to lock the form and prevent duplicate reviews
                checkUserReviewEligibility();
            }

            @Override
            public void onError(String errorMessage) {
                binding.btnSubmitReview.setEnabled(true);
                binding.btnSubmitReview.setText("Submit Review");
                Toast.makeText(ProductDetailActivity.this, errorMessage, Toast.LENGTH_LONG).show();
            }
        });
    }

    /**
     * Real-time listener for customer reviews.
     * Computes the dynamic average star rating and total count based only on submitted reviews.
     */
    private void listenToProductReviews() {
        reviewRepository.listenToReviews(foodItem.getId(), new ReviewRepository.ReviewsCallback() {
            @Override
            public void onReviewsLoaded(List<Review> reviews, double averageRating, int totalReviews) {
                // Update local food item instance
                foodItem.setRating(averageRating);
                foodItem.setReviewCount(totalReviews);

                // Update Header
                updateHeaderRating(averageRating, totalReviews);

                // Update Reviews List section
                if (totalReviews == 0) {
                    binding.tvReviewsSummaryBadge.setText("No reviews yet");
                    binding.tvNoReviewsYet.setVisibility(View.VISIBLE);
                    binding.tvNoReviewsYet.setText("No reviews yet. Be the first to review this dish!");
                    binding.rvCustomerReviews.setVisibility(View.GONE);
                } else {
                    binding.tvReviewsSummaryBadge.setText(String.format(Locale.getDefault(),
                            "★ %.1f (%d %s)", averageRating, totalReviews, totalReviews == 1 ? "review" : "reviews"));
                    binding.tvNoReviewsYet.setVisibility(View.GONE);
                    binding.rvCustomerReviews.setVisibility(View.VISIBLE);
                    reviewAdapter.setReviewList(reviews);
                }
            }

            @Override
            public void onError(String errorMessage) {
                // Display non-intrusive fallback if needed
            }
        });
    }

    /**
     * Updates the top header star rating and review count.
     * If no reviews exist, displays "No reviews yet" with no fake stars.
     */
    private void updateHeaderRating(double rating, int reviewCount) {
        if (reviewCount > 0 && rating > 0) {
            binding.ivDetailStar.setVisibility(View.VISIBLE);
            binding.tvDetailRating.setText(String.format(Locale.getDefault(), "%.1f", rating));
            binding.tvDetailReviews.setVisibility(View.VISIBLE);
            binding.tvDetailReviews.setText(String.format(Locale.getDefault(),
                    "(%d %s)", reviewCount, reviewCount == 1 ? "Review" : "Reviews"));
        } else {
            binding.ivDetailStar.setVisibility(View.GONE);
            binding.tvDetailRating.setText("No reviews yet");
            binding.tvDetailReviews.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (reviewRepository != null) {
            reviewRepository.detachListener();
        }
    }
}
