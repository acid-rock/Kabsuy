package com.example.kabsuy.util;

/**
 * One callback shape for every slow operation in the app (Firestore and Gemini).
 * Both methods are always called on the main thread, so they can update views directly.
 */
public interface ResultCallback<T> {

    void onSuccess(T result);

    /** @param message a short, user-friendly explanation that is safe to show on screen */
    void onError(String message);
}
