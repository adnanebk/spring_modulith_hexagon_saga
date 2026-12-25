---
name: atdd-acceptance-test
description: Translates Specification by Example documents into reliable, readable, and maintainable automated acceptance tests without Given-When-Then (Gherkin) syntax or OpenAPI/HTTP schemas.
---

## Overview

This skill guides developers and QA engineers in translating **Specification by Example** documents (authored alongside `atdd_specification_skills.md`) into deterministic, readable, and maintainable automated acceptance tests—without Given-When-Then (Gherkin) syntax, `given/when/then` framing, or OpenAPI/HTTP schemas.

While the concrete examples use **Java / JUnit 5**, the behavioral rules apply to any language; keep language-specific wiring isolated to the support classes.

## Core Principles

1. **Validate Required Behavior, Not the Current Implementation:**
   - Create only tests without implementations, fix only compilation errors.
   - Author assertions from the **specification's required business behavior**, never from what the existing code happens to return today.
   - Treat a failing acceptance test as a **valid signal** (a missing feature, bug, or unspoken ambiguity)—never weaken assertions, copy current quirks into expected rows, or add `if/else` workarounds just to turn the build green.
   - A failing acceptance test that accurately captures a business rule is more valuable than a passing test that locks in broken behavior.
   - **Never change the test, its expected values, fixtures, support classes, or boundary doubles merely to make a failing specification test pass.** A failed test remains evidence of missing or incorrect implementation unless the specification itself is ambiguous or the test has a genuine defect; in that case, document or correct the test based on the specification, not on current behavior.
   - Fix the production implementation or an independently proven contract defect, never the acceptance assertion or fake behavior, to suppress the red test.

2. **Prefer Real Implementations; Isolate Only External Boundaries:**
   - Drive the system through its public boundary (application service, use case, controller, or domain facade) rather than internal helpers or raw database tables.
   - Use **real in-process implementations** for domain logic, calculations, and ports without external I/O (such as a pure `DiscountClientPort` implementation when no remote service is involved).
   - Reserve lightweight in-memory/fake adapters for **true external services and infrastructure boundaries** (HTTP/REST/gRPC/Feign clients, databases, message brokers, clocks, ID generators) instead of `@MockitoBean`, Mockito stubs, `ArgumentCaptor`, `verify(..., never())`, or `verifyNoInteractions(...)`.
   - Acceptance tests must survive internal refactoring (e.g., renaming `repo.create()` to `repo.save()` or moving classes between packages).

3. **One Test per Distinct Behavior, Organized by Rule:**
   - Group boundary values and input/output variations of the **same business rule** into a **single parameterized (data-driven) test**.
   - Create **separate standalone tests** when the setup, side effects, or failure mode is different.
   - Group unrelated rules (e.g., pricing/totals vs. basket validation) into separate test classes or `@Nested` classes so failure reports map directly to the specification.
   - Validate the rule with counter example test if it not exists and it make sense

4. **Drive Fixtures from the Example & Align Every Table Column:**
   - Avoid hardcoding catalog stock, prices, or fixed discount returns (e.g., always returning `55.00`) inside the test body. Pass or seed the scenario's data from the example row so the test genuinely verifies the rule rather than matching by coincidence.
   - Seed **coupon catalog/rules** (code, discount type, fixed amount/percentage, expiration, clamping cap) into the test context—never pass the *expected post-discount total* into a fake to bypass real calculation logic.
   - Explicitly document any fixed non-behavior-affecting defaults (or pass them from the `@MethodSource` row).
   - Ensure every row's input and expected values strictly match the assertions—never pass a non-null placeholder like `"65.00"` when the test asserts `null`, and never leave an `null` expected value on a required field without an explicit spec-ambiguity note.
   - Avoid branching `if/else` assertions inside tests. Add an explicit expected column or split into separate focused tests.
   - For wide tables (more than 5–6 columns), use a **package-private example record** (e.g., `OrderTotalsRow`) in `@MethodSource` so input and expected columns stay self-documenting.

5. **Guard Numeric Scale & Keep Boundary Doubles Honest:**
   - Compare `BigDecimal` values by numeric magnitude (`compareTo(...) == 0`), never `equals()`, so scale differences (`55.0` vs `55.00`) do not cause false failures.
   - Keep external-boundary fakes explicit about clamping, unregistered coupons, missing IDs, reference aliasing, and recorded domain events (see **Boundary Double Guidelines** below).

6. **Centralize, Isolate, and Share Test Wiring Cleanly:**
   - Rely on JUnit 5's default `@TestInstance(Lifecycle.PER_METHOD)` (or explicitly document why a lifecycle differs), and keep **all fixture data, clocks, ID sequences, and in-memory stores per-test-instance** (never `static` mutable state) so parallel test execution stays deterministic.
   - If a test suite intentionally runs against a real embedded DB or testcontainer, isolate mutations with per-test transactions/rollbacks or unique tenant/ID namespaces rather than shared mutable fixtures.
   - Extract a small `TestOrderContext` (or equivalent builder) so `@Nested` tests stay focused on business rules rather than repeating fake construction.
   - Expose only the boundary doubles needed to verify the rule under test—route persistence lookups through assertion or query helpers rather than leaking raw store internals into every test body.
   - Prefer **focused package-private helper classes over private test methods**. Split test fixtures (`BasketFixtures`), assertions (`OrderAssertions`), and wiring/boundary doubles (`TestOrderContext` + `InMemory*`) into cohesive package-private classes in the test package so test classes stay short and readable without "god helpers."
   - Once a second acceptance test class needs the same fakes, promote them into a shared package-private test support file instead of copy-pasting.

7. **Traceability & Plain Domain Language:**
   - Name every test after the **business rule or outcome** it verifies (e.g., `calculates_original_total_and_amount_due`).
   - Avoid transport and Gherkin noise: no `testPostEndpoint200`, no `given_..._when_..._then_...` method names, and no `// given / when / then` comment blocks.

## Boundary Double Guidelines

- **Clocks & IDs:** Inject a deterministic `Clock` (e.g., `Clock.fixed(...)`) and a per-instance sequential or seeded ID generator so timestamps and IDs never flake.
- **Immutability & Reference Aliasing:** Return defensive copies, snapshots, or unmodifiable views from in-memory stores and catalogs so mutations inside application code or assertions cannot silently corrupt seeded fixtures.
- **Coupons, Discounts & Clamping:** Model unregistered, expired, inactive, and clamped discount codes explicitly (e.g., returning `Optional.empty()` or a typed rejection, and clamping totals at `BigDecimal.ZERO` when rules require) instead of falling back to a hardcoded default amount.
- **Missing IDs & Not-Found Paths:** Have in-memory repositories return `Optional.empty()` or throw the port's contract/not-found exception for unknown IDs rather than `null` or fabricated records.
- **Events & Side Effects:** Record published domain events in an append-only list on a fake publisher/outbox so tests can assert both event emission and non-emission without Mockito `verify(...)`.
- **Contract Fidelity:** When a fake replaces a real persistence or gateway port, verify its core invariants (not-found semantics, overwrite/idempotency, ordering, defensive copying) against a shared contract test (e.g., `OrderStoreContractTest`) or explicit adapter rules so fakes do not drift from production behavior.

## Mapping Specifications to Tests

| Specification Format | Recommended Test Structure | Why |
| :--- | :--- | :--- |
| **Decision / Example Table** (thresholds, tiers, math, clamping) | 1 Parameterized Test per table (using a row `record` when wide) | Same assertion logic, clean matrix coverage, readable signatures |
| **Direct Example Statement** (unique error, side effect) | 1 Standalone Test per example | Distinct failure signal, clear setup and verification |
| **State-Transition Table** (workflow status changes) | 1 Parameterized Test (or split allowed vs. denied) | Keeps valid and invalid state transitions easy to audit |
| **Multiple Unrelated Rules** (e.g., totals + validation) | Separate Test Classes or `@Nested` groups | Keeps failure reports cleanly aligned with each rule |

## Recommended Test Package Layout

```text
src/test/java/.../order/
├── OrderAcceptanceTest.java       # Aggregates @Nested rule groups (optional)
├── OrderTotalsSpec.java           # Decision/example table tests for pricing & totals
├── OrderRejectionSpec.java        # Standalone error & side-effect guard tests
├── OrderLifecycleSpec.java        # State-transition tests
├── OrderStoreContractTest.java    # Shared port contract checks for fakes & real adapters
├── OrderTotalsRow.java            # Package-private @MethodSource row record (if wide)
├── TestOrderContext.java          # Per-instance public-boundary wiring & controlled access
├── OrderAssertions.java           # Domain-level assertions (incl. BigDecimal compareTo)
├── BasketFixtures.java            # Reusable example builders (no shared mutable statics)
├── InMemoryOrderStore.java        # Defensive-copy in-memory persistence adapter
└── RecordingEventPublisher.java   # Append-only domain event recorder
```

## Practical Test Patterns (Java / JUnit 5)

### Pattern 1: Parameterized Rule + Row Record (Real Logic + Boundary Doubles)

Use when multiple examples share the same invariant (e.g., totals, rounding boundaries, coupon tiers, discount clamping). Seed coupon definitions rather than expected totals.

```java
@Nested
class OrderTotals {

   record ExampleRow(
           String name,
           int customerId,
           String paymentReference,
           List<ProductInStock> catalog,
           List<OrderedItem> basket,
           String couponCode,
           BigDecimal couponAmountOff,
           BigDecimal expectedOriginalTotal,
           BigDecimal expectedAmountDue,
           String expectedCouponCode
   ) {}

   @ParameterizedTest(name = "{0}")
   @MethodSource("acceptedBasketExamples")
   void calculates_original_total_and_amount_due(ExampleRow row) {
      TestOrderContext context = TestOrderContext.withCatalogAndCoupon(
              row.catalog(),
              row.couponCode(),
              row.couponAmountOff()
      );

      Order created = context.placeOrder(
              new OrderRequest(row.customerId(), row.basket(), row.paymentReference(), row.couponCode())
      );

      // Note: assertLineCount assumes 1-to-1 basket-to-line mapping; adapt if duplicate SKUs merge.
      OrderAssertions.assertStoredOrder(
              context,
              created.getId(),
              row.basket().size(),
              row.expectedOriginalTotal(),
              row.expectedAmountDue(),
              row.expectedCouponCode()
      );
   }
}
```

### Pattern 2: Standalone Failure & Side-Effect Guard

Use when a rule rejects an action and must not leave behind persisted state or published domain events.

```java
@Nested
class OrderRejections {

   @Test
   void rejects_order_for_out_of_stock_item_without_persisting_or_publishing_events() {
      TestOrderContext context = TestOrderContext.withEmptyCatalog();

      assertThrows(
              OutOfStockException.class,
              () -> context.placeOrder(BasketFixtures.singleItemRequest(11, "SKU-1", 2))
      );

      OrderAssertions.assertNoOrdersStored(context);
      OrderAssertions.assertNoEventsPublished(context);
   }
}
```

### Pattern 3: State-Transition Table (Split Allowed vs. Denied)

Split allowed and denied transitions so each test stays free of branching if/else assertions.

```java
@Nested
class OrderLifecycle {

   @ParameterizedTest(name = "{0}: {1} -> {2}")
   @MethodSource("allowedTransitions")
   void allows_valid_status_transitions(
           String example,
           OrderStatus initial,
           OrderStatus target
   ) {
      TestOrderContext context = TestOrderContext.withOrderInStatus(initial);

      Order updated = context.transitionStatus(target);

      assertEquals(target, updated.getStatus());
   }

   @ParameterizedTest(name = "{0}: {1} -> {2}")
   @MethodSource("deniedTransitions")
   void rejects_invalid_status_transitions(
           String example,
           OrderStatus initial,
           OrderStatus target
   ) {
      TestOrderContext context = TestOrderContext.withOrderInStatus(initial);

      assertThrows(
              IllegalOrderTransitionException.class,
              () -> context.transitionStatus(target)
      );
   }
}
```
### Pattern 4: Shared Adapter Contract Test

Run the same contract assertions against InMemoryOrderStore and any real persistence adapter so fake behavior cannot drift.

```java
abstract class OrderStoreContractTest {

    protected abstract OrderRepoPort createStore();

    @Test
    void returns_empty_coupon_for_unknown_order_id() {
        OrderRepoPort store = createStore();

        assertTrue(store.findCouponCodeById(999_999).isEmpty());
    }
}
```
## Review Checklist (Definition of Done)

- [ ] Assertions reflect the specification's required business behavior, not current code quirks.
- [ ] A failing test was not made green by changing the test, expected result, fixtures, support classes, or boundary-double behavior.
- [ ] Zero `@MockitoBean`, Mockito stubs, `ArgumentCaptor`, or `verify(...)` calls on internal collaborators.
- [ ] External boundaries use honest in-memory doubles (per-instance deterministic clock/IDs, defensive copies, explicit missing/clamped behavior, recorded events).
- [ ] In-memory fakes match port contract semantics (e.g., `Optional.empty()` on miss, no drift from real adapters).
- [ ] `BigDecimal` assertions use `compareTo(...) == 0`, never `equals()`.
- [ ] Every `@MethodSource` column (or row record field) is consumed as input or explicitly asserted, with no branching `if/else` assertions inside tests.
- [ ] Test names and comments avoid Gherkin (`given/when/then`) and HTTP/transport jargon.
- [ ] Failing tests for unimplemented rules remain failing as a valid signal (not weakened or silently `@Disabled`).