package com.qwenchat;

import java.time.Instant;

public record ChatMessageView(
        String role,
        String content,
        Instant createdAt
) {
}
