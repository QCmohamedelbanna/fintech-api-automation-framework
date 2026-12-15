@eligibility
Feature: Applicant eligibility (knock-out rules)
  Knock-out rules run before the credit bureau is called, so an ineligible
  applicant never triggers a paid bureau enquiry.
  Policy: age 21–60 and a minimum monthly income of 4,000.

  Background:
    Given a "PRIVATE" employee applicant
    And the credit bureau reports a score of 720 with no active obligations

  Scenario Outline: Age boundary – <age> years old is <decision>
    Given the applicant is <age> years old with a monthly income of 10000
    When the applicant requests 50000 over 24 months
    Then the decision is "<decision>"
    And the decision reasons are "<reasons>"

    Examples:
      | age | decision | reasons          |
      | 20  | REJECTED | AGE_OUT_OF_RANGE |
      | 21  | APPROVED |                  |
      | 60  | APPROVED |                  |
      | 61  | REJECTED | AGE_OUT_OF_RANGE |

  Scenario Outline: Minimum income boundary – <income>
    Given the applicant is 35 years old with a monthly income of <income>
    When the applicant requests 10000 over 12 months
    Then the decision is "<decision>"
    And the decision reasons are "<reasons>"

    Examples:
      | income  | decision | reasons              |
      | 3999.99 | REJECTED | INCOME_BELOW_MINIMUM |
      | 4000    | APPROVED |                      |

  @smoke
  Scenario: Every failed knock-out rule is reported and the bureau is not called
    Given the applicant is 19 years old with a monthly income of 3000
    When the applicant requests 10000 over 12 months
    Then the decision is "REJECTED"
    And the decision reasons are "AGE_OUT_OF_RANGE, INCOME_BELOW_MINIMUM"
    And the credit bureau was not called

  Scenario: An eligible applicant is checked with the credit bureau exactly once
    Given the applicant is 30 years old with a monthly income of 10000
    When the applicant requests 50000 over 24 months
    Then the decision is "APPROVED"
    And the credit bureau was called once
