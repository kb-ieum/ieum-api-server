package com.kbieum.backend.conversation.message;

import jakarta.persistence.Converter;

@Converter(autoApply = true)
class MessageSenderConverter extends LowercaseEnumConverter<MessageSender> {
    MessageSenderConverter() {
        super(MessageSender.class);
    }
}
