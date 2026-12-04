package com.example.kabsuy.data.model;

/** A flashcard. Gson (from Gemini's JSON) and Firestore both fill these fields by name. */
public class Flashcard {

    public String front;
    public String back;

    public Flashcard() {
    }

    public Flashcard(String front, String back) {
        this.front = front;
        this.back = back;
    }
}
