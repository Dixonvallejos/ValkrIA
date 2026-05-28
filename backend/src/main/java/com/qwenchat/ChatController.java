package com.qwenchat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final OllamaService ollamaService;
    private final DocumentTextExtractor documentTextExtractor;
    private final ChatPersistenceService chatPersistenceService;

    public ChatController(
            OllamaService ollamaService,
            DocumentTextExtractor documentTextExtractor,
            ChatPersistenceService chatPersistenceService
    ) {
        this.ollamaService = ollamaService;
        this.documentTextExtractor = documentTextExtractor;
        this.chatPersistenceService = chatPersistenceService;
    }

    @GetMapping("/api/chats")
    public List<ChatSummary> chats(@AuthenticationPrincipal OidcUser user) {
        return chatPersistenceService.listChats(user);
    }

    @GetMapping("/api/keepalive")
    public Map<String, String> keepAlive(@AuthenticationPrincipal OidcUser user) {
        return Map.of(
                "status", "ok",
                "user", user == null ? "unknown" : user.getSubject()
        );
    }

    @GetMapping("/api/chats/{id}")
    public ResponseEntity<ChatDetail> chatDetail(
            @AuthenticationPrincipal OidcUser user,
            @PathVariable("id") Long id
    ) {
        try {
            return ResponseEntity.ok(chatPersistenceService.getChat(user, id));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping("/api/chats/{id}")
    public ResponseEntity<Void> deleteChat(
            @AuthenticationPrincipal OidcUser user,
            @PathVariable("id") Long id
    ) {
        try {
            chatPersistenceService.deleteChat(user, id);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @PostMapping("/api/chat")
    public Map<String, String> chat(
            @AuthenticationPrincipal OidcUser user,
            @RequestParam(value = "sessionId", required = false) Long sessionId,
            @RequestParam(value = "incognito", defaultValue = "false") boolean incognito,
            @RequestParam("message") String message,
            @RequestParam(value = "documents", required = false) List<MultipartFile> documents
    ) {
        long startedAt = System.nanoTime();
        long extractMillis = 0;
        long ollamaMillis = 0;
        long saveMillis = 0;

        try {
            long extractStartedAt = System.nanoTime();
            String documentText = documentTextExtractor.extract(documents);
            extractMillis = elapsedMillis(extractStartedAt);

            String prompt = buildPrompt(message, documentText);

            long ollamaStartedAt = System.nanoTime();
            OllamaResult ollamaResult = ollamaService.ask(prompt);
            ollamaMillis = elapsedMillis(ollamaStartedAt);

            ChatSession session = null;
            if (!incognito) {
                long saveStartedAt = System.nanoTime();
                session = chatPersistenceService.saveExchange(user, sessionId, message, ollamaResult.content(), documents);
                saveMillis = elapsedMillis(saveStartedAt);
            }

            long totalMillis = elapsedMillis(startedAt);
            log.info(
                    "Chat timings user={} incognito={} files={} promptChars={} extractMs={} ollamaHttpMs={} ollamaTotalMs={} loadMs={} promptEvalMs={} evalMs={} promptTokens={} responseTokens={} saveMs={} totalMs={}",
                    user.getEmail(),
                    incognito,
                    documents == null ? 0 : documents.size(),
                    prompt.length(),
                    extractMillis,
                    ollamaMillis,
                    ollamaResult.ollamaTotalMillis(),
                    ollamaResult.loadMillis(),
                    ollamaResult.promptEvalMillis(),
                    ollamaResult.evalMillis(),
                    ollamaResult.promptTokens(),
                    ollamaResult.responseTokens(),
                    saveMillis,
                    totalMillis
            );

            return Map.of(
                    "response", ollamaResult.content(),
                    "sessionId", session == null ? "" : session.getId().toString(),
                    "timing", buildTimingSummary(totalMillis, extractMillis, ollamaResult, saveMillis, incognito)
            );
        } catch (Exception e) {
            log.warn(
                    "Chat failed user={} sessionId={} extractMs={} ollamaMs={} saveMs={} totalMs={}",
                    user == null ? "unknown" : user.getEmail(),
                    sessionId,
                    extractMillis,
                    ollamaMillis,
                    saveMillis,
                    elapsedMillis(startedAt),
                    e
            );
            return Map.of(
                    "response", "No se pudo completar la consulta: " + e.getMessage(),
                    "sessionId", sessionId == null ? "" : sessionId.toString()
            );
        }
    }

    private String buildPrompt(String message, String documentText) {
        if (documentText == null || documentText.isBlank()) {
            return message;
        }

        return """
                Responde usando el mensaje del usuario y el contenido de los documentos adjuntos.
                Si el documento no contiene informacion suficiente, dilo con claridad.

                Mensaje del usuario:
                %s

                Contenido de documentos:
                %s
                """.formatted(message, documentText);
    }

    private String buildTimingSummary(
            long totalMillis,
            long extractMillis,
            OllamaResult ollamaResult,
            long saveMillis,
            boolean incognito
    ) {
        return "Total " + formatMillis(totalMillis)
                + " | Docs " + formatMillis(extractMillis)
                + " | " + ollamaResult.summary()
                + " | " + (incognito ? "Incognito sin guardar" : "DB " + formatMillis(saveMillis));
    }

    private long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    private String formatMillis(long millis) {
        if (millis < 1000) {
            return millis + "ms";
        }
        return String.format("%.1fs", millis / 1000.0);
    }
}
