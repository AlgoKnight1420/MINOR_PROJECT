package com.canteen.foodordering.models;

public class Category {
    private String id;
    private String name;
    private boolean selected;
    private String imageUrl;

    public Category() {
    }

    public Category(String id, String name, boolean selected) {
        this.id = id;
        this.name = name;
        this.selected = selected;
        this.imageUrl = "";
    }

    public Category(String id, String name, boolean selected, String imageUrl) {
        this.id = id;
        this.name = name;
        this.selected = selected;
        this.imageUrl = imageUrl;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }
}
