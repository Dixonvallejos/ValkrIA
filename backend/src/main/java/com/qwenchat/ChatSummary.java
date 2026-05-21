package com.qwenchat;

import java.time.Instant;

public record ChatSummary(
        Long id,
        String title,
        Instant updatedAt
) {
}
