@bureau
Feature: Credit bureau decisioning
  The credit bureau is virtualised with WireMock, so every bureau answer –
  including outages and timeouts – can be reproduced on demand.
  Policy: score below 550 is rejected, 550–619 goes to manual review,
  any defaulted instrument is rejected, and bureau problems are referred.

  Background:
    Given a "GOVERNMENT" employee applicant
    And the applicant is 40 years old with a monthly income of 12000

  Scenario Outline: Credit score band – score <score> is <decision>
    Given the credit bureau reports a score of <score> with no active obligations
    When the applicant requests 30000 over 36 months
    Then the decision is "<decision>"
    And the decision reasons are "<reasons>"
    And the bureau score in the response is <score>

    Examples:
      | score | decision | reasons             |
      | 549   | REJECTED | LOW_CREDIT_SCORE    |
      | 550   | REFER    | MANUAL_REVIEW_SCORE |
      | 619   | REFER    | MANUAL_REVIEW_SCORE |
      | 620   | APPROVED |                     |

  @smoke
  Scenario: A defaulted instrument rejects the application even with a good score
    Given the credit bureau reports a score of 700 and these instruments:
      | type        | status    | monthlyInstallment |
      | CREDIT_CARD | DEFAULTED | 0                  |
      | MORTGAGE    | ACTIVE    | 1500               |
    When the applicant requests 30000 over 36 months
    Then the decision is "REJECTED"
    And the decision reasons are "ACTIVE_DEFAULT"

  Scenario: A default and a low score are both reported
    Given the credit bureau reports a score of 500 and these instruments:
      | type          | status    | monthlyInstallment |
      | PERSONAL_LOAN | DEFAULTED | 900                |
    When the applicant requests 30000 over 36 months
    Then the decision is "REJECTED"
    And the decision reasons are "ACTIVE_DEFAULT, LOW_CREDIT_SCORE"

  Scenario: An applicant with no credit history is referred
    Given the credit bureau has no record of the applicant
    When the applicant requests 30000 over 36 months
    Then the decision is "REFER"
    And the decision reasons are "NO_CREDIT_HISTORY"

  Scenario: A bureau outage is referred instead of failing the request
    Given the credit bureau is unavailable
    When the applicant requests 30000 over 36 months
    Then the decision is "REFER"
    And the decision reasons are "BUREAU_UNAVAILABLE"

  @slow
  Scenario: A bureau response slower than the 2-second timeout is referred
    Given the credit bureau responds after 3 seconds
    When the applicant requests 30000 over 36 months
    Then the decision is "REFER"
    And the decision reasons are "BUREAU_UNAVAILABLE"
