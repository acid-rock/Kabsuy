package com.example.kabsuy.ai;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Base64OutputStream;
import android.util.Log;

import androidx.annotation.Nullable;

import com.example.kabsuy.BuildConfig;
import com.example.kabsuy.data.model.ChatMessage;
import com.example.kabsuy.data.model.Flashcard;
import com.example.kabsuy.data.model.QuizQuestion;
import com.example.kabsuy.util.ResultCallback;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The only class that talks to Gemini. It calls the Gemini API's generateContent endpoint over
 * HTTPS with a free API key from Google AI Studio. Every callback runs on the main thread.
 *
 * About the key: it comes from local.properties (GEMINI_API_KEY=...) at build time, so it is not
 * in the source code, but it IS inside the APK. That's fine for a class demo; don't publish the APK.
 */
public class GeminiService {

    private static final String TAG = "GeminiService";

    /** Free-tier model that is tried first. */
    public static final String MODEL_NAME = "gemini-3.8-flash";
    /**
     * Also free. Used automatically when MODEL_NAME is overloaded, over its free limit, or
     * retired, which happens often on the free tier at busy times.
     */
    public static final String FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite";

    public static final String MIME_PDF = "application/pdf";
    public static final String MIME_JPEG = "image/jpeg";

    private static final String ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/models/%s:generateContent";
    private static final int CONNECT_TIMEOUT_MS = 30_000;
    /** Reading a long PDF can take a while. */
    private static final int READ_TIMEOUT_MS = 180_000;
    /** Older chat turns are dropped so long conversations stay fast and within free limits. */
    private static final int MAX_CHAT_HISTORY = 20;

    private static final Type FLASHCARD_LIST = new TypeToken<List<Flashcard>>() { }.getType();
    private static final Type QUESTION_LIST = new TypeToken<List<QuizQuestion>>() { }.getType();

    /** Network calls must not run on the main thread. */
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(2);
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

    private final Handler mainThread = new Handler(Looper.getMainLooper());

    // ---- Features ------------------------------------------------------------------------------

    /** Turns a PDF or photos of notes into plain-text notes. */
    public void extractNotes(List<byte[]> files, String mimeType, ResultCallback<String> callback) {
        Request request = new Request();
        JsonObject turn = request.addTurn(ChatMessage.ROLE_USER);
        for (byte[] file : files) {
            request.addInlineData(turn, file, mimeType);
        }
        Request.addText(turn, Prompts.EXTRACT_NOTES);
        send(request, callback);
    }

    public void summarize(String notes, ResultCallback<String> callback) {
        Request request = new Request();
        Request.addText(request.addTurn(ChatMessage.ROLE_USER), Prompts.summary(notes));
        send(request, callback);
    }

    public void makeFlashcards(String notes, int count, ResultCallback<List<Flashcard>> callback) {
        Request request = new Request();
        Request.addText(request.addTurn(ChatMessage.ROLE_USER), Prompts.flashcards(notes, count));
        request.requireJson(Schemas.flashcards());
        send(request, new ResultCallback<String>() {
            @Override
            public void onSuccess(String json) {
                List<Flashcard> parsed = parseList(json, FLASHCARD_LIST);
                if (parsed == null) {
                    callback.onError("Gemini's answer couldn't be read. Please try again.");
                    return;
                }
                List<Flashcard> cards = new ArrayList<>();
                for (Flashcard card : parsed) {
                    if (card != null && notBlank(card.front) && notBlank(card.back)) {
                        cards.add(new Flashcard(card.front.trim(), card.back.trim()));
                    }
                }
                callback.onSuccess(cards);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    public void makeQuiz(String notes, int count, ResultCallback<List<QuizQuestion>> callback) {
        Request request = new Request();
        Request.addText(request.addTurn(ChatMessage.ROLE_USER), Prompts.quiz(notes, count));
        request.requireJson(Schemas.quiz());
        send(request, new ResultCallback<String>() {
            @Override
            public void onSuccess(String json) {
                List<QuizQuestion> parsed = parseList(json, QUESTION_LIST);
                if (parsed == null) {
                    callback.onError("Gemini's answer couldn't be read. Please try again.");
                    return;
                }
                List<QuizQuestion> valid = new ArrayList<>();
                for (QuizQuestion question : parsed) {
                    if (question != null && question.isValid()) {
                        valid.add(question);
                    }
                }
                callback.onSuccess(valid);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    /**
     * Starts a tutor conversation that knows the notes (through the system instruction) and
     * continues from the saved chat history.
     */
    public TutorChat startTutorChat(String title, String notes, List<ChatMessage> savedMessages) {
        return new TutorChat(Prompts.tutorSystemInstruction(title, notes), savedMessages);
    }

    /** A running tutor conversation. The whole recent history is sent with every question. */
    public class TutorChat {
        private final String systemInstruction;
        private final List<JsonObject> history = new ArrayList<>();

        TutorChat(String systemInstruction, List<ChatMessage> savedMessages) {
            this.systemInstruction = systemInstruction;
            int start = Math.max(0, savedMessages.size() - MAX_CHAT_HISTORY);
            for (int i = start; i < savedMessages.size(); i++) {
                ChatMessage message = savedMessages.get(i);
                if (history.isEmpty() && !message.isFromUser()) {
                    continue; // the history sent to Gemini must start with the student's turn
                }
                history.add(Request.textTurn(message.role, message.text));
            }
        }

        public void send(String text, ResultCallback<String> callback) {
            Request request = new Request();
            request.setSystemInstruction(systemInstruction);
            for (JsonObject turn : history) {
                request.contents.add(turn);
            }
            JsonObject question = Request.textTurn(ChatMessage.ROLE_USER, text);
            request.contents.add(question);

            GeminiService.this.send(request, new ResultCallback<String>() {
                @Override
                public void onSuccess(String reply) {
                    // Only remember turns that got an answer, so the history always alternates.
                    history.add(question);
                    history.add(Request.textTurn(ChatMessage.ROLE_MODEL, reply));
                    while (history.size() > MAX_CHAT_HISTORY) {
                        history.remove(0);
                        history.remove(0);
                    }
                    callback.onSuccess(reply);
                }

                @Override
                public void onError(String message) {
                    callback.onError(message);
                }
            });
        }
    }

    // ---- Sending requests ----------------------------------------------------------------------

    private void send(Request request, ResultCallback<String> callback) {
        if (BuildConfig.GEMINI_API_KEY.trim().isEmpty()) {
            callback.onError("No Gemini API key yet. Add GEMINI_API_KEY=your-key to local.properties, "
                    + "then rebuild the app.");
            return;
        }
        NETWORK.execute(() -> {
            try {
                String text = post(request);
                mainThread.post(() -> callback.onSuccess(text));
            } catch (GeminiException e) {
                Log.w(TAG, "Gemini returned an error: " + e.getMessage());
                mainThread.post(() -> callback.onError(e.userMessage));
            } catch (SocketTimeoutException e) {
                Log.w(TAG, "Gemini timed out", e);
                mainThread.post(() -> callback.onError(
                        "Gemini took too long to answer. Try again, or use shorter material."));
            } catch (IOException e) {
                Log.w(TAG, "Network error", e);
                mainThread.post(() -> callback.onError("Can't reach Gemini. Check your internet connection."));
            } catch (RuntimeException e) {
                Log.e(TAG, "Unexpected Gemini response", e);
                mainThread.post(() -> callback.onError("Gemini sent an unexpected answer. Please try again."));
            }
        });
    }

    /**
     * Runs on a background thread. Tries MODEL_NAME first and, if it's overloaded, over its free
     * limit or gone, FALLBACK_MODEL_NAME. Returns the answer text or throws.
     */
    private static String post(Request request) throws IOException, GeminiException {
        try {
            return post(request, MODEL_NAME);
        } catch (GeminiException e) {
            if (!e.tryAnotherModel) {
                throw e;
            }
            Log.w(TAG, MODEL_NAME + " failed (" + e.getMessage() + "); trying " + FALLBACK_MODEL_NAME);
            String answer = post(request, FALLBACK_MODEL_NAME);
            Log.i(TAG, "Answered by " + FALLBACK_MODEL_NAME);
            return answer;
        }
    }

    private static String post(Request request, String model) throws IOException, GeminiException {
        URL url = new URL(String.format(Locale.US, ENDPOINT, model));
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setDoOutput(true);
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("x-goog-api-key", BuildConfig.GEMINI_API_KEY.trim());

            request.prepare();
            connection.setFixedLengthStreamingMode(request.contentLength());
            try (OutputStream out = new BufferedOutputStream(connection.getOutputStream())) {
                request.writeTo(out);
            }

            int status = connection.getResponseCode();
            String body = readAll(status >= 400 ? connection.getErrorStream() : connection.getInputStream());
            if (status != HttpURLConnection.HTTP_OK) {
                throw GeminiException.fromHttpError(status, body, model);
            }
            return answerText(body);
        } finally {
            connection.disconnect();
        }
    }

    /** Pulls the answer out of a generateContent response, skipping the model's "thought" parts. */
    private static String answerText(String body) throws GeminiException {
        JsonObject root = JsonParser.parseString(body).getAsJsonObject();
        JsonArray candidates = root.has("candidates") ? root.getAsJsonArray("candidates") : null;
        if (candidates == null || candidates.size() == 0) {
            String reason = optString(optObject(root, "promptFeedback"), "blockReason");
            throw new GeminiException("blocked: " + reason,
                    "Gemini couldn't process this material. Try different or shorter notes.");
        }
        JsonObject candidate = candidates.get(0).getAsJsonObject();
        StringBuilder text = new StringBuilder();
        JsonObject content = optObject(candidate, "content");
        if (content != null && content.has("parts")) {
            for (JsonElement element : content.getAsJsonArray("parts")) {
                JsonObject part = element.getAsJsonObject();
                boolean isThought = part.has("thought") && part.get("thought").getAsBoolean();
                if (!isThought && part.has("text")) {
                    text.append(part.get("text").getAsString());
                }
            }
        }
        String finishReason = optString(candidate, "finishReason");
        if (text.toString().trim().isEmpty()) {
            if ("MAX_TOKENS".equals(finishReason)) {
                throw new GeminiException("max tokens", "Your material is too long for one answer. Try shorter notes.");
            }
            throw new GeminiException("empty: " + finishReason,
                    "Gemini couldn't answer this time. Try again, or use different notes.");
        }
        if ("MAX_TOKENS".equals(finishReason)) {
            Log.w(TAG, "Answer was cut off at the output limit");
        }
        return text.toString().trim();
    }

    // ---- Helpers -------------------------------------------------------------------------------

    @Nullable
    private <T> List<T> parseList(String json, Type type) {
        try {
            List<T> list = GSON.fromJson(stripCodeFence(json), type);
            return list != null ? list : new ArrayList<>();
        } catch (JsonParseException e) {
            Log.e(TAG, "Couldn't parse Gemini JSON: " + json, e);
            return null;
        }
    }

    /** Structured output is plain JSON, but strip a ```json fence just in case. */
    private static String stripCodeFence(String text) {
        String trimmed = text.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            int closingFence = trimmed.lastIndexOf("```");
            if (firstNewline >= 0 && closingFence > firstNewline) {
                return trimmed.substring(firstNewline + 1, closingFence).trim();
            }
        }
        return trimmed;
    }

    private static String readAll(@Nullable InputStream in) throws IOException {
        if (in == null) {
            return "";
        }
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) != -1) {
                out.write(buffer, 0, read);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    @Nullable
    private static JsonObject optObject(@Nullable JsonObject parent, String name) {
        return parent != null && parent.has(name) && parent.get(name).isJsonObject()
                ? parent.getAsJsonObject(name) : null;
    }

    @Nullable
    private static String optString(@Nullable JsonObject parent, String name) {
        return parent != null && parent.has(name) && parent.get(name).isJsonPrimitive()
                ? parent.get(name).getAsString() : null;
    }

    private static boolean notBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    // ---- Request body --------------------------------------------------------------------------

    /**
     * A generateContent request body. Files (PDFs, photos) can be several MB, so instead of
     * building one huge base64 string in memory, each file is streamed into the request as
     * base64 at a placeholder position.
     */
    static final class Request {  // package-private for GeminiRequestTest
        final JsonObject body = new JsonObject();
        final JsonArray contents = new JsonArray();
        private final Map<String, byte[]> files = new LinkedHashMap<>();
        private String json;

        Request() {
            body.add("contents", contents);
        }

        JsonObject addTurn(String role) {
            JsonObject turn = new JsonObject();
            turn.addProperty("role", role);
            turn.add("parts", new JsonArray());
            contents.add(turn);
            return turn;
        }

        static JsonObject textTurn(String role, String text) {
            JsonObject turn = new JsonObject();
            turn.addProperty("role", role);
            turn.add("parts", new JsonArray());
            addText(turn, text);
            return turn;
        }

        static void addText(JsonObject turn, String text) {
            JsonObject part = new JsonObject();
            part.addProperty("text", text);
            turn.getAsJsonArray("parts").add(part);
        }

        void addInlineData(JsonObject turn, byte[] data, String mimeType) {
            String placeholder = "INLINE_DATA_" + UUID.randomUUID().toString().replace("-", "");
            files.put(placeholder, data);
            JsonObject inline = new JsonObject();
            inline.addProperty("mimeType", mimeType);
            inline.addProperty("data", placeholder);
            JsonObject part = new JsonObject();
            part.add("inlineData", inline);
            turn.getAsJsonArray("parts").add(part);
        }

        void setSystemInstruction(String text) {
            JsonObject instruction = new JsonObject();
            instruction.add("parts", new JsonArray());
            addText(instruction, text);
            body.add("systemInstruction", instruction);
        }

        /** Makes Gemini answer with JSON that matches the schema. */
        void requireJson(JsonObject schema) {
            JsonObject config = new JsonObject();
            config.addProperty("responseMimeType", "application/json");
            config.add("responseJsonSchema", schema);
            body.add("generationConfig", config);
        }

        void prepare() {
            json = GSON.toJson(body);
        }

        /** Exact size in bytes, so the upload can stream without buffering. */
        long contentLength() {
            long length = json.getBytes(StandardCharsets.UTF_8).length;
            for (Map.Entry<String, byte[]> file : files.entrySet()) {
                long placeholderBytes = file.getKey().length() + 2; // with its quotes
                long base64Bytes = 4L * ((file.getValue().length + 2) / 3);
                length += (base64Bytes + 2) - placeholderBytes;
            }
            return length;
        }

        void writeTo(OutputStream out) throws IOException {
            int from = 0;
            for (Map.Entry<String, byte[]> file : files.entrySet()) {
                String placeholder = "\"" + file.getKey() + "\"";
                int at = json.indexOf(placeholder, from);
                if (at < 0) {
                    throw new IOException("Request placeholder missing");
                }
                out.write(json.substring(from, at).getBytes(StandardCharsets.UTF_8));
                out.write('"');
                // NO_CLOSE: finishing the base64 (padding) must not close the connection's stream
                Base64OutputStream base64 = new Base64OutputStream(out, Base64.NO_WRAP | Base64.NO_CLOSE);
                base64.write(file.getValue());
                base64.close();
                out.write('"');
                from = at + placeholder.length();
            }
            out.write(json.substring(from).getBytes(StandardCharsets.UTF_8));
        }
    }

    // ---- Errors --------------------------------------------------------------------------------

    /** An error from Gemini, with a message a student can act on. Details go to Logcat. */
    private static final class GeminiException extends Exception {
        final String userMessage;
        /** True when another model might succeed (overloaded, over the free limit, model gone). */
        boolean tryAnotherModel;

        GeminiException(String detail, String userMessage) {
            super(detail);
            this.userMessage = userMessage;
        }

        static GeminiException fromHttpError(int status, String body, String model) {
            GeminiException e = describeHttpError(status, body, model);
            e.tryAnotherModel = status == 429 || status == 404 || status >= 500;
            return e;
        }

        private static GeminiException describeHttpError(int status, String body, String model) {
            String apiStatus = "";
            String apiMessage = "";
            try {
                JsonObject error = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("error");
                apiStatus = error.has("status") ? error.get("status").getAsString() : "";
                apiMessage = error.has("message") ? error.get("message").getAsString() : "";
            } catch (RuntimeException ignored) {
                // Not JSON (e.g. a proxy error page); fall back to the HTTP status.
            }
            String detail = model + ": " + status + " " + apiStatus + " " + apiMessage;
            String lower = apiMessage.toLowerCase(Locale.US);

            if (status == 429 || "RESOURCE_EXHAUSTED".equals(apiStatus)) {
                return new GeminiException(detail, "The free Gemini limit is busy right now. Wait a minute and try again.");
            }
            if (lower.contains("api key") || lower.contains("api_key")) {
                return new GeminiException(detail, "The Gemini API key was rejected. Check GEMINI_API_KEY in "
                        + "local.properties, then rebuild the app.");
            }
            if (status == 403 || "PERMISSION_DENIED".equals(apiStatus)) {
                return new GeminiException(detail, "This API key isn't allowed to use Gemini. Create a new key "
                        + "at aistudio.google.com/apikey.");
            }
            if (status == 404 || "NOT_FOUND".equals(apiStatus)) {
                return new GeminiException(detail, "The Gemini model \"" + model + "\" isn't available. "
                        + "Change MODEL_NAME or FALLBACK_MODEL_NAME in GeminiService.");
            }
            if (status == 413 || lower.contains("too large") || lower.contains("exceeds")) {
                return new GeminiException(detail, "That file is too large for Gemini. Try a smaller one.");
            }
            if (lower.contains("location") && lower.contains("not supported")) {
                return new GeminiException(detail, "The free Gemini API isn't available in your region.");
            }
            if (status >= 500) {
                return new GeminiException(detail, "Gemini is overloaded right now. Try again in a minute.");
            }
            return new GeminiException(detail, "Gemini couldn't handle that request"
                    + (apiMessage.isEmpty() ? "." : ": " + apiMessage));
        }
    }
}
