package com.example.kabsuy.ai;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

/**
 * JSON Schemas that Gemini's answer must follow ("structured output"). Because the answer is
 * guaranteed to have this shape, Gson can turn it straight into Flashcard / QuizQuestion objects.
 * The property names must match the field names in data/model.
 */
public final class Schemas {

    private Schemas() {
    }

    /** [{ "front": "...", "back": "..." }, ...] */
    public static JsonObject flashcards() {
        JsonObject properties = new JsonObject();
        properties.add("front", string("A short question or key term"));
        properties.add("back", string("The answer or definition, at most 2 sentences"));
        return arrayOf(object(properties, "front", "back"));
    }

    /** [{ "question": "...", "choices": ["a","b","c","d"], "answerIndex": 2, "explanation": "..." }, ...] */
    public static JsonObject quiz() {
        JsonObject choices = arrayOf(string(null));
        choices.addProperty("description", "Exactly 4 answer choices");
        choices.addProperty("minItems", 4);
        choices.addProperty("maxItems", 4);

        JsonObject answerIndex = new JsonObject();
        answerIndex.addProperty("type", "integer");
        answerIndex.addProperty("description", "0-based index of the correct choice");
        answerIndex.addProperty("minimum", 0);
        answerIndex.addProperty("maximum", 3);

        JsonObject properties = new JsonObject();
        properties.add("question", string("The question text"));
        properties.add("choices", choices);
        properties.add("answerIndex", answerIndex);
        properties.add("explanation", string("One sentence explaining why the answer is correct"));
        return arrayOf(object(properties, "question", "choices", "answerIndex", "explanation"));
    }

    private static JsonObject string(String description) {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "string");
        if (description != null) {
            schema.addProperty("description", description);
        }
        return schema;
    }

    private static JsonObject object(JsonObject properties, String... required) {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "object");
        schema.add("properties", properties);
        JsonArray requiredList = new JsonArray();
        for (String name : required) {
            requiredList.add(name);
        }
        schema.add("required", requiredList);
        return schema;
    }

    private static JsonObject arrayOf(JsonObject items) {
        JsonObject schema = new JsonObject();
        schema.addProperty("type", "array");
        schema.add("items", items);
        return schema;
    }
}
