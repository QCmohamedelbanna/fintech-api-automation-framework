package com.elbanna.lending;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/** Field-level validation of the loan application payload. */
final class RequestValidator {

    record Violation(String field, String code) { }

    private static final Pattern NATIONAL_ID = Pattern.compile("^[12]\\d{9}$");
    private static final Set<String> EMPLOYMENT_TYPES = Set.of("GOVERNMENT", "PRIVATE", "SELF_EMPLOYED");

    private RequestValidator() { }

    static List<Violation> validate(JsonNode body) {
        List<Violation> violations = new ArrayList<>();

        JsonNode nationalId = body.get("nationalId");
        if (isMissing(nationalId)) {
            violations.add(new Violation("nationalId", "REQUIRED"));
        } else if (!nationalId.isTextual() || !NATIONAL_ID.matcher(nationalId.asText()).matches()) {
            violations.add(new Violation("nationalId", "INVALID_FORMAT"));
        }

        integer(body, "age", 18, 100, violations);
        decimal(body, "monthlyIncome", new BigDecimal("0.01"), null, violations);

        JsonNode employment = body.get("employmentType");
        if (isMissing(employment)) {
            violations.add(new Violation("employmentType", "REQUIRED"));
        } else if (!employment.isTextual() || !EMPLOYMENT_TYPES.contains(employment.asText())) {
            violations.add(new Violation("employmentType", "INVALID_FORMAT"));
        }

        decimal(body, "requestedAmount", new BigDecimal("5000"), new BigDecimal("300000"), violations);
        integer(body, "tenorMonths", 6, 60, violations);
        return violations;
    }

    private static boolean isMissing(JsonNode node) {
        return node == null || node.isNull() || node.isMissingNode();
    }

    private static void integer(JsonNode body, String field, int min, int max, List<Violation> violations) {
        JsonNode node = body.get(field);
        if (isMissing(node)) {
            violations.add(new Violation(field, "REQUIRED"));
        } else if (!node.isIntegralNumber() || !node.canConvertToInt()) {
            violations.add(new Violation(field, "INVALID_FORMAT"));
        } else if (node.intValue() < min || node.intValue() > max) {
            violations.add(new Violation(field, "OUT_OF_RANGE"));
        }
    }

    private static void decimal(JsonNode body, String field, BigDecimal min, BigDecimal max, List<Violation> violations) {
        JsonNode node = body.get(field);
        if (isMissing(node)) {
            violations.add(new Violation(field, "REQUIRED"));
        } else if (!node.isNumber()) {
            violations.add(new Violation(field, "INVALID_FORMAT"));
        } else {
            BigDecimal value = node.decimalValue();
            if (value.compareTo(min) < 0 || (max != null && value.compareTo(max) > 0)) {
                violations.add(new Violation(field, "OUT_OF_RANGE"));
            }
        }
    }
}
