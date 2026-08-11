package com.example.cvtailor.ollama;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import okhttp3.*;

import java.io.IOException;
import java.time.Duration;

public class OllamaClient {
    private final OkHttpClient client;
    private final ObjectMapper mapper;
    private final String baseUrl;
    private final String model;

    public OllamaClient() {
        this.client = new OkHttpClient.Builder()
                .callTimeout(Duration.ofSeconds(60))
                .build();
        this.mapper = new ObjectMapper();
        this.baseUrl = System.getenv().getOrDefault("OLLAMA_URL", "http://localhost:11434");
        this.model = System.getenv().getOrDefault("OLLAMA_MODEL", "phi2");
    }

    public String generate(String prompt) {
        try {
            String url = String.format("%s/api/generate?model=%s", baseUrl, model);

            // Use messages array format for latest Ollama API
            String jsonPayload = mapper.createObjectNode()
                    .putArray("messages")
                        .addObject()
                            .put("role", "user")
                            .put("content", prompt)
                    .toString();

            RequestBody body = RequestBody.create(
                    jsonPayload,
                    MediaType.parse("application/json; charset=utf-8")
            );

            Request request = new Request.Builder()
                    .url(url)
                    .post(body)
                    .build();

            try (Response response = client.newCall(request).execute()) {
                String respBody = response.body().string();

                if (!response.isSuccessful()) {
                    System.err.println("Ollama error: " + response.code() + " - " + respBody);
                    return null;
                }

                JsonNode root = mapper.readTree(respBody);
                // Latest Ollama returns: { "results": [ { "content": "..." } ] }
                if (root.has("results") && root.get("results").isArray() && root.get("results").size() > 0) {
                    JsonNode first = root.get("results").get(0);
                    if (first.has("content")) {
                        return first.get("content").asText();
                    }
                }

                return respBody; // fallback
            }

        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
    }
}
