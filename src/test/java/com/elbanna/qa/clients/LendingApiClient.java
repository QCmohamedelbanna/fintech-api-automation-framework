package com.elbanna.qa.clients;

import com.elbanna.qa.support.TestEnvironment;
import io.qameta.allure.restassured.AllureRestAssured;
import io.restassured.builder.RequestSpecBuilder;
import io.restassured.http.ContentType;
import io.restassured.response.Response;
import io.restassured.specification.RequestSpecification;

import java.util.Map;

import static io.restassured.RestAssured.given;

/** Thin API client: every request/response is attached to the Allure report. */
public class LendingApiClient {

    public static final String APPLICATIONS = "/api/v1/loan-applications";

    private RequestSpecification spec;

    private RequestSpecification spec() {
        if (spec == null) {
            spec = new RequestSpecBuilder()
                    .setBaseUri(TestEnvironment.apiBaseUrl())
                    .setContentType(ContentType.JSON)
                    .setAccept(ContentType.JSON)
                    .addFilter(new AllureRestAssured())
                    .build();
        }
        return spec;
    }

    public Response submitApplication(Map<String, Object> application) {
        return given(spec()).body(application).when().post(APPLICATIONS);
    }

    public Response submitRawBody(String rawBody) {
        return given(spec()).body(rawBody).when().post(APPLICATIONS);
    }

    public Response getApplication(String applicationId) {
        return given(spec()).when().get(APPLICATIONS + "/" + applicationId);
    }
}
