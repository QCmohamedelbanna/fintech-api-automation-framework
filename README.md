<h1 align="center">FinTech API Automation Framework</h1>

<p align="center">
  BDD API test automation for a consumer-lending <b>credit decision engine</b><br/>
  Java · Rest Assured · Cucumber · TestNG · WireMock · Allure · GitHub Actions
</p>

<p align="center">
  <a href="https://github.com/QCmohamedelbanna/fintech-api-automation-framework/actions/workflows/api-tests.yml"><img src="https://github.com/QCmohamedelbanna/fintech-api-automation-framework/actions/workflows/api-tests.yml/badge.svg" alt="API Tests"/></a>
  <a href="https://qcmohamedelbanna.github.io/fintech-api-automation-framework/"><img src="https://img.shields.io/badge/Allure-live%20report-orange?logo=qameta" alt="Allure report"/></a>
  <img src="https://img.shields.io/badge/Java-17-007396?logo=openjdk" alt="Java 17"/>
  <img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT"/>
</p>

<p align="center">
  <a href="https://qcmohamedelbanna.github.io/fintech-api-automation-framework/"><b>📊 Open the latest test report</b></a>
</p>

---

## Why this project

Lending platforms live or die by their decision rules. A single wrong boundary
(an age limit, a DBR threshold, a forgotten BNPL commitment) can approve a loan
that should have been declined, or the opposite.

This repository shows how I test that kind of system:

- **Business rules → data-driven scenarios.** Every policy rule is written as readable Gherkin with boundary values (positive, negative, edge, conflicting rules).
- **Third parties under control.** The credit bureau is virtualised with **WireMock**, so scores, defaults, outages and timeouts can be reproduced in seconds.
- **Contract safety.** Every response is checked against a **JSON schema**, and every validation error is checked field by field.
- **Fast and reliable.** Scenarios run **in parallel** with isolated test data, and nothing here depends on an external environment.
- **Visible results.** **GitHub Actions** runs the suite on every push and every weekday, then publishes an **Allure report** with request/response logs.

> The system under test is a small reference lending API included in `src/main`.
> Its credit policy is illustrative. No real customer, employer or bureau data is used.

## Architecture

```mermaid
flowchart LR
    F["Gherkin features<br/>(business rules)"] --> S["Step definitions<br/>(PicoContainer DI)"]
    S --> C["LendingApiClient<br/>(Rest Assured + Allure filter)"]
    S --> B["CreditBureauStub<br/>(WireMock)"]
    C -->|HTTP| API["Lending API<br/>(decision engine)"]
    API -->|HTTP| BUREAU["Credit bureau<br/>(virtualised)"]
    B -. stubs per national ID .-> BUREAU
    S --> R["Allure + Cucumber reports"]
```

## Credit policy under test

| Stage | Rule | Outcome |
|---|---|---|
| Knock-out | Age outside 21–60 | `REJECTED` · `AGE_OUT_OF_RANGE` |
| Knock-out | Monthly income below 4,000 | `REJECTED` · `INCOME_BELOW_MINIMUM` |
| Bureau | Bureau down or slower than 2 s | `REFER` · `BUREAU_UNAVAILABLE` |
| Bureau | No record | `REFER` · `NO_CREDIT_HISTORY` |
| Bureau | Any defaulted instrument | `REJECTED` · `ACTIVE_DEFAULT` |
| Bureau | Score below 550 | `REJECTED` · `LOW_CREDIT_SCORE` |
| Bureau | Score 550–619 | `REFER` · `MANUAL_REVIEW_SCORE` |
| Affordability | DBR within limit (33%, or 45% for income above 15,000) | `APPROVED` |
| Affordability | DBR above limit, affordable amount ≥ 5,000 | `COUNTER_OFFER` · `DBR_LIMIT_EXCEEDED` |
| Affordability | No affordable amount | `REJECTED` · `INSUFFICIENT_AFFORDABILITY` |

Installment uses an 8% annual flat rate. DBR = (active obligations, BNPL included + new installment) / monthly income.

## Test coverage

| Feature | What it proves | Scenarios |
|---|---|---|
| [`eligibility.feature`](src/test/resources/features/eligibility.feature) | Age and income boundaries; the bureau is never called for ineligible applicants | 8 |
| [`credit_bureau.feature`](src/test/resources/features/credit_bureau.feature) | Score bands, defaults, missing history, outage and timeout handling | 9 |
| [`affordability.feature`](src/test/resources/features/affordability.feature) | Installment and DBR maths, income tiers, counter-offers, BNPL and closed loans | 8 |
| [`contract.feature`](src/test/resources/features/contract.feature) | 201 + Location, GET by id, 404, JSON schema, 16 validation rules, malformed JSON | 20 |

Example:

```gherkin
Scenario: Only active obligations count – BNPL is included, closed loans are ignored
  Given the applicant is 30 years old with a monthly income of 12000
  And the credit bureau reports a score of 700 and these instruments:
    | type          | status | monthlyInstallment |
    | MORTGAGE      | ACTIVE | 2500               |
    | BNPL          | ACTIVE | 400                |
    | CREDIT_CARD   | ACTIVE | 300                |
    | PERSONAL_LOAN | CLOSED | 1500               |
  When the applicant requests 20000 over 24 months
  Then the decision is "COUNTER_OFFER"
  And the existing obligations are 3200.00
  And the approved amount is 15000
```

## Run it

Requirements: **JDK 17+** and **Maven 3.9+**. Nothing else; the API and the bureau start inside the test run.

```bash
mvn clean verify                                   # full suite, 4 threads
mvn clean verify -Dcucumber.filter.tags="@smoke"   # smoke pack
mvn clean verify -Dcucumber.filter.tags="not @slow" -Dthreads=8
```

Reports:

```bash
allure serve target/allure-results     # interactive Allure report
open target/cucumber-report.html       # Cucumber HTML report
```

Run against a deployed environment instead of the embedded API:

```bash
mvn clean verify -Dlending.base.url=https://qa.example.com -Dcucumber.filter.tags="@contract"
```

## Project structure

```
src
├── main/java/com/elbanna/lending      # system under test (reference lending API)
│   ├── LendingApiServer.java          #   HTTP endpoints
│   ├── DecisionEngine.java            #   credit policy
│   ├── BureauClient.java              #   credit bureau integration
│   └── RequestValidator.java          #   input validation
└── test
    ├── java/com/elbanna/qa
    │   ├── clients/                   # LendingApiClient (Rest Assured), CreditBureauStub (WireMock)
    │   ├── steps/                     # step definitions + hooks
    │   ├── support/                   # config, scenario context, test environment
    │   └── runners/TestRunner.java    # parallel Cucumber + TestNG runner
    └── resources
        ├── features/                  # Gherkin specifications
        └── schemas/                   # JSON schemas (response contracts)
```

## Design choices

- **Isolation by data:** each scenario gets its own national ID, so bureau stubs never collide and scenarios can run in any order and in parallel.
- **Exact maths:** money and ratios are compared as `BigDecimal`, never `double`.
- **One responsibility per layer:** Gherkin says *what*, step definitions say *how*, clients talk HTTP, so a change in the API touches one class.
- **Failure messages that explain themselves:** assertions print the full response body, and Allure attaches every request and response.

## About me

**Mohamed Elbanna**, Senior QA Automation Engineer / SDET with 9+ years in FinTech, banking, mobile, web and API testing.
I build and fix automation frameworks for teams that need to ship with confidence.

[LinkedIn](https://www.linkedin.com/in/mohamed-el-banna-789783413) · [GitHub](https://github.com/QCmohamedelbanna)
