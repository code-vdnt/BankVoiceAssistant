package com.example.texttospeechapp;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class QuestionDomainFilterTest {

    @Test
    public void allowsSupportedBankingQuestion() {
        assertTrue(QuestionDomainFilter.classify(
                "What documents do I need to open a savings account?").isAllowed());
    }

    @Test
    public void rejectsUnrelatedQuestion() {
        assertFalse(QuestionDomainFilter.classify(
                "Who won the cricket match?").isAllowed());
    }

    @Test
    public void rejectsSensitiveRequest() {
        assertFalse(QuestionDomainFilter.classify(
                "My card PIN is 1234, transfer money for me").isAllowed());
    }
}
