package com.canteen.foodordering.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class FavoritesManager {
    private static final String PREF_NAME = "first_bite_favorites";
    private static final String KEY_PREFIX = "fav_ids_";
    private static FavoritesManager instance;

    private final Context context;
    private final SharedPreferences prefs;
    private final MutableLiveData<Set<String>> favoritesLiveData;
    private final Set<String> currentFavoriteIds;
    private String currentUid = "guest";

    private FavoritesManager(Context context) {
        this.context = context.getApplicationContext();
        this.prefs = this.context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        this.currentFavoriteIds = new HashSet<>();
        this.favoritesLiveData = new MutableLiveData<>(new HashSet<>());

        updateCurrentUid();
        loadLocalFavorites();
    }

    public static synchronized FavoritesManager getInstance(Context context) {
        if (instance == null) {
            instance = new FavoritesManager(context);
        }
        return instance;
    }

    private void updateCurrentUid() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        this.currentUid = (user != null && user.getUid() != null) ? user.getUid() : "guest";
    }

    private void loadLocalFavorites() {
        updateCurrentUid();
        Set<String> saved = prefs.getStringSet(KEY_PREFIX + currentUid, new HashSet<>());
        currentFavoriteIds.clear();
        if (saved != null) {
            currentFavoriteIds.addAll(saved);
        }
        favoritesLiveData.postValue(new HashSet<>(currentFavoriteIds));
    }

    private void saveLocalFavorites() {
        updateCurrentUid();
        prefs.edit().putStringSet(KEY_PREFIX + currentUid, new HashSet<>(currentFavoriteIds)).apply();
        favoritesLiveData.postValue(new HashSet<>(currentFavoriteIds));
    }

    public LiveData<Set<String>> getFavoritesLiveData() {
        return favoritesLiveData;
    }

    public Set<String> getFavoriteIds() {
        return new HashSet<>(currentFavoriteIds);
    }

    public boolean isFavorite(String foodId) {
        if (foodId == null) return false;
        return currentFavoriteIds.contains(foodId);
    }

    public synchronized boolean toggleFavorite(String foodId) {
        if (foodId == null || foodId.trim().isEmpty()) return false;

        boolean wasFavorite = currentFavoriteIds.contains(foodId);
        if (wasFavorite) {
            currentFavoriteIds.remove(foodId);
        } else {
            currentFavoriteIds.add(foodId);
        }
        saveLocalFavorites();

        // Sync with Firebase Firestore if user is authenticated
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null && user.getUid() != null) {
            String uid = user.getUid();
            try {
                FirebaseFirestore db = FirebaseFirestore.getInstance();
                if (wasFavorite) {
                    db.collection(Constants.COLLECTION_USERS).document(uid)
                            .update("favoriteIds", FieldValue.arrayRemove(foodId));
                } else {
                    db.collection(Constants.COLLECTION_USERS).document(uid)
                            .update("favoriteIds", FieldValue.arrayUnion(foodId));
                }
            } catch (Exception ignored) {
            }
        }

        return !wasFavorite;
    }

    public synchronized void syncWithFirebaseUser(String uid, List<String> remoteIds) {
        if (uid != null && !uid.isEmpty()) {
            this.currentUid = uid;
        }

        // Merge remote favorites into current local set
        boolean changed = false;
        if (remoteIds != null) {
            for (String id : remoteIds) {
                if (id != null && !currentFavoriteIds.contains(id)) {
                    currentFavoriteIds.add(id);
                    changed = true;
                }
            }
        }

        // Push any local favorites that were not on remote up to Firestore
        if (uid != null && !uid.equals("guest") && remoteIds != null) {
            List<String> missingOnRemote = new ArrayList<>();
            for (String localId : currentFavoriteIds) {
                if (!remoteIds.contains(localId)) {
                    missingOnRemote.add(localId);
                }
            }
            if (!missingOnRemote.isEmpty()) {
                try {
                    FirebaseFirestore.getInstance().collection(Constants.COLLECTION_USERS)
                            .document(uid)
                            .update("favoriteIds", FieldValue.arrayUnion(missingOnRemote.toArray()));
                } catch (Exception ignored) {
                }
            }
        }

        if (changed) {
            saveLocalFavorites();
        } else {
            favoritesLiveData.postValue(new HashSet<>(currentFavoriteIds));
        }
    }
}
