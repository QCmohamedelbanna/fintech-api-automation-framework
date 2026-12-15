package com.elbanna.qa.support;

import com.elbanna.lending.LendingApiServer;
import com.github.tomakehurst.wiremock.WireMockServer;

import java.io.IOException;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

/**
 * Starts the virtualised credit bureau (WireMock) and the lending API once per test run.
 * Scenarios run in parallel safely because every scenario uses its own national ID,
 * so bureau stubs never collide.
 */
public final class TestEnvironment {

    private static WireMockServer bureau;
    private static LendingApiServer lendingApi;
    private static String apiBaseUrl;

    private TestEnvironment() { }

    public static synchronized void start() throws IOException {
        if (bureau != null) {
            return;
        }
        bureau = new WireMockServer(options().dynamicPort());
        bureau.start();

        String external = Config.get("lending.base.url", "");
        if (external.isBlank()) {
            lendingApi = new LendingApiServer(0, bureau.baseUrl()).start();
            apiBaseUrl = lendingApi.baseUrl();
        } else {
            apiBaseUrl = external;
        }
    }

    public static synchronized void stop() {
        if (lendingApi != null) {
            lendingApi.close();
            lendingApi = null;
        }
        if (bureau != null) {
            bureau.stop();
            bureau = null;
        }
    }

    public static String apiBaseUrl() {
        return apiBaseUrl;
    }

    public static WireMockServer bureau() {
        return bureau;
    }
}
