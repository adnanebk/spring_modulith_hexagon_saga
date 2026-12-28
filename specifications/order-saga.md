# Complete and Fulfill an Order

Feature goal: Let a customer order available products, optionally use a coupon, and track the order through payment and shipping.

## Business Rules

- An order contains at least one product, and each product appears no more than once.
- The requested quantity of every product must be available.
- Each product is charged at its current price. The order total is the sum of each price multiplied by its quantity.
- An accepted coupon reduces the amount due. The original total is retained for comparison.
- A new order is Pending. It becomes Completed after stock is reserved, payment is authorized, and shipping is confirmed.
- If stock cannot be reserved, the order is Cancelled.
- If payment is declined after stock is reserved, the reserved stock is returned and the order is Cancelled.
- Coupon usage is recorded only after the order is Completed.
- Customer payment credentials must not be included in order or fulfillment information. Payment confirmation uses a payment-attempt reference instead.

## Examples

### Order totals and validation

Product prices and available quantities:

| Product | Price | Available |
| --- | ---: | ---: |
| Widget | 15.00 | 10 |
| Hammer | 10.00 | 5 |

| Basket | Coupon | Outcome |
| --- | --- | --- |
| 3 Widgets and 2 Hammers | None | Accepted; total due is 65.00 |
| 3 Widgets and 2 Hammers | Fixed discount of 10.00 | Accepted; original total is 65.00 and amount due is 55.00 |
| Empty basket | None | Rejected; no order is created |
| 2 separate lines for Widgets | None | Rejected; a product may appear only once |
| 11 Widgets | None | Rejected; only 10 are available |

### Order progress

| Order | Stock | Payment | Shipping | Result | Stock adjustment |
| --- | --- | --- | --- | --- | --- |
| 501: 3 Widgets | Reserved | Authorized | Confirmed | Completed | 3 Widgets remain reserved |
| 502: 2 Hammers | Reserved | Declined | Not started | Cancelled | 2 Hammers returned to stock |
| 503: 11 Widgets | Not reserved | Not attempted | Not started | Cancelled | No stock is reserved |

An accepted order initially appears as:

| Order | Amount due | Original total | Status |
| --- | ---: | ---: | --- |
| 501 | 55.00 | 65.00 | Pending |

### Coupon usage

| Completed order | Coupon code | Outcome |
| --- | --- | --- |
| 501 | `FIX10` | One usage is recorded for the customer and order |
| 504 | Blank | No coupon usage is recorded |
| 505 | `FIX10`, but order is later cancelled | No usage is recorded |

### Payment information

| Information passed between order processing and fulfillment | Expected outcome |
| --- | --- |
| Customer's payment credential | Never included |
| Payment-attempt reference | Used to confirm payment |

**Current gap:** The implementation currently includes the payment token in order information passed through fulfillment. The payment-attempt reference rule is a target and is not met yet.

## Saga execution and recovery

### Business rules

- Each order-processing phase has a traceable outcome associated with its order, including whether its event was published and whether its transaction committed or failed.
- A success event is published only for a committed phase; a failed phase or compensation is visible as a failure and must not be reported as successful.
- Stock reservation failure cancels the order without attempting payment or changing stock.
- If payment fails after stock is reserved, the order is not fully cancelled until the reserved stock has been returned.
- If returning reserved stock fails, the failed compensation remains observable and recoverable. The order must not appear fully compensated while stock is still reserved.
- Repeating a phase notification or compensation has the same final effect as processing it once: stock is not reserved or returned twice, and an order does not move backward from a completed terminal status.

### Acceptance examples

Assume order `601` contains 2 Widgets and there are 10 Widgets in stock. Each example starts with a fresh order and inventory.

#### End-to-end outcomes

| Example | Phase outcomes in order | Final order outcome | Final stock | Payment attempted |
| --- | --- | --- | ---: | --- |
| Successful order | Stock reservation commits; payment is authorized; shipping is confirmed | Completed | 8 Widgets | Yes, once |
| Payment failure | Stock reservation commits; payment is declined; stock-return compensation commits | Cancelled after stock is returned | 10 Widgets | Yes, once |
| Stock failure | Stock reservation fails | Cancelled; no compensation is needed | 10 Widgets | No |

For each row, the order's trace shows the outcome of every phase that was reached. It shows no payment or shipping success for a phase that was not reached, and no committed compensation when stock was not returned.

#### Compensation recovery

| Situation | Observable outcome before retry | Retry | Expected final outcome |
| --- | --- | --- | --- |
| Payment for order `601` is declined and the first attempt to return its 2 reserved Widgets fails | The payment failure and stock-return failure are traceable; the order is visibly awaiting compensation and stock remains at 8 | Retry the stock return | Compensation succeeds, stock becomes 10, and the order becomes Cancelled |
| The stock-return retry for order `601` is delivered again after it succeeds | The successful return is already traceable; stock is 10 | Deliver the same retry again | Stock remains 10 and the order remains Cancelled |

#### Duplicate phase and status notifications

| Repeated input | Expected result |
| --- | --- |
| The successful stock-reservation outcome for order `601` is received twice | Only 2 Widgets are reserved; stock is 8 |
| The payment-declined outcome for order `601` is received twice | Stock-return compensation is not applied twice; the order reaches the same final outcome as one notification |
| A delayed failure notification arrives after order `601` is Completed | The order remains Completed; completed stock and payment effects are not undone |

## Open Questions

- The current demo decides payment success only by checking whether the supplied token is empty. The actual payment authorization and decline rules need to be defined with the payment provider.
- Customer identity currently resolves to a fixed user in the demo; the customer identity and order-visibility rules need a product decision.
