package com.qwenchat;

import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;

@Service
public class ChatPersistenceService {

    private final AppUserRepository userRepository;
    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final ChatDocumentRepository documentRepository;

    public ChatPersistenceService(
            AppUserRepository userRepository,
            ChatSessionRepository sessionRepository,
            ChatMessageRepository messageRepository,
            ChatDocumentRepository documentRepository
    ) {
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.documentRepository = documentRepository;
    }

    @Transactional
    public AppUser syncUser(OidcUser oidcUser) {
        String entraOid = oidcUser.getSubject();
        Instant now = Instant.now();

        AppUser user = userRepository.findByEntraOid(entraOid)
                .orElseGet(() -> {
                    AppUser newUser = new AppUser();
                    newUser.setEntraOid(entraOid);
                    newUser.setCreatedAt(now);
                    return newUser;
                });

        user.setTenantId(valueOrFallback(oidcUser.getClaimAsString("tid"), "unknown"));
        String email = valueOrFallback(resolveEmail(oidcUser), oidcUser.getSubject());
        user.setEmail(email);
        user.setDisplayName(valueOrFallback(oidcUser.getFullName(), email));
        user.setUpdatedAt(now);

        return userRepository.save(user);
    }

    @Transactional
    public ChatSession saveExchange(
            OidcUser oidcUser,
            Long sessionId,
            String userMessage,
            String assistantResponse,
            List<MultipartFile> documents
    ) {
        AppUser user = syncUser(oidcUser);
        Instant now = Instant.now();

        ChatSession session = findOrCreateSession(user, sessionId, userMessage, documents, now);
        session.setUpdatedAt(now);
        session = sessionRepository.save(session);

        saveMessage(session, "USER", userMessage, now);
        saveMessage(session, "ASSISTANT", assistantResponse, Instant.now());
        saveDocuments(session, documents);

        return session;
    }

    @Transactional
    public List<ChatSummary> listChats(OidcUser oidcUser) {
        AppUser user = syncUser(oidcUser);

        return sessionRepository.findTop20ByUserOrderByUpdatedAtDesc(user)
                .stream()
                .map(session -> new ChatSummary(session.getId(), session.getTitle(), session.getUpdatedAt()))
                .toList();
    }

    @Transactional
    public ChatDetail getChat(OidcUser oidcUser, Long sessionId) {
        AppUser user = syncUser(oidcUser);
        ChatSession session = sessionRepository.findByIdAndUser(sessionId, user)
                .orElseThrow(() -> new IllegalArgumentException("Chat no encontrado."));

        List<ChatMessageView> messages = messageRepository.findBySessionOrderByCreatedAtAsc(session)
                .stream()
                .map(message -> new ChatMessageView(message.getRole(), message.getContent(), message.getCreatedAt()))
                .toList();

        return new ChatDetail(session.getId(), session.getTitle(), messages);
    }

    @Transactional
    public void deleteChat(OidcUser oidcUser, Long sessionId) {
        AppUser user = syncUser(oidcUser);
        ChatSession session = sessionRepository.findByIdAndUser(sessionId, user)
                .orElseThrow(() -> new IllegalArgumentException("Chat no encontrado."));

        documentRepository.deleteBySession(session);
        messageRepository.deleteBySession(session);
        sessionRepository.delete(session);
    }

    private ChatSession findOrCreateSession(
            AppUser user,
            Long sessionId,
            String userMessage,
            List<MultipartFile> documents,
            Instant now
    ) {
        if (sessionId != null) {
            return sessionRepository.findByIdAndUser(sessionId, user)
                    .orElseThrow(() -> new IllegalArgumentException("Chat no encontrado."));
        }

        ChatSession session = new ChatSession();
        session.setUser(user);
        session.setTitle(buildTitle(userMessage, documents));
        session.setCreatedAt(now);
        return session;
    }

    private void saveMessage(ChatSession session, String role, String content, Instant createdAt) {
        ChatMessage message = new ChatMessage();
        message.setSession(session);
        message.setRole(role);
        message.setContent(content == null || content.isBlank() ? "[Sin texto]" : content);
        message.setCreatedAt(createdAt);
        messageRepository.save(message);
    }

    private void saveDocuments(ChatSession session, List<MultipartFile> documents) {
        if (documents == null || documents.isEmpty()) {
            return;
        }

        Instant now = Instant.now();

        for (MultipartFile document : documents) {
            if (document == null || document.isEmpty()) {
                continue;
            }

            ChatDocument chatDocument = new ChatDocument();
            chatDocument.setSession(session);
            chatDocument.setFileName(document.getOriginalFilename());
            chatDocument.setContentType(document.getContentType());
            chatDocument.setFileSize(document.getSize());
            chatDocument.setCreatedAt(now);
            documentRepository.save(chatDocument);
        }
    }

    private String resolveEmail(OidcUser oidcUser) {
        String email = oidcUser.getEmail();
        if (email != null && !email.isBlank()) {
            return email;
        }

        return oidcUser.getClaimAsString("preferred_username");
    }

    private String buildTitle(String message, List<MultipartFile> documents) {
        if (message != null && !message.isBlank()) {
            String normalized = message.replaceAll("\\s+", " ").trim();
            return normalized.length() <= 80 ? normalized : normalized.substring(0, 80);
        }

        int count = documents == null ? 0 : documents.size();
        return count == 1 ? "Analisis de documento" : "Analisis de " + count + " documentos";
    }

    private String valueOrFallback(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
