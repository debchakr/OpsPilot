package com.cgi.opspilot.platform.evidence.internal;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

@Component
public class SensitiveDataMasker {

    private static final Pattern JWT = Pattern.compile("eyJ[\\w-]{5,}\\.[\\w-]{5,}\\.[\\w-]{5,}");
    private static final Pattern BEARER = Pattern.compile("(?i)(bearer|basic)\\s+[A-Za-z0-9._~+/=-]{8,}");
    private static final Pattern KEY_VALUE = Pattern.compile(
            "(?i)(password|passwd|pwd|secret|token|api[-_]?key|authorization)(\"?\\s*[:=]\\s*\"?)[^\\s\",;&}]+");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(\\.[\\w-]+)+");
    private static final Pattern IBAN = Pattern.compile("\\b[A-Z]{2}\\d{2}(?:\\s?[A-Z0-9]{4}){3,7}(?:\\s?[A-Z0-9]{1,4})?\\b");
    private static final Pattern LONG_NUMBER = Pattern.compile("\\b\\d(?:[ -]?\\d){11,18}\\b");
    private static final Pattern IPV4 = Pattern.compile("\\b(?:\\d{1,3}\\.){3}\\d{1,3}\\b");

    public String mask(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        String maskedText = JWT.matcher(text).replaceAll("[TOKEN]");
        maskedText = BEARER.matcher(maskedText).replaceAll("$1 [TOKEN]");
        maskedText = KEY_VALUE.matcher(maskedText).replaceAll("$1$2[MASKED]");
        maskedText = EMAIL.matcher(maskedText).replaceAll("[EMAIL]");
        maskedText = IBAN.matcher(maskedText).replaceAll("[IBAN]");
        maskedText = LONG_NUMBER.matcher(maskedText).replaceAll("[NUMBER]");
        maskedText = IPV4.matcher(maskedText).replaceAll("[IP]");
        return maskedText;
    }
}
