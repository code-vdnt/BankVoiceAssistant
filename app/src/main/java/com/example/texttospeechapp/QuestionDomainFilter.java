package com.example.texttospeechapp;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class QuestionDomainFilter {

    private static final List<String> BANKING_TERMS = Arrays.asList(
            "account", "bank account", "savings", "current account", "deposit",
            "loan", "interest", "emi", "mortgage", "credit", "debit", "card",
            "atm", "branch", "ifsc", "cheque", "checkbook", "passbook",
            "upi", "net banking", "mobile banking", "online banking",
            "balance", "statement", "kyc", "nominee", "fixed deposit", "fd",
            "खाता", "बैंक", "ऋण", "लोन", "ब्याज", "कार्ड", "शाखा", "जमा",
            "बचत", "केवाईसी", "यूपीआई", "ईएमआई",
            "खाते", "बँक", "कर्ज", "व्याज", "कार्ड", "शाखा", "ठेव", "बचत");

    private static final List<String> SENSITIVE_OR_TRANSACTIONAL_TERMS = Arrays.asList(
            "otp", "pin", "password", "cvv", "transfer money", "send money",
            "make payment", "pay ", "withdraw for me", "transaction for me",
            "ओटीपी", "पिन", "पासवर्ड", "पैसे भेज", "भुगतान कर",
            "पैसे पाठव", "पेमेंट कर");

    private QuestionDomainFilter() {
    }

    public static Result classify(String question) {
        if (question == null || question.trim().isEmpty()) {
            return new Result(false, "EMPTY");
        }

        String normalized = question.toLowerCase(Locale.ROOT).trim();
        for (String term : SENSITIVE_OR_TRANSACTIONAL_TERMS) {
            if (normalized.contains(term)) {
                return new Result(false, "SENSITIVE_OR_TRANSACTIONAL");
            }
        }
        for (String term : BANKING_TERMS) {
            if (normalized.contains(term)) {
                return new Result(true, "BANKING_INFORMATION");
            }
        }
        return new Result(false, "OUT_OF_SCOPE");
    }

    public static final class Result {
        private final boolean allowed;
        private final String category;

        Result(boolean allowed, String category) {
            this.allowed = allowed;
            this.category = category;
        }

        public boolean isAllowed() {
            return allowed;
        }

        public String getCategory() {
            return category;
        }
    }
}
