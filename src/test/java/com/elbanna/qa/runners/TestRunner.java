package com.elbanna.qa.runners;

import io.cucumber.testng.AbstractTestNGCucumberTests;
import io.cucumber.testng.CucumberOptions;
import org.testng.annotations.DataProvider;

/**
 * Runs every scenario as a TestNG data-provider row, in parallel.
 * Thread count: -Dthreads=N (see pom.xml). Tag filter: -Dcucumber.filter.tags="@smoke".
 */
@CucumberOptions(
        features = "src/test/resources/features",
        glue = "com.elbanna.qa.steps",
        plugin = {
                "pretty",
                "summary",
                "html:target/cucumber-report.html",
                "json:target/cucumber.json",
                "io.qameta.allure.cucumber7jvm.AllureCucumber7Jvm"
        })
public class TestRunner extends AbstractTestNGCucumberTests {

    @Override
    @DataProvider(parallel = true)
    public Object[][] scenarios() {
        return super.scenarios();
    }
}
