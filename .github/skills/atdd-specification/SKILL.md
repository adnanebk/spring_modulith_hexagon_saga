---
name: atdd-specification
description: Creates Specification by Example documents with concrete input/output examples, business rules, and edge cases to define feature behavior before writing acceptance tests or code. Use when drafting new feature specifications, refining requirements, or preparing examples for ATDD.---
---

## Overview

This skill guides developers and QA engineers in translating **Specification by Example** documents (created using `atdd_specification_skills.md`) into reliable, readable, and maintainable automated acceptance tests—without using Given-When-Then (Gherkin) syntax.

## Core Principles

1. **Test Behavior, Not Implementation:** Drive the system through its public boundary (application service, controller, or domain facade) rather than internal helpers or database tables.
2. **One Test per Distinct Behavior, Not per Row:**
    * Group boundary values and input/output variations of the **same business rule** into a **single parameterized (data-driven) test**.
    * Create **separate standalone tests** when the setup, side effects, or failure mode is different.
3. **Prefer Fakes Over Mocks:** Use lightweight in-memory/fake adapters for external ports (catalog, discount engine, repositories) instead of Mockito stubs and `ArgumentCaptor`s. Acceptance tests should survive internal refactoring (e.g., renaming `repo.create()` to `repo.save()`).
4. **Zero Branching Logic in Tests:** Avoid `if/else` statements inside assertions. If a test needs conditional logic, either add an explicit expected column to the example table or split the test into two focused tests.
5. **Traceability to the Spec:** Name every test after the **business rule or outcome** it verifies so failures immediately explain what broke to both developers and stakeholders.
6. **No Technical Noise in Test Names:** Avoid method names like `testPostEndpoint200`. Use plain domain language like `calculates_shipping_fee_based_on_membership_and_total`.
7. **do not create tests just to validate current implementation , create tests to validate behavior even if the tests wil fail

## Mapping Specifications to Tests

| Specification Format | Recommended Test Structure | Why |
| :--- | :--- | :--- |
| **Decision / Example Table** (thresholds, tiers, math) | 1 Parameterized Test per table | Same assertion logic, clean matrix coverage, zero boilerplate |
| **Direct Example Statement** (unique error, side effect) | 1 Standalone Test per example | Distinct failure signal, clear setup and verification |
| **State-Transition Table** (workflow status changes) | 1 Parameterized Test (or split allowed vs. denied) | Keeps valid and invalid state transitions easy to audit |

## Practical Test Patterns (Pseudocode)

### Pattern 1: Parameterized Test from a Decision Table
*Maps directly to Example 2 in `atdd_specification_skills.md` (Shipping Fee Calculation).*

```text
TEST_TABLE shipping_fee_calculation:
  COLUMNS: membership | cart_total | expected_fee
  ROWS:
    Standard | 25.00 | 5.99   // Below threshold
    Standard | 49.99 | 5.99   // Just below threshold
    Standard | 50.00 | 0.00   // Meets threshold
    VIP      | 10.00 | 0.00   // VIP always free

  FOR EACH row:
    result = calculate_shipping(row.membership, row.cart_total)
    ASSERT result.fee == row.expected_fee
```

### Pattern 2: Standalone Tests from Direct Examples
*Maps directly to Example 1 in `atdd_specification_skills.md` (Promotional Discount Codes).*

```text
TEST applies_summer20_discount_when_cart_meets_minimum:
  cart = new Cart(total: 100.00)
  result = apply_discount(cart, code: "SUMMER20")

  ASSERT result.discount == 20.00
  ASSERT result.new_total == 80.00

TEST rejects_summer20_and_shows_remaining_amount_when_below_minimum:
  cart = new Cart(total: 40.00)
  result = apply_discount(cart, code: "SUMMER20")

  ASSERT result.rejected == true
  ASSERT result.new_total == 40.00
  ASSERT result.message == "Add $10.00 more to use SUMMER20"
```

### Pattern 3: State-Transition Test
*Maps directly to Example 3 in `atdd_specification_skills.md` (Canceling an Order).*

```text
TEST_TABLE order_cancellation_rules:
  COLUMNS: initial_status | expected_allowed | expected_status | expected_message
  ROWS:
    Processing | true  | Canceled  | "Full refund initiated"
    Shipped    | false | Shipped   | "Order already shipped. Please initiate a return after delivery."
    Delivered  | false | Delivered | "Order already delivered. Please initiate a return."

  FOR EACH row:
    order = create_order(status: row.initial_status)
    result = cancel_order(order.id)

    ASSERT result.allowed == row.expected_allowed
    ASSERT order.status == row.expected_status
    ASSERT result.message CONTAINS row.expected_message
```

### Pattern 4: Parameterized Test with In-Memory Fakes (Hexagonal / Clean Architecture)
*Use fakes to seed domain state and assert on returned values or persisted read state—never mocks or captors.*

```text
TEST_TABLE accepts_basket_and_calculates_totals:
  COLUMNS: example | basket | coupon_code | discount_amount | expected_original | expected_due
  ROWS:
    "no coupon"       | [(id: 2, qty: 2), (id: 3, qty: 1)] | null     | 0.00  | null  | 40.00
    "valid coupon"    | [(id: 2, qty: 4), (id: 3, qty: 1)] | "SAVE15" | 15.00 | 70.00 | 55.00

  FOR EACH row:
    catalog_fake.seed(product(id: 2, price: 15.00, stock: 10), product(id: 3, price: 10.00, stock: 5))
    discount_fake.register(row.coupon_code, row.discount_amount)

    created = order_service.place_order(user_id: 11, items: row.basket, coupon: row.coupon_code)
    saved   = order_store_fake.find_by_id(created.id)

    ASSERT saved.items.size == row.basket.size
    ASSERT saved.status == PENDING
    ASSERT saved.total_price == row.expected_due
    ASSERT saved.original_total == row.expected_original
    ASSERT saved.coupon_code == row.coupon_code
```

## Test Writing Guidelines (Arrange - Act - Assert)

Keep each test readable in three simple blocks without any extra wrapper keywords:

1. **Setup:** Seed the minimal domain state in fakes using concrete values from the specification.
2. **Action:** Execute the single business action being tested and capture the returned result.
3. **Verify:** Assert only the observable business outcomes (returned totals, persisted state, messages, or triggered domain events).

## Anti-Patterns to Avoid

| Bad Practice | Better Practice |
| :--- | :--- |
| Using Mockito `when(...)`, `verify(...)`, and `ArgumentCaptor` in acceptance tests | Use in-memory/fake adapters and assert on returned/stored domain state |
| Branching assertions (`if (coupon == null) { ... } else { ... }`) | Add explicit expected columns to the table or split into separate tests |
| Hardcoding assumptions inside parameterized tests (e.g., `assertEquals(2, items.size())`) | Derive assertions from the row input (e.g., `assertEquals(basket.size(), items.size())`) |
| Writing 10 copy-pasted test methods for boundary values (`$49.99`, `$50.00`, `$50.01`) | Use 1 parameterized test with a clear data table |
| Stuffing unrelated rules (auth, discount, and stock check) into one giant test | Split into separate tests—one per distinct failure mode |
| Asserting on internal SQL queries or private helper calls | Assert on business outputs, new statuses, and user-facing messages |
| Using vague helper factories like `createValidOrder()` that hide key test data | Pass the exact values that matter (`total: 40.00`, `status: Shipped`) |

## Checklist Before Marking a Test Suite Done

* [ ] Does every business rule in the spec map to at least one automated acceptance test?
* [ ] Are related boundary/input rows grouped into parameterized tests?
* [ ] Do distinct failure modes and side effects have their own clearly named tests?
* [ ] Are external ports backed by in-memory fakes rather than mocks/argument captors?
* [ ] Is the test body free of `if/else` branching assertions and hardcoded row assumptions?
* [ ] Do tests run fast and deterministically without relying on shared mutable state?
* [ ] Would a failing test message immediately tell you which business example broke?