package com.elbanna.qa.steps;

import com.elbanna.qa.clients.LendingApiClient;
import com.elbanna.qa.support.ScenarioContext;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.When;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Builds the loan application and calls the lending API. */
public class ApplicationSteps {

    private final ScenarioContext context;
    private final LendingApiClient api;

    public ApplicationSteps(ScenarioContext context, LendingApiClient api) {
        this.context = context;
        this.api = api;
    }

    @Given("a {string} employee applicant")
    public void anEmployeeApplicant(String employmentType) {
        Map<String, Object> application = context.application();
        application.put("nationalId", context.nationalId());
        application.put("age", 35);
        application.put("monthlyIncome", new BigDecimal("10000"));
        application.put("employmentType", employmentType);
        application.put("requestedAmount", new BigDecimal("50000"));
        application.put("tenorMonths", 24);
    }

    @Given("the applicant is {int} years old with a monthly income of {bigdecimal}")
    public void theApplicantIsYearsOldWithIncome(int age, BigDecimal monthlyIncome) {
        context.application().put("age", age);
        context.application().put("monthlyIncome", monthlyIncome);
    }

    @Given("the field {string} is set to {string}")
    public void theFieldIsSetTo(String field, String rawValue) {
        if ("(missing)".equals(rawValue)) {
            context.application().remove(field);
        } else {
            context.application().put(field, parse(rawValue));
        }
    }

    @When("the applicant requests {bigdecimal} over {int} months")
    public void theApplicantRequests(BigDecimal amount, int tenorMonths) {
        context.application().put("requestedAmount", amount);
        context.application().put("tenorMonths", tenorMonths);
        theApplicationIsSubmitted();
    }

    @When("the application is submitted")
    public void theApplicationIsSubmitted() {
        context.response(api.submitApplication(context.application()));
        context.submittedResponse(context.response());
    }

    @When("a malformed JSON body is submitted")
    public void aMalformedJsonBodyIsSubmitted() {
        context.response(api.submitRawBody("{\"nationalId\": \"1234567890\", \"age\": "));
    }

    @When("the decision is retrieved by its application id")
    public void theDecisionIsRetrievedById() {
        String applicationId = context.submittedResponse().jsonPath().getString("applicationId");
        context.response(api.getApplication(applicationId));
    }

    @When("an unknown application id is retrieved")
    public void anUnknownApplicationIdIsRetrieved() {
        context.response(api.getApplication(UUID.randomUUID().toString()));
    }

    /**
     * Example-table values: null, 'quoted text' -> JSON string, 123 -> integer, 12.5 -> decimal.
     */
    private static Object parse(String raw) {
        if ("null".equals(raw)) {
            return null;
        }
        if (raw.length() >= 2 && raw.startsWith("'") && raw.endsWith("'")) {
            return raw.substring(1, raw.length() - 1);
        }
        if (raw.matches("-?\\d+")) {
            return Long.parseLong(raw);
        }
        if (raw.matches("-?\\d+\\.\\d+")) {
            return new BigDecimal(raw);
        }
        return raw;
    }
}
