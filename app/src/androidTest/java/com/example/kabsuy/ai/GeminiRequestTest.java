package com.example.kabsuy.ai;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import android.util.Base64;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.example.kabsuy.data.model.ChatMessage;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.ByteArrayOutputStream;
import java.util.Random;

/**
 * Checks the request body sent to Gemini when a PDF or photos are attached: the declared length
 * must match exactly (or the upload fails), the JSON must be valid, and each file must decode
 * back to the same bytes. Runs on a device or emulator because it uses Android's Base64 classes.
 */
@RunWith(AndroidJUnit4.class)
public class GeminiRequestTest {

    @Test
    public void requestWithFiles_hasExactLengthAndDecodesBack() throws Exception {
        Random random = new Random(42);
        // Sizes cover every base64 remainder (n % 3 == 0, 1, 2), an empty file and a large one.
        int[][] cases = {{0}, {1}, {2}, {3}, {1000, 1001, 1002}, {2_000_000}};
        for (int[] sizes : cases) {
            byte[][] files = new byte[sizes.length][];
            GeminiService.Request request = new GeminiService.Request();
            JsonObject turn = request.addTurn(ChatMessage.ROLE_USER);
            for (int i = 0; i < sizes.length; i++) {
                files[i] = new byte[sizes[i]];
                random.nextBytes(files[i]);
                request.addInlineData(turn, files[i], GeminiService.MIME_JPEG);
            }
            GeminiService.Request.addText(turn, "Transcribe these notes. Ünïcödé “quotes” <tags> & é");
            request.requireJson(Schemas.quiz());

            request.prepare();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            request.writeTo(out);
            byte[] body = out.toByteArray();

            assertEquals("declared length", request.contentLength(), body.length);

            JsonObject parsed = JsonParser.parseString(new String(body, "UTF-8")).getAsJsonObject();
            JsonArray parts = parsed.getAsJsonArray("contents").get(0).getAsJsonObject().getAsJsonArray("parts");
            assertEquals(sizes.length + 1, parts.size());
            for (int i = 0; i < sizes.length; i++) {
                JsonObject inline = parts.get(i).getAsJsonObject().getAsJsonObject("inlineData");
                assertEquals(GeminiService.MIME_JPEG, inline.get("mimeType").getAsString());
                byte[] decoded = Base64.decode(inline.get("data").getAsString(), Base64.DEFAULT);
                assertArrayEquals("file " + i + " of " + sizes.length, files[i], decoded);
            }
            assertEquals("Transcribe these notes. Ünïcödé “quotes” <tags> & é",
                    parts.get(sizes.length).getAsJsonObject().get("text").getAsString());
            assertEquals("application/json",
                    parsed.getAsJsonObject("generationConfig").get("responseMimeType").getAsString());
        }
    }
}
