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

## Open Questions

- The current demo decides payment success only by checking whether the supplied token is empty. The actual payment authorization and decline rules need to be defined with the payment provider.
- Customer identity currently resolves to a fixed user in the demo; the customer identity and order-visibility rules need a product decision.
