package com.qwenchat;

import java.util.List;

public record ChatDetail(
        Long id,
        String title,
        List<ChatMessageView> messages
) {
}
