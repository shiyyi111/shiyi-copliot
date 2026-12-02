package com.shiyi.domain.security.service;

import java.util.regex.Pattern;

/**
 * 输出脱敏：只影响展示/日志，不改落库原文。
 */
public final class Redactor {

    private static final Pattern[] PATTERNS = {
            Pattern.compile("(?i)(password\\s*[=:]\\s*)[^\\s,;]+"),
            Pattern.compile("(?i)(token\\s*[=:]\\s*)[^\\s,;]+"),
            Pattern.compile("(?i)(api[_-]?key\\s*[=:]\\s*)[^\\s,;]+"),
            Pattern.compile("(?i)(authorization\\s*:\\s*bearer\\s+)[^\\s,;]+"),
            Pattern.compile("sk-[A-Za-z0-9]{8,}")
    };

    private Redactor() {
    }

    public static String redact(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String result = text;
        for (int i = 0; i < PATTERNS.length; i++) {
            result = PATTERNS[i].matcher(result).replaceAll(i < 4 ? "$1***" : "sk-***");
        }
        return result;
    }
}