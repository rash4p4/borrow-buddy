package com.example.model;

/**
 * Represents an item shared for free borrowing on Borrow Buddy.
 */
public class Item {
    private final String id;
    private final String ownerId;
    private final String ownerName;
    private String title;
    private String description;
    private String category;
    private boolean available;
    private final String createdAtLabel;
    private String imagePath;

    public Item(String id,
                String ownerId,
                String ownerName,
                String title,
                String description,
                String category,
                boolean available,
                String createdAtLabel) {
        this(id, ownerId, ownerName, title, description, category, available, createdAtLabel, null);
    }

    public Item(String id,
                String ownerId,
                String ownerName,
                String title,
                String description,
                String category,
                boolean available,
                String createdAtLabel,
                String imagePath) {
        this.id = id;
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.title = title;
        this.description = description;
        this.category = category;
        this.available = available;
        this.createdAtLabel = createdAtLabel;
        this.imagePath = imagePath;
    }

    public String getId() {
        return id;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public boolean isAvailable() {
        return available;
    }

    public void setAvailable(boolean available) {
        this.available = available;
    }

    public String getCreatedAtLabel() {
        return createdAtLabel;
    }

    public String getImagePath() {
        return imagePath;
    }

    public void setImagePath(String imagePath) {
        this.imagePath = imagePath;
    }
}
