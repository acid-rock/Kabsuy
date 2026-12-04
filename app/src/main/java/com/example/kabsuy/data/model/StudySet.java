package com.example.kabsuy.data.model;

import com.google.firebase.firestore.DocumentId;

import java.util.Date;
import java.util.List;

/**
 * One study set = one topic's notes plus everything generated from them.
 * Stored at users/{uid}/studySets/{id} in Firestore.
 * Firestore fills public fields by name, so it needs the empty constructor.
 */
public class StudySet {

    public static final String SOURCE_TEXT = "text";
    public static final String SOURCE_PDF = "pdf";
    public static final String SOURCE_PHOTO = "photo";

    /** Filled in from the document ID when read; never written as a field. */
    @DocumentId
    public String id;

    public String title;
    /** One of SOURCE_TEXT, SOURCE_PDF, SOURCE_PHOTO. */
    public String sourceType;
    /** The study material as plain text. PDFs and photos are converted to text once, on creation. */
    public String notes;
    /** Cached AI summary, or null until generated. */
    public String summary;
    /** Cached AI flashcards, or null until generated. */
    public List<Flashcard> flashcards;
    public Date createdAt;

    public StudySet() {
    }
}
