package com.kbieum.backend.conversation.message;

import jakarta.persistence.Converter;

@Converter(autoApply = true)
class MessageTriggerConverter extends LowercaseEnumConverter<MessageTrigger> {
    MessageTriggerConverter() {
        super(MessageTrigger.class);
    }
}
