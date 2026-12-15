package com.elbanna.qa.steps;

import com.elbanna.qa.clients.LendingApiClient;
import com.elbanna.qa.support.ScenarioContext;
import io.cucumber.java.en.Then;
import io.restassured.path.json.JsonPath;
import io.restassured.path.json.config.JsonPathConfig;
import io.restassured.response.Response;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static io.restassured.module.jsv.JsonSchemaValidator.matchesJsonSchemaInClasspath;
import static org.assertj.core.api.Assertions.assertThat;

/** Assertions on the lending API responses. */
public class ResponseSteps {

    private static final JsonPathConfig DECIMALS =
            JsonPathConfig.jsonPathConfig().numberReturnType(JsonPathConfig.NumberReturnType.BIG_DECIMAL);

    private final ScenarioContext context;

    public ResponseSteps(ScenarioContext context) {
        this.context = context;
    }

    @Then("the response status is {int}")
    public void theResponseStatusIs(int status) {
        assertThat(response().statusCode())
                .as("HTTP status. Body: %s", response().asString())
                .isEqualTo(status);
    }

    @Then("the decision is {string}")
    public void theDecisionIs(String decision) {
        theResponseStatusIs(201);
        assertThat(json().getString("decision")).as("decision").isEqualTo(decision);
    }

    @Then("the decision reasons are {string}")
    public void theDecisionReasonsAre(String commaSeparated) {
        List<String> expected = Arrays.stream(commaSeparated.split(","))
                .map(String::trim)
                .filter(reason -> !reason.isEmpty())
                .toList();
        assertThat(json().getList("reasons", String.class)).as("reasons").containsExactlyElementsOf(expected);
    }

    @Then("the monthly installment is {bigdecimal}")
    public void theMonthlyInstallmentIs(BigDecimal expected) {
        assertDecimal("monthlyInstallment", expected);
    }

    @Then("the DBR is {bigdecimal}")
    public void theDbrIs(BigDecimal expected) {
        assertDecimal("dbr", expected);
    }

    @Then("the approved amount is {bigdecimal}")
    public void theApprovedAmountIs(BigDecimal expected) {
        assertDecimal("approvedAmount", expected);
    }

    @Then("the applicable DBR limit is {bigdecimal}")
    public void theApplicableDbrLimitIs(BigDecimal expected) {
        assertDecimal("maxDbr", expected);
    }

    @Then("the existing obligations are {bigdecimal}")
    public void theExistingObligationsAre(BigDecimal expected) {
        assertDecimal("existingObligations", expected);
    }

    @Then("the bureau score in the response is {int}")
    public void theBureauScoreIs(int expected) {
        assertDecimal("bureauScore", BigDecimal.valueOf(expected));
    }

    @Then("no amount is approved")
    public void noAmountIsApproved() {
        assertThat(json().<Object>get("approvedAmount")).as("approvedAmount").isNull();
        assertThat(json().<Object>get("monthlyInstallment")).as("monthlyInstallment").isNull();
    }

    @Then("the response matches the {string} schema")
    public void theResponseMatchesTheSchema(String schemaFile) {
        response().then().assertThat().body(matchesJsonSchemaInClasspath("schemas/" + schemaFile));
    }

    @Then("the response has a Location header for the new application")
    public void theResponseHasALocationHeader() {
        assertThat(response().getHeader("Location"))
                .isEqualTo(LendingApiClient.APPLICATIONS + "/" + json().getString("applicationId"));
    }

    @Then("the error is {string}")
    public void theErrorIs(String error) {
        assertThat(json().getString("error")).as("error").isEqualTo(error);
    }

    @Then("the error contains a violation of {string} with code {string}")
    public void theErrorContainsAViolation(String field, String code) {
        List<Map<String, String>> violations = json().getList("violations");
        assertThat(violations).as("violations").contains(Map.of("field", field, "code", code));
    }

    @Then("the retrieved decision matches the submitted one")
    public void theRetrievedDecisionMatches() {
        Map<String, Object> submitted = context.submittedResponse().jsonPath(DECIMALS).getMap("$");
        Map<String, Object> retrieved = json().getMap("$");
        assertThat(retrieved).isEqualTo(submitted);
    }

    private void assertDecimal(String path, BigDecimal expected) {
        Object actual = json().get(path);
        assertThat(actual).as("%s in %s", path, response().asString()).isNotNull();
        assertThat(new BigDecimal(actual.toString())).as(path).isEqualByComparingTo(expected);
    }

    private Response response() {
        return context.response();
    }

    private JsonPath json() {
        return response().jsonPath(DECIMALS);
    }
}
