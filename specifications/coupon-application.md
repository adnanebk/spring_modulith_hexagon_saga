# Coupon Application

A shopper can apply one coupon to an order before completing the order. The coupon reduces the order amount only when every configured eligibility rule passes.

## Business rules

- Exactly one coupon may be applied to an order.
- A fixed coupon cannot reduce the order below $0.00. If its fixed discount is greater than the order amount, the coupon is rejected.
- Percentage discounts are rounded to the nearest cent using half-up rounding.
- The minimum-order rule is inclusive: an order exactly equal to the minimum amount passes.
- A once-per-user coupon is considered used only after an order using that coupon completes successfully.
- A coupon may be used again if no completed order has used it before.
- Coupon usage is recorded only after a completed order event. Applying a coupon to an incomplete or canceled order does not record usage.
- Receiving the same completed order event more than once records coupon usage only once.
- A coupon remains valid through its expiration date. It is not valid after that date.
- Start dates are not enforced; coupons are available whenever their other rules pass.
- A missing or unknown coupon code is not found.
- A coupon with no configured rules passes eligibility.

## Application examples

| Coupon setup | Shopper and order | Result |
| --- | --- | --- |
| Fixed discount of $10.00, no rules | Shopper 3, order $100.00 | Coupon applies; final payable amount is $90.00 |
| Fixed discount of $200.00, no rules | Shopper 3, order $100.00 | Coupon is rejected; order remains $100.00 |
| Percentage discount of 20%, no rules | Shopper 3, order $100.00 | Coupon applies; final payable amount is $80.00 |
| Percentage discount of 12.5%, no rules | Shopper 3, order $1.00 | The 12.5% discount rounds to $0.13; final payable amount is $0.87 |
| Minimum amount of $50.00 | Order $50.00 | Rule passes |
| Minimum amount of $50.00 | Order $49.99 | Coupon is rejected with message `Minimum amount not met` |
| Once-per-user rule; no completed usage | Shopper 3 | Rule passes |
| Once-per-user rule; one completed order used by shopper 3 | Shopper 3 | Coupon is rejected with message `Coupon already used` |
| Expiration date is today | Eligible shopper and order | Coupon passes the expiration rule |
| Expiration date was yesterday | Eligible shopper and order | Coupon is rejected with message `Coupon expired` |
| No coupon exists for the code | Any shopper and order | Coupon is not found |
| Coupon code is missing or blank | Any shopper and order | Coupon is not found |

## Coupon usage examples

| Completed order event | Result |
| --- | --- |
| Coupon `SAVE10`, order 501, shopper 3 | Usage is recorded for order 501, shopper 3, and coupon `SAVE10` |
| Same coupon and order event is received again | No duplicate usage is recorded |
| Coupon code is blank or missing | No coupon usage is recorded |
| The coupon was applied, but the order never completes | No coupon usage is recorded |

## Response terminology

Until the field names are changed later, `discountAmount` means the **final payable amount**, not the amount deducted. `originalAmount` means the order amount before the coupon.
