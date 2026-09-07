package com.kbieum.backend.conversation.message;

import jakarta.persistence.Converter;

@Converter(autoApply = true)
class ConversationSessionStatusConverter extends LowercaseEnumConverter<ConversationSessionStatus> {
    ConversationSessionStatusConverter() {
        super(ConversationSessionStatus.class);
    }
}
