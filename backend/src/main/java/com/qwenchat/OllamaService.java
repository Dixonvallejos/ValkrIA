package com.qwenchat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class OllamaService {

    private final String ollamaUrl;
    private final String model;
    private final RestTemplate restTemplate;

    public OllamaService(
            @Value("${ollama.url}") String ollamaUrl,
            @Value("${ollama.model}") String model
    ) {
        this.ollamaUrl = ollamaUrl;
        this.model = model;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(10_000);
        requestFactory.setReadTimeout(300_000);
        this.restTemplate = new RestTemplate(requestFactory);
    }

    public OllamaResult ask(String message) {
        Map<String, Object> userMessage = new HashMap<>();
        userMessage.put("role", "user");
        userMessage.put("content", message);

        Map<String, Object> payload = new HashMap<>();
        payload.put("model", model);
        payload.put("messages", List.of(userMessage));
        payload.put("stream", false);

        long startedAt = System.nanoTime();
        Map response = restTemplate.postForObject(ollamaUrl, payload, Map.class);
        long requestMillis = elapsedMillis(startedAt);

        if (response == null || !response.containsKey("message")) {
            return new OllamaResult(
                    "No se recibio respuesta de Ollama.",
                    requestMillis,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null
            );
        }

        Map messageObj = (Map) response.get("message");
        Object content = messageObj.get("content");

        return new OllamaResult(
                content == null ? "Ollama respondio sin contenido." : content.toString(),
                requestMillis,
                nanosToMillis(response.get("total_duration")),
                nanosToMillis(response.get("load_duration")),
                nanosToMillis(response.get("prompt_eval_duration")),
                nanosToMillis(response.get("eval_duration")),
                toInteger(response.get("prompt_eval_count")),
                toInteger(response.get("eval_count"))
        );
    }

    private long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    private Long nanosToMillis(Object value) {
        if (!(value instanceof Number number)) {
            return null;
        }
        return number.longValue() / 1_000_000;
    }

    private Integer toInteger(Object value) {
        if (!(value instanceof Number number)) {
            return null;
        }
        return number.intValue();
    }
}
