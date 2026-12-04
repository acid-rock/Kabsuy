package com.example.kabsuy.data;

import android.util.Log;

import androidx.annotation.Nullable;

import com.example.kabsuy.data.model.ChatMessage;
import com.example.kabsuy.data.model.Flashcard;
import com.example.kabsuy.data.model.QuizAttempt;
import com.example.kabsuy.data.model.StudySet;
import com.example.kabsuy.util.ResultCallback;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Every Firestore read and write in the app goes through here.
 *
 * Data layout (each user only sees their own data; see the security rules):
 *   users/{uid}/studySets/{setId}                    StudySet
 *   users/{uid}/studySets/{setId}/quizAttempts/{id}  QuizAttempt
 *   users/{uid}/studySets/{setId}/messages/{id}      ChatMessage
 *
 * Firestore calls its listeners on the main thread, so callbacks can touch views.
 */
public class StudySetRepository {

    private static final String TAG = "StudySetRepository";

    private final FirebaseFirestore db = FirebaseFirestore.getInstance();

    private CollectionReference sets() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            throw new IllegalStateException("No user is signed in");
        }
        return db.collection("users").document(user.getUid()).collection("studySets");
    }

    /** Live list of the user's study sets, newest first. Call remove() on the result in onStop(). */
    public ListenerRegistration listenToSets(ResultCallback<List<StudySet>> callback) {
        return sets().orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(friendlyMessage(error));
                        return;
                    }
                    List<StudySet> result = new ArrayList<>();
                    if (snapshot != null) {
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            StudySet set = doc.toObject(StudySet.class);
                            if (set != null) {
                                result.add(set);
                            }
                        }
                    }
                    callback.onSuccess(result);
                });
    }

    /** Saves a new set and returns its generated ID. */
    public void createSet(StudySet set, ResultCallback<String> callback) {
        DocumentReference ref = sets().document();
        set.createdAt = new Date();
        ref.set(set)
                .addOnSuccessListener(unused -> callback.onSuccess(ref.getId()))
                .addOnFailureListener(e -> callback.onError(friendlyMessage(e)));
    }

    public void getSet(String setId, ResultCallback<StudySet> callback) {
        sets().document(setId).get()
                .addOnSuccessListener(doc -> {
                    StudySet set = doc.toObject(StudySet.class);
                    if (set == null) {
                        callback.onError("This study set no longer exists.");
                    } else {
                        callback.onSuccess(set);
                    }
                })
                .addOnFailureListener(e -> callback.onError(friendlyMessage(e)));
    }

    /**
     * Deletes the set document. Firestore does not delete subcollections automatically, so the
     * set's quiz attempts and chat messages are removed first (fine for a few dozen documents).
     */
    public void deleteSet(String setId, @Nullable ResultCallback<Void> callback) {
        DocumentReference setRef = sets().document(setId);
        deleteCollection(setRef.collection("quizAttempts"));
        deleteCollection(setRef.collection("messages"));
        setRef.delete()
                .addOnSuccessListener(unused -> succeed(callback, null))
                .addOnFailureListener(e -> fail(callback, e));
    }

    public void saveSummary(String setId, String summary, @Nullable ResultCallback<Void> callback) {
        sets().document(setId).update("summary", summary)
                .addOnSuccessListener(unused -> succeed(callback, null))
                .addOnFailureListener(e -> fail(callback, e));
    }

    public void saveFlashcards(String setId, List<Flashcard> cards, @Nullable ResultCallback<Void> callback) {
        // update() expects plain values, so each card becomes a {front, back} map.
        List<Map<String, Object>> plain = new ArrayList<>();
        for (Flashcard card : cards) {
            Map<String, Object> map = new HashMap<>();
            map.put("front", card.front);
            map.put("back", card.back);
            plain.add(map);
        }
        sets().document(setId).update("flashcards", plain)
                .addOnSuccessListener(unused -> succeed(callback, null))
                .addOnFailureListener(e -> fail(callback, e));
    }

    public void addQuizAttempt(String setId, QuizAttempt attempt, @Nullable ResultCallback<Void> callback) {
        sets().document(setId).collection("quizAttempts").add(attempt)
                .addOnSuccessListener(unused -> succeed(callback, null))
                .addOnFailureListener(e -> fail(callback, e));
    }

    /** Chat history in the order it was written. */
    public void loadMessages(String setId, ResultCallback<List<ChatMessage>> callback) {
        sets().document(setId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .addOnSuccessListener(snapshot -> callback.onSuccess(snapshot.toObjects(ChatMessage.class)))
                .addOnFailureListener(e -> callback.onError(friendlyMessage(e)));
    }

    public void addMessage(String setId, ChatMessage message, @Nullable ResultCallback<Void> callback) {
        sets().document(setId).collection("messages").add(message)
                .addOnSuccessListener(unused -> succeed(callback, null))
                .addOnFailureListener(e -> fail(callback, e));
    }

    private void deleteCollection(CollectionReference collection) {
        collection.get().addOnSuccessListener(snapshot -> {
            for (DocumentSnapshot doc : snapshot.getDocuments()) {
                doc.getReference().delete();
            }
        });
    }

    private static <T> void succeed(@Nullable ResultCallback<T> callback, T value) {
        if (callback != null) {
            callback.onSuccess(value);
        }
    }

    private static void fail(@Nullable ResultCallback<?> callback, Exception e) {
        String message = friendlyMessage(e);
        if (callback != null) {
            callback.onError(message);
        } else {
            Log.w(TAG, "Background Firestore write failed: " + message, e);
        }
    }

    static String friendlyMessage(Exception e) {
        Log.w(TAG, "Firestore error", e);
        if (e instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) e).getCode();
            if (code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                return "Firestore blocked this request. Check the security rules in the Firebase console.";
            }
            if (code == FirebaseFirestoreException.Code.UNAVAILABLE) {
                return "Can't reach the server. Check your internet connection.";
            }
        }
        return e.getMessage() != null ? e.getMessage() : "Something went wrong. Please try again.";
    }
}
