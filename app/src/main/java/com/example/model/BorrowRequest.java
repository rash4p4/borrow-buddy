package com.example.model;

/**
 * Represents a borrowing request and its lifecycle state.
 */
public class BorrowRequest {
    public static final String STATUS_PENDING = "PENDING";
    public static final String STATUS_APPROVED = "APPROVED";
    public static final String STATUS_REJECTED = "REJECTED";
    public static final String STATUS_RETURNED = "RETURNED";

    private final String id;
    private final String itemId;
    private final String itemTitle;
    private final String ownerId;
    private final String ownerName;
    private final String borrowerId;
    private final String borrowerName;
    private String status;
    private final String expectedReturnDate;
    private final String requestedAtLabel;

    public BorrowRequest(String id,
                         String itemId,
                         String itemTitle,
                         String ownerId,
                         String ownerName,
                         String borrowerId,
                         String borrowerName,
                         String status,
                         String expectedReturnDate,
                         String requestedAtLabel) {
        this.id = id;
        this.itemId = itemId;
        this.itemTitle = itemTitle;
        this.ownerId = ownerId;
        this.ownerName = ownerName;
        this.borrowerId = borrowerId;
        this.borrowerName = borrowerName;
        this.status = status;
        this.expectedReturnDate = expectedReturnDate;
        this.requestedAtLabel = requestedAtLabel;
    }

    public String getId() {
        return id;
    }

    public String getItemId() {
        return itemId;
    }

    public String getItemTitle() {
        return itemTitle;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public String getBorrowerId() {
        return borrowerId;
    }

    public String getBorrowerName() {
        return borrowerName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getExpectedReturnDate() {
        return expectedReturnDate;
    }

    public String getRequestedAtLabel() {
        return requestedAtLabel;
    }
}
