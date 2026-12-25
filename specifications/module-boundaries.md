# Module Boundary Specification

## Modules and public contracts

The application has top-level `order`, `stock`, `coupon`, `payment`, and `shipping` modules. `common` contains shared data, events, and exceptions.

| Module | Named interface | Public types or packages |
| --- | --- | --- |
| `common` | `data` | `common.data` |
| `common` | `events` | `common.events` |
| `common` | `exceptions` | `BusinessException`, `ResourceNotFoundException` |
| `stock` | `public-api` | `ProductInStock`, `StockServicePort` |
| `coupon` | `public-api` | `CouponServicePort`, `AppliedCouponSummary` |

Allowed dependency examples:

| Source module | Example reference | Expected verification result |
| --- | --- | --- |
| `order` | `stock.ports.in.ProductInStock` | Allowed through `stock::public-api` |
| `order` | `coupon.ports.CouponServicePort` | Allowed through `coupon::public-api` |
| `order` | `stock.domain.Product` | Rejected as an internal stock type |
| `payment` | `common.events.OrderPayedEvent` | Allowed through `common::events` |
| `payment` | `shipping.application.ShippingService` | Rejected; not an allowed dependency |

Current allowed dependencies:

| Source module | Allowed targets |
| --- | --- |
| `order` | `common::data`, `common::events`, `common::exceptions`, `stock::public-api`, `coupon::public-api` |
| `stock` | `common::data`, `common::events`, `common::exceptions` |
| `coupon` | `common::events`, `common::exceptions` |
| `payment` | `common::data`, `common::events` |
| `shipping` | `common::data`, `common::events` |

## Acceptance examples

### MB-01: Verify the module graph

| Input | Expected result |
| --- | --- |
| The production module graph with the dependencies listed above | `ApplicationModules.verify()` completes without violations |
| Add a production dependency from `order` to `stock.domain.Product` | `ApplicationModules.verify()` reports an internal-package violation |
| Add a production dependency from `payment` to `shipping.application.ShippingService` | `ApplicationModules.verify()` reports a disallowed module dependency |

### MB-02: Instantiate coupon rules without Spring

| Setup | Expected result |
| --- | --- |
| Construct `CouponRuleValidator` with `MinAmountValidator`, `OncerPerUserValidator`, and `expirationValidator` instances | Construction and validation work without Spring bean discovery |
| Add `@Component` or another Spring stereotype to a coupon rule validator | The framework-independent domain constraint is violated |

## Known gaps

- The shared event/data contracts in `common` still need event-schema evolution and versioning rules.
- The order saga currently includes a raw payment token in event data. See [Order saga](order-saga.md); the target security invariant is not yet met.
