package com.canteen.foodordering.models;

import java.io.Serializable;

public class Review implements Serializable {
    private String reviewId;
    private String foodId;
    private String foodName;
    private String userId;
    private String userName;
    private double rating;
    private String feedback;
    private long timestamp;

    // Required empty constructor for Firestore serialization
    public Review() {
        this.timestamp = System.currentTimeMillis();
    }

    public Review(String reviewId, String foodId, String foodName, String userId, String userName, double rating, String feedback, long timestamp) {
        this.reviewId = reviewId;
        this.foodId = foodId;
        this.foodName = foodName;
        this.userId = userId;
        this.userName = userName;
        this.rating = rating;
        this.feedback = feedback;
        this.timestamp = timestamp;
    }

    public String getReviewId() {
        return reviewId;
    }

    public void setReviewId(String reviewId) {
        this.reviewId = reviewId;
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

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public double getRating() {
        return rating;
    }

    public void setRating(double rating) {
        this.rating = rating;
    }

    public String getFeedback() {
        return feedback;
    }

    public void setFeedback(String feedback) {
        this.feedback = feedback;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(long timestamp) {
        this.timestamp = timestamp;
    }
}
