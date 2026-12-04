package com.example.kabsuy.data.model;

import java.util.Date;

/** One tutor chat message. Stored at users/{uid}/studySets/{id}/messages/{messageId}. */
public class ChatMessage {

    /** Gemini's role names: "user" for the student, "model" for the AI. */
    public static final String ROLE_USER = "user";
    public static final String ROLE_MODEL = "model";

    public String role;
    public String text;
    public Date createdAt;

    public ChatMessage() {
    }

    public ChatMessage(String role, String text, Date createdAt) {
        this.role = role;
        this.text = text;
        this.createdAt = createdAt;
    }

    public boolean isFromUser() {
        return ROLE_USER.equals(role);
    }
}
