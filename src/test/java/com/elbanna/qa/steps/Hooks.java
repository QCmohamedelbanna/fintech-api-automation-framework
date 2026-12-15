package com.elbanna.qa.steps;

import com.elbanna.qa.support.TestEnvironment;
import io.cucumber.java.AfterAll;
import io.cucumber.java.Before;
import io.cucumber.java.BeforeAll;

import java.io.IOException;

public class Hooks {

    @BeforeAll
    public static void startEnvironment() throws IOException {
        TestEnvironment.start();
    }

    /** Idempotent safety net: start() is a no-op once the environment is running. */
    @Before(order = 0)
    public void ensureEnvironment() throws IOException {
        TestEnvironment.start();
    }

    @AfterAll
    public static void stopEnvironment() {
        TestEnvironment.stop();
    }
}
