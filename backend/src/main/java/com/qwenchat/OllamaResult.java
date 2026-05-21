package com.qwenchat;

public record OllamaResult(
        String content,
        long requestMillis,
        Long ollamaTotalMillis,
        Long loadMillis,
        Long promptEvalMillis,
        Long evalMillis,
        Integer promptTokens,
        Integer responseTokens
) {
    public String summary() {
        if (ollamaTotalMillis == null) {
            return "Ollama " + formatMillis(requestMillis);
        }

        StringBuilder builder = new StringBuilder("Ollama ")
                .append(formatMillis(ollamaTotalMillis));

        if (responseTokens != null && evalMillis != null && evalMillis > 0) {
            double tokensPerSecond = responseTokens / (evalMillis / 1000.0);
            builder.append(" | ")
                    .append(String.format("%.1f", tokensPerSecond))
                    .append(" tok/s");
        }

        return builder.toString();
    }

    private static String formatMillis(long millis) {
        if (millis < 1000) {
            return millis + "ms";
        }
        return String.format("%.1fs", millis / 1000.0);
    }
}
