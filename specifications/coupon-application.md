# Coupon Application Specification

## Apply a coupon

**Endpoint:** `POST /api/v1/coupons/{couponCode}/applications`

Example request:

```json
{
  "userId": 3,
  "amount": 100.00
}
```

The response fields are `discountAmount`, `originalAmount`, and `discountType`.

## Application examples

Seed coupons and usage history as shown. The current API has no public coupon-creation endpoint.

| Coupon setup | Request | Expected result |
| --- | --- | --- |
| Fixed discount `10`, no rules | User `3`, amount `100.00` | `discountAmount=90.00`, `originalAmount=100.00`, `discountType="FIXED"` |
| Fixed discount `200`, no rules | User `3`, amount `100.00` | `discountAmount=0`, never a negative amount |
| Percentage discount `20`, no rules | User `3`, amount `100.00` | `discountAmount=80.00`, `discountType="PERCENTAGE"` |
| Percentage discount `12.5`, no rules | User `3`, amount `1.00` | `discountAmount=0.87` (the calculated discount `0.125` rounds half-up to `0.13`) |
| Minimum-amount rule value `50` | Amount `50.00` | Rule passes |
| Minimum-amount rule value `50` | Amount `49.99` | Status `400`; problem detail title `Bad client request` |
| Once-per-user rule; no prior usage for user `3` | User `3` | Rule passes |
| Once-per-user rule; prior usage exists for user `3` | User `3` | Status `400`; problem detail title `Bad client request` |
| Expiration end date is today | Any eligible user and amount | Expiration rule passes |
| Expiration end date was yesterday | Any eligible user and amount | Status `400`; problem detail title `Bad client request` |
| No coupon exists for the requested code | Any request body | Status `404`; problem detail title `Resource Not Found` |

Every configured coupon rule must pass. A coupon with no rules currently passes eligibility.

## Usage recording examples

| Completed order event | Expected persistence action |
| --- | --- |
| `couponCode="SAVE10"`, order `501`, user `3` | Save usage for that order, user, and coupon |
| `couponCode=""` or `null` | Do not save coupon usage |
| Coupon is applied, but no order-completed event is handled | Do not save coupon usage |

## Known gaps

- Despite its name, `discountAmount` currently contains the final payable amount, not the amount deducted.
- The expiration validator checks the end date but does not check the coupon start date.
- Usage is recorded only after order completion, not at coupon-application time.
