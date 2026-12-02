package com.shiyi.test.security;

import com.shiyi.domain.security.service.Redactor;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * T-RED-001~003。
 */
public class RedactorTest {

    @Test
    public void should_redact_password_token_and_key() {
        String text = "password=abc123 token: xyz api_key=kkk sk-1234567890";
        String redacted = Redactor.redact(text);
        assertFalse(redacted.contains("abc123"));
        assertFalse(redacted.contains("xyz"));
        assertFalse(redacted.contains("kkk"));
        assertFalse(redacted.contains("sk-1234567890"));
    }

    @Test
    public void should_keep_normal_text() {
        assertEquals("df -h", Redactor.redact("df -h"));
    }
}