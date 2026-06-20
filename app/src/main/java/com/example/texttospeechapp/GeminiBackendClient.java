package com.example.texttospeechapp;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class GeminiBackendClient {

    private final String endpoint;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    public GeminiBackendClient(String endpoint) {
        this.endpoint = endpoint;
    }

    public void ask(String question, String language, Callback callback) {
        executor.execute(() -> {
            HttpURLConnection connection = null;
            try {
                connection = (HttpURLConnection) new URL(endpoint).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(10_000);
                connection.setReadTimeout(30_000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");

                JSONObject request = new JSONObject();
                request.put("question", question);
                request.put("language", language);

                try (OutputStream output = connection.getOutputStream()) {
                    output.write(request.toString().getBytes(StandardCharsets.UTF_8));
                }

                int statusCode = connection.getResponseCode();
                InputStream stream = statusCode >= 200 && statusCode < 300
                        ? connection.getInputStream()
                        : connection.getErrorStream();
                String body = readFully(stream);
                JSONObject response = new JSONObject(body);

                if (statusCode < 200 || statusCode >= 300) {
                    throw new IllegalStateException(response.optString("error", "Backend error"));
                }

                callback.onSuccess(new Answer(
                        response.getString("status"),
                        response.getString("answer"),
                        response.optString("category")));
            } catch (Exception error) {
                callback.onError(error);
            } finally {
                if (connection != null) {
                    connection.disconnect();
                }
            }
        });
    }

    private static String readFully(InputStream stream) throws Exception {
        if (stream == null) {
            return "";
        }
        StringBuilder body = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                body.append(line);
            }
        }
        return body.toString();
    }

    public void close() {
        executor.shutdownNow();
    }

    public interface Callback {
        void onSuccess(Answer response);

        void onError(Exception error);
    }

    public static final class Answer {
        private final String status;
        private final String answer;
        private final String category;

        Answer(String status, String answer, String category) {
            this.status = status;
            this.answer = answer;
            this.category = category;
        }

        public String getStatus() {
            return status;
        }

        public String getAnswer() {
            return answer;
        }

        public String getCategory() {
            return category;
        }
    }
}
