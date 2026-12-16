package com.cgi.opspilot.platform.evidence;

import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/** Removes obvious secrets and personal data before anything is stored or sent to an AI model. */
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
        String t = JWT.matcher(text).replaceAll("[TOKEN]");
        t = BEARER.matcher(t).replaceAll("$1 [TOKEN]");
        t = KEY_VALUE.matcher(t).replaceAll("$1$2[MASKED]");
        t = EMAIL.matcher(t).replaceAll("[EMAIL]");
        t = IBAN.matcher(t).replaceAll("[IBAN]");
        t = LONG_NUMBER.matcher(t).replaceAll("[NUMBER]");
        t = IPV4.matcher(t).replaceAll("[IP]");
        return t;
    }
}
