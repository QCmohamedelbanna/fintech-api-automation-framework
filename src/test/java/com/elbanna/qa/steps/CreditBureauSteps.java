package com.elbanna.qa.steps;

import com.elbanna.qa.clients.CreditBureauStub;
import com.elbanna.qa.support.ScenarioContext;
import io.cucumber.datatable.DataTable;
import io.cucumber.java.en.Given;
import io.cucumber.java.en.Then;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Arranges and verifies the virtualised credit bureau. */
public class CreditBureauSteps {

    private final ScenarioContext context;
    private final CreditBureauStub bureau;

    public CreditBureauSteps(ScenarioContext context, CreditBureauStub bureau) {
        this.context = context;
        this.bureau = bureau;
    }

    @Given("the credit bureau reports a score of {int} with no active obligations")
    public void scoreWithNoObligations(int score) {
        bureau.reportFor(context.nationalId(), score, List.of());
    }

    @Given("the credit bureau reports a score of {int} with active obligations of {bigdecimal} per month")
    public void scoreWithObligations(int score, BigDecimal monthlyObligations) {
        bureau.reportFor(context.nationalId(), score,
                List.of(instrument("PERSONAL_LOAN", "ACTIVE", monthlyObligations)));
    }

    @Given("the credit bureau reports a score of {int} and these instruments:")
    public void scoreWithInstruments(int score, DataTable table) {
        List<Map<String, Object>> instruments = table.asMaps().stream()
                .map(row -> instrument(row.get("type"), row.get("status"), new BigDecimal(row.get("monthlyInstallment"))))
                .toList();
        bureau.reportFor(context.nationalId(), score, instruments);
    }

    @Given("the credit bureau has no record of the applicant")
    public void noRecord() {
        bureau.noRecordFor(context.nationalId());
    }

    @Given("the credit bureau is unavailable")
    public void unavailable() {
        bureau.unavailableFor(context.nationalId());
    }

    @Given("the credit bureau responds after {int} seconds")
    public void slowResponse(int seconds) {
        bureau.slowReportFor(context.nationalId(), 700, seconds * 1000);
    }

    @Then("the credit bureau was not called")
    public void bureauNotCalled() {
        assertThat(bureau.requestsFor(context.nationalId()))
                .as("credit bureau calls for %s", context.nationalId())
                .isZero();
    }

    @Then("the credit bureau was called once")
    public void bureauCalledOnce() {
        assertThat(bureau.requestsFor(context.nationalId()))
                .as("credit bureau calls for %s", context.nationalId())
                .isEqualTo(1);
    }

    private static Map<String, Object> instrument(String type, String status, BigDecimal monthlyInstallment) {
        Map<String, Object> instrument = new LinkedHashMap<>();
        instrument.put("type", type);
        instrument.put("status", status);
        instrument.put("monthlyInstallment", monthlyInstallment);
        return instrument;
    }
}
