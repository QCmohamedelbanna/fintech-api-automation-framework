@contract
Feature: Loan application API – contract and input validation
  Channels (mobile app, web, partners) rely on a stable response contract
  and on clear, field-level validation errors.

  Background:
    Given a "SELF_EMPLOYED" employee applicant
    And the credit bureau reports a score of 700 with no active obligations

  @smoke
  Scenario: A decided application returns 201 and honours the response contract
    When the application is submitted
    Then the response status is 201
    And the response has a Location header for the new application
    And the response matches the "decision-response.schema.json" schema

  Scenario: A stored decision can be retrieved by its application id
    Given the application is submitted
    When the decision is retrieved by its application id
    Then the response status is 200
    And the response matches the "decision-response.schema.json" schema
    And the retrieved decision matches the submitted one

  Scenario: Retrieving an unknown application returns 404
    When an unknown application id is retrieved
    Then the response status is 404
    And the error is "NOT_FOUND"
    And the response matches the "error-response.schema.json" schema

  Scenario Outline: <field> = <value> is rejected with <code>
    Given the field "<field>" is set to "<value>"
    When the application is submitted
    Then the response status is 400
    And the error is "VALIDATION_FAILED"
    And the error contains a violation of "<field>" with code "<code>"
    And the response matches the "error-response.schema.json" schema
    And the credit bureau was not called

    Examples: Required fields
      | field           | value     | code     |
      | nationalId      | (missing) | REQUIRED |
      | monthlyIncome   | (missing) | REQUIRED |
      | employmentType  | null      | REQUIRED |
      | tenorMonths     | null      | REQUIRED |

    Examples: Format
      | field          | value        | code           |
      | nationalId     | '3123456789' | INVALID_FORMAT |
      | nationalId     | '10234'      | INVALID_FORMAT |
      | nationalId     | 1023456789   | INVALID_FORMAT |
      | age            | 'thirty'     | INVALID_FORMAT |
      | age            | 30.5         | INVALID_FORMAT |
      | employmentType | 'STUDENT'    | INVALID_FORMAT |

    Examples: Ranges
      | field           | value     | code         |
      | age             | 17        | OUT_OF_RANGE |
      | monthlyIncome   | 0         | OUT_OF_RANGE |
      | requestedAmount | 4999.99   | OUT_OF_RANGE |
      | requestedAmount | 300000.01 | OUT_OF_RANGE |
      | tenorMonths     | 5         | OUT_OF_RANGE |
      | tenorMonths     | 61        | OUT_OF_RANGE |

  Scenario: A malformed JSON body is rejected
    When a malformed JSON body is submitted
    Then the response status is 400
    And the error is "MALFORMED_JSON"
