package com.canteen.foodordering.viewmodels;

import android.util.Log;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.canteen.foodordering.models.Category;
import com.canteen.foodordering.utils.Constants;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;

public class CategoryViewModel extends ViewModel {
    private final FirebaseFirestore db = FirebaseFirestore.getInstance();
    private final MutableLiveData<List<Category>> categoriesLiveData = new MutableLiveData<>();
    private static final String TAG = "CategoryViewModel";

    public CategoryViewModel() {
        fetchCategories();
    }

    public LiveData<List<Category>> getCategoriesLiveData() {
        return categoriesLiveData;
    }

    public void fetchCategories() {
        db.collection(Constants.COLLECTION_CATEGORIES)
                .addSnapshotListener((value, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Listen failed.", error);
                        return;
                    }
                    List<Category> categories = new ArrayList<>();
                    // Default All category
                    categories.add(new Category("0", "All", true, ""));
                    if (value != null) {
                        for (QueryDocumentSnapshot doc : value) {
                            Category category = doc.toObject(Category.class);
                            category.setId(doc.getId());
                            categories.add(category);
                        }
                    }
                    categoriesLiveData.setValue(categories);
                });
    }

    public void addCategory(String name, String imageUrl) {
        Category newCategory = new Category(null, name, false, imageUrl);
        db.collection(Constants.COLLECTION_CATEGORIES)
                .add(newCategory)
                .addOnSuccessListener(documentReference -> {
                    Log.d(TAG, "Category added with ID: " + documentReference.getId());
                })
                .addOnFailureListener(e -> Log.e(TAG, "Error adding category", e));
    }

    public void deleteCategory(String id) {
        db.collection(Constants.COLLECTION_CATEGORIES).document(id)
                .delete()
                .addOnSuccessListener(aVoid -> Log.d(TAG, "Category successfully deleted!"))
                .addOnFailureListener(e -> Log.e(TAG, "Error deleting category", e));
    }
}
