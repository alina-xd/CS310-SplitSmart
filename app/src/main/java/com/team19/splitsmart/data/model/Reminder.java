package com.team19.splitsmart.data.model;

import com.google.firebase.firestore.IgnoreExtraProperties;

/**
 * A payment reminder from senderId to recipientId, who owed amountCents in groupId when it was
 * sent. Stored at reminders/{id}.
 */
@IgnoreExtraProperties
public class Reminder {

    private String id;
    private String groupId;
    private String groupName;
    private String senderId;
    private String senderName;
    private String recipientId;
    private long amountCents;
    /** Epoch milliseconds. */
    private long createdAt;
    private boolean read;

    /** Required by Firestore. */
    public Reminder() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getGroupId() {
        return groupId;
    }

    public void setGroupId(String groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getRecipientId() {
        return recipientId;
    }

    public void setRecipientId(String recipientId) {
        this.recipientId = recipientId;
    }

    public long getAmountCents() {
        return amountCents;
    }

    public void setAmountCents(long amountCents) {
        this.amountCents = amountCents;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isRead() {
        return read;
    }

    public void setRead(boolean read) {
        this.read = read;
    }
}
