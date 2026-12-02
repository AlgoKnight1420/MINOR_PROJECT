package com.canteen.foodordering.repositories;

import com.canteen.foodordering.models.CartItem;
import com.canteen.foodordering.models.Order;
import com.canteen.foodordering.models.Review;
import com.canteen.foodordering.utils.Constants;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class ReviewRepository {
    private final FirebaseFirestore db;
    private ListenerRegistration reviewsListener;

    public interface ReviewsCallback {
        void onReviewsLoaded(List<Review> reviews, double averageRating, int totalReviews);
        void onError(String errorMessage);
    }

    public interface EligibilityCallback {
        void onEligibilityChecked(boolean hasOrdered, boolean alreadyReviewed, Review existingReview);
        void onError(String errorMessage);
    }

    public interface SubmitCallback {
        void onSuccess(double newAverageRating, int newReviewCount);
        void onError(String errorMessage);
    }

    public ReviewRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    /**
     * Real-time listener for reviews of a specific food item.
     * Computes the dynamic average rating and review count from submitted reviews only.
     */
    public void listenToReviews(String foodId, ReviewsCallback callback) {
        if (foodId == null || foodId.isEmpty()) return;

        if (reviewsListener != null) {
            reviewsListener.remove();
        }

        reviewsListener = db.collection(Constants.COLLECTION_REVIEWS)
                .whereEqualTo("foodId", foodId)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        if (callback != null) {
                            callback.onError("Error loading reviews: " + error.getMessage());
                        }
                        return;
                    }

                    if (value != null) {
                        List<Review> reviews = new ArrayList<>();
                        double totalRating = 0.0;

                        for (QueryDocumentSnapshot doc : value) {
                            Review review = doc.toObject(Review.class);
                            if (review != null) {
                                review.setReviewId(doc.getId());
                                reviews.add(review);
                                totalRating += review.getRating();
                            }
                        }

                        // Sort by newest first
                        reviews.sort((r1, r2) -> Long.compare(r2.getTimestamp(), r1.getTimestamp()));

                        int count = reviews.size();
                        double avg = count > 0 ? Math.round((totalRating / count) * 10.0) / 10.0 : 0.0;

                        if (callback != null) {
                            callback.onReviewsLoaded(reviews, avg, count);
                        }
                    }
                });
    }

    /**
     * Checks if an authenticated user is eligible to submit a review:
     * 1. Must have ordered this food item (if order history is available).
     * 2. Must not have already reviewed this food item (prevents duplicate reviews).
     */
    public void checkReviewEligibility(String userId, String foodId, EligibilityCallback callback) {
        if (userId == null || foodId == null) {
            if (callback != null) {
                callback.onEligibilityChecked(false, false, null);
            }
            return;
        }

        // First check if the user already submitted a review
        db.collection(Constants.COLLECTION_REVIEWS)
                .whereEqualTo("foodId", foodId)
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener(reviewDocs -> {
                    boolean alreadyReviewed = !reviewDocs.isEmpty();
                    Review existingReview = null;
                    if (alreadyReviewed) {
                        existingReview = reviewDocs.getDocuments().get(0).toObject(Review.class);
                    }

                    final boolean isAlreadyReviewed = alreadyReviewed;
                    final Review finalExistingReview = existingReview;

                    // Next check user's order history to verify if they ordered this food item
                    db.collection(Constants.COLLECTION_ORDERS)
                            .whereEqualTo("studentId", userId)
                            .get()
                            .addOnSuccessListener(orderDocs -> {
                                boolean hasOrdered = false;
                                for (QueryDocumentSnapshot doc : orderDocs) {
                                    Order order = doc.toObject(Order.class);
                                    if (order != null && !Constants.STATUS_CANCELLED.equalsIgnoreCase(order.getStatus())) {
                                        if (order.getItems() != null) {
                                            for (CartItem item : order.getItems()) {
                                                if (foodId.equals(item.getFoodId())) {
                                                    hasOrdered = true;
                                                    break;
                                                }
                                            }
                                        }
                                    }
                                    if (hasOrdered) break;
                                }

                                if (callback != null) {
                                    callback.onEligibilityChecked(hasOrdered, isAlreadyReviewed, finalExistingReview);
                                }
                            })
                            .addOnFailureListener(e -> {
                                // If order lookup encounters an error, return with error or fallback
                                if (callback != null) {
                                    callback.onError("Failed to check order history: " + e.getMessage());
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onError("Failed to verify existing reviews: " + e.getMessage());
                    }
                });
    }

    /**
     * Submits a customer review to Firestore:
     * - Validates review
     * - Saves review in the 'reviews' collection
     * - Recalculates average rating and reviewCount for the food item
     * - Updates the food_items collection document so all catalog views show the updated rating
     */
    public void submitReview(Review review, SubmitCallback callback) {
        if (review == null || review.getFoodId() == null || review.getUserId() == null) {
            if (callback != null) {
                callback.onError("Invalid review submission");
            }
            return;
        }

        // Deterministic document ID prevents duplicate review entries in Firestore
        String docId = review.getFoodId() + "_" + review.getUserId();
        review.setReviewId(docId);
        review.setTimestamp(System.currentTimeMillis());

        db.collection(Constants.COLLECTION_REVIEWS).document(docId)
                .set(review)
                .addOnSuccessListener(aVoid -> {
                    // Recalculate average rating for this food item
                    db.collection(Constants.COLLECTION_REVIEWS)
                            .whereEqualTo("foodId", review.getFoodId())
                            .get()
                            .addOnSuccessListener(snapshots -> {
                                double total = 0.0;
                                int count = snapshots.size();
                                for (QueryDocumentSnapshot s : snapshots) {
                                    Review r = s.toObject(Review.class);
                                    if (r != null) {
                                        total += r.getRating();
                                    }
                                }
                                double averageRating = count > 0 ? Math.round((total / count) * 10.0) / 10.0 : 0.0;

                                // Update food_items document with genuine rating and review count
                                db.collection(Constants.COLLECTION_FOOD).document(review.getFoodId())
                                        .update("rating", averageRating, "reviewCount", count)
                                        .addOnCompleteListener(task -> {
                                            if (callback != null) {
                                                callback.onSuccess(averageRating, count);
                                            }
                                        });
                            })
                            .addOnFailureListener(e -> {
                                if (callback != null) {
                                    callback.onSuccess(review.getRating(), 1);
                                }
                            });
                })
                .addOnFailureListener(e -> {
                    if (callback != null) {
                        callback.onError("Failed to submit review: " + e.getMessage());
                    }
                });
    }

    public void detachListener() {
        if (reviewsListener != null) {
            reviewsListener.remove();
            reviewsListener = null;
        }
    }
}
