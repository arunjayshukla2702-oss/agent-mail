package com.bank.mail.shared.security;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.stereotype.Component;

/**
 * Transparently AES-GCM-encrypts an entity field at rest (§16.1). JPA instantiates
 * converters itself (not via Spring), so the {@link CryptoService} is obtained from
 * a statically-captured application context.
 */
@Converter
public class EncryptedStringConverter implements AttributeConverter<String, String> {

    private static volatile CryptoService crypto;

    @Component
    static class Initializer {
        @Autowired
        Initializer(ApplicationContext ctx) {
            EncryptedStringConverter.crypto = ctx.getBean(CryptoService.class);
        }
    }

    @Override
    public String convertToDatabaseColumn(String attribute) {
        return crypto == null ? attribute : crypto.encrypt(attribute);
    }

    @Override
    public String convertToEntityAttribute(String dbData) {
        return crypto == null ? dbData : crypto.decrypt(dbData);
    }
}
