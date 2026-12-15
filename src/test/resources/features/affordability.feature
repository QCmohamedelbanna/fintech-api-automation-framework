@affordability
Feature: Affordability – debt burden ratio (DBR)
  Monthly installment = (amount + amount x 8% x tenor / 12) / tenor, rounded to 2 decimals.
  DBR = (active monthly obligations + new installment) / monthly income, rounded to 4 decimals.
  The DBR limit is 33% for incomes up to 15,000 and 45% above that.
  When the limit is exceeded the engine counter-offers the largest affordable
  amount, rounded down to the nearest 1,000 (minimum 5,000).

  Background:
    Given a "PRIVATE" employee applicant

  Scenario Outline: <amount> over <tenor> months with income <income> and obligations <existing> – <decision>
    Given the applicant is 30 years old with a monthly income of <income>
    And the credit bureau reports a score of 700 with active obligations of <existing> per month
    When the applicant requests <amount> over <tenor> months
    Then the decision is "<decision>"
    And the applicable DBR limit is <limit>
    And the approved amount is <approved>
    And the monthly installment is <installment>
    And the DBR is <dbr>

    @smoke
    Examples: Within the DBR limit
      | income | existing | amount | tenor | decision | limit | approved | installment | dbr    |
      | 10000  | 0        | 100000 | 60    | APPROVED | 0.33  | 100000   | 2333.33     | 0.2333 |
      | 9000   | 0        | 33000  | 12    | APPROVED | 0.33  | 33000    | 2970.00     | 0.3300 |
      | 20000  | 5000     | 120000 | 48    | APPROVED | 0.45  | 120000   | 3300.00     | 0.4150 |

    Examples: Counter-offer when the DBR limit is exceeded
      | income | existing | amount | tenor | decision      | limit | approved | installment | dbr    |
      | 9000   | 0        | 33100  | 12    | COUNTER_OFFER | 0.33  | 33000    | 2970.00     | 0.3300 |
      | 10000  | 1000     | 60000  | 24    | COUNTER_OFFER | 0.33  | 47000    | 2271.67     | 0.3272 |
      | 15000  | 2000     | 100000 | 36    | COUNTER_OFFER | 0.33  | 85000    | 2927.78     | 0.3285 |

  Scenario: Existing obligations leave no room for a new loan
    Given the applicant is 30 years old with a monthly income of 5000
    And the credit bureau reports a score of 700 with active obligations of 1600 per month
    When the applicant requests 20000 over 12 months
    Then the decision is "REJECTED"
    And the decision reasons are "INSUFFICIENT_AFFORDABILITY"
    And no amount is approved
    And the DBR is 0.6800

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
    And the decision reasons are "DBR_LIMIT_EXCEEDED"
    And the existing obligations are 3200.00
    And the approved amount is 15000
    And the monthly installment is 725.00
    And the DBR is 0.3271
