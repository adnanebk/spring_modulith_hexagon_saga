# Product Catalog Specification

## Search products

**Endpoint:** `GET /api/v1/products`

Default query parameters are `page=0`, `size=10`, `sort=id`, and `direction=asc`.

### Search examples

Use this fixture for each example:

| ID | Name | Category | Description | Price | In stock |
| --- | --- | --- | --- | ---: | ---: |
| 101 | Widget | Tools | Steel workshop accessory | 12.50 | 4 |
| 102 | Hammer | Tools | Widget repair tool | 20.00 | 8 |
| 103 | Blue paint | Home | Interior wall paint | 8.00 | 2 |

| Request | Expected product IDs |
| --- | --- |
| `GET /api/v1/products` | `101`, `102`, `103`; `page=0`, `size=10`, `totalElements=3` |
| `GET /api/v1/products?searchTerm=widget` | `101`, `102` (name or description substring, case-insensitive) |
| `GET /api/v1/products?category=Tools` | `101`, `102` (exact category match) |
| `GET /api/v1/products?minPrice=12.50&maxPrice=20.00` | `101`, `102` (inclusive price bounds) |
| `GET /api/v1/products?sort=price&direction=desc` | `102`, `101`, `103` |

An example product entry in `data`:

```json
{
  "id": 101,
  "name": "Widget",
  "category": "Tools",
  "description": "Steel workshop accessory",
  "price": 12.50,
  "amountInStock": 4
}
```

Each entry exposes only `id`, `name`, `category`, `description`, `price`, and `amountInStock`. The page envelope contains `data`, `page`, `size`, and `totalElements`.

## Partial product update

**Endpoint:** `PATCH /api/v1/products/{id}`

| Initial product | Request body | Expected result |
| --- | --- | --- |
| Product `101` has name `Widget`, price `12.50`, and stock `4` | `{"price": 14.00}` | Status `200`; price becomes `14.00`; name and stock are unchanged; response body is empty |
| No product exists with ID `999` | `{"price": 14.00}` | Status `404`; problem detail title is `Resource Not Found` |

Supported patch fields are `name`, `price`, `description`, and `amountInStock`. An omitted field remains unchanged.

## Known gaps

- Invalid sort properties, directions, negative page values, and invalid page sizes have no application-specific contract in the current code.
- The effect of explicitly setting a patch field to JSON `null` is not specified; examples cover omitted fields only.
