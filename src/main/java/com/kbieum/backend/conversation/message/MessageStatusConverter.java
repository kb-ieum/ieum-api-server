package com.kbieum.backend.conversation.message;

import jakarta.persistence.Converter;

@Converter(autoApply = true)
class MessageStatusConverter extends LowercaseEnumConverter<MessageStatus> {
    MessageStatusConverter() {
        super(MessageStatus.class);
    }
}
