package com.elbanna.lending;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/**
 * Reference credit policy used as the system under test.
 * <p>
 * The rules are illustrative and intentionally simple, but they follow the same shape as a real
 * consumer-lending decision engine: knock-out rules, credit-bureau rules, then affordability (DBR).
 */
public final class DecisionEngine {

    public enum Outcome { APPROVED, COUNTER_OFFER, REFER, REJECTED }

    public record LoanApplication(String nationalId, int age, BigDecimal monthlyIncome, String employmentType,
                                  BigDecimal requestedAmount, int tenorMonths) { }

    public record Decision(Outcome outcome, List<String> reasons, Integer bureauScore, BigDecimal existingObligations,
                           BigDecimal maxDbr, BigDecimal approvedAmount, BigDecimal monthlyInstallment, BigDecimal dbr) {

        static Decision of(Outcome outcome, List<String> reasons) {
            return new Decision(outcome, List.copyOf(reasons), null, null, null, null, null, null);
        }

        Decision withScore(int score) {
            return new Decision(outcome, reasons, score, existingObligations, maxDbr, approvedAmount, monthlyInstallment, dbr);
        }
    }

    static final int MIN_AGE = 21;
    static final int MAX_AGE = 60;
    static final int REJECT_SCORE_BELOW = 550;
    static final int REFER_SCORE_BELOW = 620;
    static final BigDecimal MIN_MONTHLY_INCOME = new BigDecimal("4000");
    static final BigDecimal HIGH_INCOME_THRESHOLD = new BigDecimal("15000");
    static final BigDecimal STANDARD_DBR_LIMIT = new BigDecimal("0.33");
    static final BigDecimal HIGH_INCOME_DBR_LIMIT = new BigDecimal("0.45");
    static final BigDecimal MIN_LOAN_AMOUNT = new BigDecimal("5000");
    static final BigDecimal ANNUAL_FLAT_RATE = new BigDecimal("0.08");

    private static final BigDecimal TWELVE = BigDecimal.valueOf(12);
    private static final BigDecimal THOUSAND = BigDecimal.valueOf(1000);

    private final BureauClient bureau;

    public DecisionEngine(BureauClient bureau) {
        this.bureau = bureau;
    }

    public Decision decide(LoanApplication app) {
        // 1. Knock-out rules: checked before any paid bureau call
        List<String> knockOuts = new ArrayList<>();
        if (app.age() < MIN_AGE || app.age() > MAX_AGE) {
            knockOuts.add("AGE_OUT_OF_RANGE");
        }
        if (app.monthlyIncome().compareTo(MIN_MONTHLY_INCOME) < 0) {
            knockOuts.add("INCOME_BELOW_MINIMUM");
        }
        if (!knockOuts.isEmpty()) {
            return Decision.of(Outcome.REJECTED, knockOuts);
        }

        // 2. Credit bureau rules
        BureauClient.Result result = bureau.fetchReport(app.nationalId());
        if (result.status() == BureauClient.Status.UNAVAILABLE) {
            return Decision.of(Outcome.REFER, List.of("BUREAU_UNAVAILABLE"));
        }
        if (result.status() == BureauClient.Status.NOT_FOUND) {
            return Decision.of(Outcome.REFER, List.of("NO_CREDIT_HISTORY"));
        }

        BureauClient.BureauReport report = result.report();
        List<String> creditReasons = new ArrayList<>();
        if (report.instruments().stream().anyMatch(i -> "DEFAULTED".equals(i.status()))) {
            creditReasons.add("ACTIVE_DEFAULT");
        }
        if (report.score() < REJECT_SCORE_BELOW) {
            creditReasons.add("LOW_CREDIT_SCORE");
        }
        if (!creditReasons.isEmpty()) {
            return Decision.of(Outcome.REJECTED, creditReasons).withScore(report.score());
        }
        if (report.score() < REFER_SCORE_BELOW) {
            return Decision.of(Outcome.REFER, List.of("MANUAL_REVIEW_SCORE")).withScore(report.score());
        }

        // 3. Affordability
        return affordability(app, report);
    }

    private Decision affordability(LoanApplication app, BureauClient.BureauReport report) {
        BigDecimal income = app.monthlyIncome();
        BigDecimal existing = report.instruments().stream()
                .filter(i -> "ACTIVE".equals(i.status()))
                .map(BureauClient.Instrument::monthlyInstallment)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal limit = income.compareTo(HIGH_INCOME_THRESHOLD) > 0 ? HIGH_INCOME_DBR_LIMIT : STANDARD_DBR_LIMIT;
        int score = report.score();

        BigDecimal requestedInstallment = installment(app.requestedAmount(), app.tenorMonths());
        BigDecimal requestedDbr = dbr(existing, requestedInstallment, income);
        if (requestedDbr.compareTo(limit) <= 0) {
            return new Decision(Outcome.APPROVED, List.of(), score, existing, limit,
                    app.requestedAmount().setScale(2, RoundingMode.HALF_UP), requestedInstallment, requestedDbr);
        }

        BigDecimal maxInstallment = limit.multiply(income).subtract(existing);
        BigDecimal counterAmount = maxInstallment.signum() <= 0
                ? BigDecimal.ZERO
                : maxAffordableAmount(maxInstallment, app.tenorMonths());
        if (counterAmount.compareTo(MIN_LOAN_AMOUNT) < 0) {
            return new Decision(Outcome.REJECTED, List.of("INSUFFICIENT_AFFORDABILITY"), score, existing, limit,
                    null, null, requestedDbr);
        }

        BigDecimal counterInstallment = installment(counterAmount, app.tenorMonths());
        return new Decision(Outcome.COUNTER_OFFER, List.of("DBR_LIMIT_EXCEEDED"), score, existing, limit,
                counterAmount.setScale(2, RoundingMode.HALF_UP), counterInstallment, dbr(existing, counterInstallment, income));
    }

    /** Flat-rate installment: (amount + amount x rate x tenor / 12) / tenor, rounded to 2 decimals. */
    static BigDecimal installment(BigDecimal amount, int tenorMonths) {
        BigDecimal tenor = BigDecimal.valueOf(tenorMonths);
        BigDecimal interest = amount.multiply(ANNUAL_FLAT_RATE).multiply(tenor).divide(TWELVE, 2, RoundingMode.HALF_UP);
        return amount.add(interest).divide(tenor, 2, RoundingMode.HALF_UP);
    }

    /** Debt burden ratio rounded to 4 decimals. */
    static BigDecimal dbr(BigDecimal existingObligations, BigDecimal newInstallment, BigDecimal income) {
        return existingObligations.add(newInstallment).divide(income, 4, RoundingMode.HALF_UP);
    }

    /** Largest principal whose installment fits the budget, rounded down to the nearest 1,000. */
    static BigDecimal maxAffordableAmount(BigDecimal maxInstallment, int tenorMonths) {
        BigDecimal tenor = BigDecimal.valueOf(tenorMonths);
        BigDecimal factorTimesTwelve = TWELVE.add(ANNUAL_FLAT_RATE.multiply(tenor));
        BigDecimal raw = maxInstallment.multiply(tenor).multiply(TWELVE).divide(factorTimesTwelve, 2, RoundingMode.FLOOR);
        return raw.divide(THOUSAND, 0, RoundingMode.FLOOR).multiply(THOUSAND);
    }
}
