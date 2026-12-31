# Spring Modulith Hexagonal Saga Demo

A demonstration of a modular monolith architecture using Spring Modulith, implementing the Saga pattern for distributed transaction management in an e-commerce order processing system.

## Overview

This project showcases a modern approach to building modular applications using Spring Modulith with hexagonal architecture (ports and adapters). It implements a Saga pattern to manage distributed transactions across multiple bounded contexts: Order, Stock, Payment, and Shipping.

## Front-end testing
For testing purposes, i have developed an Angular frontend project available at https://github.com/adnanebk/shopping-page-new-angular

## Architecture

### Modular Design

The application is organized into several modules following Spring Modulith conventions, with `@Modulithic(sharedModules = "common")` enforcing explicit module boundaries:

- **order**: Order management and orchestration (`allowedDependencies`: `common::*`, `stock::public-api`, `coupon::public-api`)
- **stock**: Inventory and product stock management (`allowedDependencies`: `common::*`; exposes `stock::public-api` via `@NamedInterface`)
- **payment**: Payment processing and validation (`allowedDependencies`: `common::*`)
- **shipping**: Order shipping and fulfillment (`allowedDependencies`: `common::*`)
- **coupon**: Discount coupon management and validation (`allowedDependencies`: `common::*`; exposes `coupon::public-api` via `@NamedInterface`)
- **common**: Shared open module (`ApplicationModule.Type.OPEN`) containing data structures, events, exceptions, retry annotation, and the reusable idempotency service

An example of the order module diagram:

<img width="428" height="549" alt="diagram-5648590457054428919" src="https://github.com/user-attachments/assets/5d65615e-d0ab-4aa1-8ebe-4154a9c57811" />

### Hexagonal Architecture

Each module follows hexagonal architecture principles:
- **Domain**: Core business logic, entities, and validators
- **Application**: Use cases and application services
- **Ports**: Input and output interfaces (API contracts)
- **Infrastructure**: Adapters for external systems (controllers, listeners, repositories, mappers, clients)
- **Public API**: Explicitly exposed cross-module contracts using Spring Modulith `@NamedInterface("public-api")`

### Saga Pattern

The system uses the Saga pattern to manage distributed transactions:
1. Order is placed (with optional coupon code and required `Idempotency-Key` header)
2. Stock is verified and reserved (idempotently with optimistic locking and retry)
3. Payment is processed (idempotently, validating `paymentToken`)
4. Order is shipped
5. Order is marked as completed (`OrderCompletedEvent`)
6. Stock reservation is marked as `CONSUMED`
7. Coupon usage is saved (if a coupon was applied)
8. Order cache is evicted after commit, and notifications are sent

Each step publishes events that trigger the next step in the saga, with compensating actions and idempotency guards for failure and replay scenarios.

## Tech Stack

- **Java**: 21 (with virtual threads enabled)
- **Spring Boot**: 3.5.9
- **Spring Modulith**: 1.4.1 (`core`, `jpa`, `test`)
- **Spring Data JPA**: For database operations, entity graphs, and JPA Specifications
- **Spring Retry & AOP**: Declarative retries with exponential backoff and jitter
- **Spring Cache**: Caching for user order queries
- **Hibernate JPA ModelGen**: Type-safe static metamodel for product catalog specifications
- **Jackson Databind Nullable**: `JsonNullableModule` for partial `PATCH` updates
- **H2 Database**: In-memory database for development (console enabled at `/h2-console`)
- **Maven**: Build and dependency management

## Features

- Modular monolith architecture with strictly enforced bounded contexts and named public interfaces
- Event-driven communication between modules with Spring Modulith JPA event publication registry
- Saga pattern for distributed transaction management with safe compensation and replay handling
- Hexagonal architecture with ports and adapters
- REST API for order placement (idempotent via `Idempotency-Key`) and retrieval
- Product catalog with search, filtering, sorting, and pagination
- Product management with partial update support (`PATCH` with `JsonNullable`)
- Discount coupon system with validation rules (minimum amount, once per user, expiration with start/end date checks via injectable `Clock`)
- Reusable HTTP idempotency module in `common` with SHA-256 request hashing, response replay, conflict detection, and scheduled cleanup
- Global exception handling returning RFC 7807 `ProblemDetail` responses (`ControllerAdvice` and `IdempotencyControllerAdvice`)
- Order input validation (non-empty items, unique product IDs, positive non-null quantities, stock availability, and valid discounted amounts)
- Payment validation rejecting empty payment tokens and triggering stock rollback
- CORS configuration for the Angular frontend (`http://localhost:4200`)

## Consistency & Resilience Techniques

- **Order Creation Idempotency (`common.Idempotency`)**:
  - `POST /api/v1/orders` requires an `Idempotency-Key` header.
  - Keys are scoped per user using SHA-256(`userId:key`), and request bodies are fingerprinted using SHA-256.
  - Duplicate completed requests replay the stored JSON response.
  - Reusing a key with a different payload returns `422 Unprocessable Entity` (`IdempotencyConflictException`).
  - Concurrent duplicate requests still in progress return `409 Conflict` with `Retry-After: 1` (`IdempotencyInProgressException`).
  - Failed requests clean up their in-progress record so clients can retry.
  - Expired records older than 24 hours are purged by a `@Scheduled` job (configurable via `idempotency.cleanup-delay`, default `PT1H`).
- **Idempotent Stock Reservation (`StockReservationEntity`)**:
  - Tracks per-order reservation state (`RESERVED`, `CONSUMED`, `ROLLED_BACK`, `REJECTED`) using `@Version` optimistic locking and retry instead of pessimistic locks.
  - Prevents duplicate stock deduction, duplicate rollback, and compensation after order completion (`CONSUMED`).
  - Records `REJECTED` reservations on business failures and handles rollback-before-reservation edge cases.
- **Idempotent Payment Processing (`PaymentRecordEntity`)**:
  - Persists payment outcome (`PAID` / `FAILED`) per `orderId` using pessimistic locking lookup and duplicate-insert protection (`PaymentRecordInProgressException`) so payments are processed at most once.
- **Conditional Order State Transitions**:
  - `updateStatusIfPending` ensures orders transition atomically from `PENDING` to `COMPLETED` or `CANCELLED`.
- **Idempotent Coupon Usage**:
  - Enforced by a unique constraint on `order_id` in `coupon_usages` and duplicate-order checks in `CouponService.saveCouponUsage`.
- **Custom `@Retry` Annotation**:
  - Shared in `common.annotations.Retry` with exponential backoff and jitter (`delay = 100ms`, `multiplier = 2.0`, `random = true`, `maxAttempts = 4`).
  - Applied to stock reservation/consumption/rollback/cancellation and payment confirmation; `StockListener` runs with `Propagation.NOT_SUPPORTED` so retries execute in fresh transactions.

## Optimization Techniques

- **Order Caching with Post-Commit Eviction**: `@Cacheable("orders")` on user order queries, evicted on creation and via `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)` on `OrderCompletedEvent` and `OrderCanceledEvent`.
- **Entity Graph**: Avoids N+1 query issues when fetching orders and items.
- **Indexing**: Composite index `idx_coupon_usages_user_coupon` on `coupon_usages (user_id, coupon_id)` and unique constraint on `order_id`.
- **Pagination**: Offset pagination with dynamic filtering and sorting via JPA Specifications.
- **Hibernate JDBC Batching**: Configured with `batch_size=20`, `order_inserts=true`, `order_updates=true`, and `batch_versioned_data=true`.
- **Virtual Threads**: Enabled via `spring.threads.virtual.enabled=true`.

## Getting Started

### Prerequisites

- Java 21 or higher
- Maven 3.6 or higher

### Running the Application

```bash
# Using Maven wrapper
./mvnw spring-boot:run

# Or using Maven directly
mvn spring-boot:run
```

The application will start on the default port (8080).

### Building the Project

```bash
# Using Maven wrapper
./mvnw clean install

# Or using Maven directly
mvn clean install
```

## Project Structure

```
demo/src/main/java/com/example/demo/
├── common/                 # Shared open module
│   ├── Idempotency/        # Reusable HTTP idempotency service, entity, repository & advice
│   ├── annotations/        # Custom @Retry annotation (Spring Retry with jittered backoff)
│   ├── data/               # Shared data transfer records (OrderDetails, OrderedItem)
│   ├── events/             # Domain events
│   └── exceptions/         # Global ProblemDetail exception handling
├── order/                  # Order module
│   ├── application/        # OrderService & OrderValidator
│   ├── domain/             # Order domain models & status
│   ├── infra/              # Controllers, listeners, mappers, clients, DTOs, JPA entities
│   └── ports/              # Input/Output ports
├── stock/                  # Stock & Product catalog module
│   ├── application/        # StockService & ProductService
│   ├── domain/             # Product models, search requests, exceptions
│   ├── infra/              # Controllers, listener, mappers, specs, reservation store, entities
│   └── ports/              # Input (public-api) & Output ports
├── payment/                # Payment module
│   ├── application/        # PaymentService
│   ├── domain/             # Payment models & exceptions
│   ├── infra/              # OrderPaymentListener, payment record store & entity
│   └── ports/              # Input/Output ports
├── shipping/               # Shipping module
│   ├── application/        # ShippingService
│   ├── domain/             # Shipping domain model
│   ├── infra/              # ShippingListener
│   └── ports/              # Input port
└── coupon/                 # Coupon module
    ├── application/        # CouponService
    ├── domain/             # Coupon models & rule validators
    ├── infra/              # Controller, listener, mappers, repos, DTOs, entities
    ├── ports/              # Input/Output ports
    └── public_api/         # Exposed AppliedCouponSummary (@NamedInterface)

specifications/             # Acceptance specifications (boundaries, catalog, coupon, saga)
```

## API Endpoints

### Place Order

**POST** `/api/v1/orders`

Required header:
- `Idempotency-Key`: Unique key per logical order creation request (scoped per user).

Error responses for idempotency:
- `409 Conflict` (with `Retry-After: 1`) when a request with the same key is still in progress.
- `422 Unprocessable Entity` when the same key is reused with a different request body.

Request body:
```json
{
  "paymentToken": "token123",
  "couponCode": "SAVE10",
  "items": [
    {
      "productId": 1,
      "quantity": 2
    }
  ]
}
```

Response:
```json
{
  "id": 123,
  "totalPrice": 90.00,
  "totalBeforeDiscount": 100.00,
  "couponCode": "SAVE10",
  "items": [
    {
      "productName": "",
      "quantity": 2,
      "price": 50.00
    }
  ],
  "status": "PENDING"
}
```

### Get Orders by User

**GET** `/api/v1/orders`

Response:
```json
[
  {
    "id": 123,
    "totalPrice": 90.00,
    "totalBeforeDiscount": 100.00,
    "couponCode": "SAVE10",
    "items": [
      {
        "productName": "",
        "quantity": 2,
        "price": 50.00
      }
    ],
    "status": "COMPLETED"
  }
]
```

### Search Products

**GET** `/api/v1/products`

Query parameters:
- `page` (default: 0) - Page number
- `size` (default: 10) - Page size
- `sort` (default: "id") - Sort field
- `direction` (default: "asc") - Sort direction (asc/desc)
- `searchTerm` (optional) - Search term for product name
- `category` (optional) - Filter by category
- `minPrice` (optional) - Minimum price filter
- `maxPrice` (optional) - Maximum price filter

Response:
```json
{
  "data": [
    {
      "id": 1,
      "name": "Product Name",
      "description": "Product description",
      "category": "Electronics",
      "price": 50.00,
      "amountInStock": 100
    }
  ],
  "page": 0,
  "size": 10,
  "totalElements": 100
}
```

### Update Product

**PATCH** `/api/v1/products/{id}`

Request body:
```json
{
  "name": "Updated Name",
  "price": 55.00,
  "description": "Updated description",
  "amountInStock": 15
}
```

### Apply Coupon

**POST** `/api/v1/coupons/{couponCode}/applications`

Request body:
```json
{
  "userId": 1,
  "amount": 100.00
}
```

Response:
```json
{
  "discountAmount": 10.00,
  "originalAmount": 100.00,
  "discountType": "PERCENTAGE"
}
```

## Coupon Module

The coupon module provides discount functionality with flexible validation rules:

### Coupon Types

- **Fixed Discount**: Subtracts a fixed amount from the total
- **Percentage Discount**: Subtracts a percentage from the total

### Validation Rules

- **MINIMUM_AMOUNT**: Ensures the order total meets a minimum threshold
- **ONCE_PER_USER**: Restricts coupon usage to once per user
- **EXPIRATION**: Validates both start date (`startDate` — rejects with "Coupon is not yet active") and end date (`endDate` — rejects with "Coupon expired") using an injectable `Clock`

### Coupon Flow

1. Customer provides coupon code during order placement
2. System validates coupon code and applies validation rules
3. Discount is calculated and applied to order total
4. Upon successful order completion, coupon usage is recorded

## Event Flow

The order processing follows this event flow:

1. **OrderPlacedEvent**: Published when an order is created
2. **OrderProductStockVerifiedEvent**: Published when stock is verified and reserved
3. **OrderStockFailedEvent**: Published if stock verification fails or after stock rollback
4. **OrderPayedEvent**: Published when payment succeeds
5. **OrderPaymentFailedEvent**: Published when payment fails (e.g., empty payment token)
6. **OrderShippedEvent**: Published when order is shipped
7. **OrderCompletedEvent**: Published when the order transitions from `PENDING` to `COMPLETED` (triggers reservation consumption, coupon usage recording, and post-commit cache eviction)
8. **OrderCanceledEvent**: Published when the order transitions from `PENDING` to `CANCELLED` (triggers post-commit cache eviction)
9. **NotificationEvent**: Published for user notifications

## Specifications & Testing

### Acceptance Specifications

Behavior and module invariants are documented under [`specifications/`](specifications/README.md):
- `module-boundaries.md` — Module dependencies and public API boundaries
- `product-catalog.md` — Product search, filtering, sorting, pagination, and partial updates
- `coupon-application.md` — Discount calculation and validation rules
- `order-saga.md` — Saga lifecycle, compensation, idempotency, and recovery

### Running Tests

Run from the `demo` directory:

```bash
./mvnw test
```

The test suite includes 25 test classes covering:
- Module boundary verification (`ModuleBoundariesAcceptanceTest`)
- Order placement HTTP idempotency (`OrderPlacementIdempotencyAcceptanceTest`)
- Payment processing idempotency (`PaymentIdempotencyAcceptanceTest`)
- Stock reservation idempotency and completion (`StockReservationIdempotencyAcceptanceTest`, `StockReservationCompletionAcceptanceTest`)
- Saga flow, compensation recovery, and duplicate event handling (`OrderSagaAcceptanceTest`, `OrderSagaFlowAcceptanceTest`)
- Concurrent coupon order handling (`ConcurrentCouponOrderAcceptanceTest`)
- Coupon rules and edge cases (fixed, percentage, minimum order, once per user, start date, expiration, missing, without rules)
- Product catalog search and partial update acceptance tests
- Unit and repository tests for order service, validator, mapper, and controllers

### Database

The application uses an H2 in-memory database (`jdbc:h2:mem:testdb`). The schema is automatically created by Spring Data JPA (`create-drop`) and seeded via `DATA.sql`. The H2 console is available at `/h2-console`.

## License

This project is a demonstration project for educational purposes.
