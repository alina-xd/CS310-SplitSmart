package com.team19.splitsmart.data.repository;

import android.util.Log;

import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.team19.splitsmart.data.model.Reminder;
import com.team19.splitsmart.util.Callback;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Reads and writes reminders/{id}. Only the service layer should use this class. */
public class ReminderRepository {

    private static final String TAG = "ReminderRepository";

    private final FirebaseFirestore db;

    public ReminderRepository() {
        this(FirebaseFirestore.getInstance());
    }

    public ReminderRepository(FirebaseFirestore db) {
        this.db = db;
    }

    private CollectionReference reminders() {
        return db.collection(FirestorePaths.REMINDERS);
    }

    /** Creates the reminder if it has no id yet (and fills the id in), otherwise overwrites it. */
    public void save(Reminder r, Callback<Reminder> callback) {
        DocumentReference ref;
        if (r.getId() == null) {
            ref = reminders().document();
            r.setId(ref.getId());
        } else {
            ref = reminders().document(r.getId());
        }
        ref.set(r)
                .addOnSuccessListener(unused -> callback.onSuccess(r))
                .addOnFailureListener(callback::onFailure);
    }

    /** Returns null through the callback if no such reminder exists. */
    public void findById(String id, Callback<Reminder> callback) {
        reminders().document(id).get()
                .addOnSuccessListener(doc -> callback.onSuccess(doc.exists() ? toReminder(doc) : null))
                .addOnFailureListener(callback::onFailure);
    }

    /**
     * All reminders senderId sent to recipientId in groupId. Equality filters only, so no
     * composite index is needed.
     */
    public void findBetween(String groupId, String senderId, String recipientId,
                            Callback<List<Reminder>> callback) {
        reminders()
                .whereEqualTo("groupId", groupId)
                .whereEqualTo("senderId", senderId)
                .whereEqualTo("recipientId", recipientId)
                .get()
                .addOnSuccessListener(snap -> {
                    List<Reminder> result = new ArrayList<>();
                    for (DocumentSnapshot doc : snap.getDocuments()) {
                        Reminder reminder = toReminder(doc);
                        if (reminder != null) {
                            result.add(reminder);
                        }
                    }
                    callback.onSuccess(result);
                })
                .addOnFailureListener(callback::onFailure);
    }

    public void setRead(String id, boolean read, Callback<Void> callback) {
        reminders().document(id).update("read", read)
                .addOnSuccessListener(unused -> callback.onSuccess(null))
                .addOnFailureListener(callback::onFailure);
    }

    /**
     * Calls the listener now and after every change. Call remove() on the result in onStop.
     * Sorted newest first in Java, because an orderBy would need a composite index.
     */
    public ListenerRegistration addRecipientListener(String recipientId, ReminderListener listener) {
        return reminders().whereEqualTo("recipientId", recipientId).addSnapshotListener((snap, error) -> {
            if (error != null) {
                Log.w(TAG, "Reminder listener failed", error);
                return;
            }
            if (snap == null) {
                return;
            }
            List<Reminder> result = new ArrayList<>();
            for (DocumentSnapshot doc : snap.getDocuments()) {
                Reminder reminder = toReminder(doc);
                if (reminder != null) {
                    result.add(reminder);
                }
            }
            Collections.sort(result, (a, b) -> Long.compare(b.getCreatedAt(), a.getCreatedAt()));
            listener.onRemindersChanged(result);
        });
    }

    /** Reads a document, filling in the id from the document if the stored one is missing. */
    private static Reminder toReminder(DocumentSnapshot doc) {
        Reminder reminder = doc.toObject(Reminder.class);
        if (reminder != null && reminder.getId() == null) {
            reminder.setId(doc.getId());
        }
        return reminder;
    }
}
