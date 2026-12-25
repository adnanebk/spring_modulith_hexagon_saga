---
name: atdd-specification
description: Creates Specification by Example documents with concrete input/output examples, business rules, and edge cases to define feature behavior before writing acceptance tests or code. Use when drafting new feature specifications, refining requirements, or preparing examples for ATDD.---
---

# Skill: Creating ATDD Specifications by Example

## Overview

Acceptance Test-Driven Development (ATDD) relies on **Specification by Example** (SbE). Instead of relying on abstract technical documentation (like OpenAPI/Swagger specs) or rigid keywords, developers, QA, and business stakeholders collaborate to define how a feature should behave using concrete, real-world examples, tables, and plain language.

## Core Principles

1. **No Technical Jargon:** Describe *what* the system does, not *how* it does it (avoid mentioning JSON keys, HTTP status codes, database tables, or UI selectors unless strictly required for business meaning).

2. **Concrete Over Abstract:** Replace vague terms like "valid user" or "large amount" with real data (e.g., `alice@example.com`, `$1,500.00`).

3. **One Rule per Example:** Keep each example focused on verifying a single business rule or outcome.

4. **Shared Language:** Use the exact terminology spoken by the domain experts (Ubiquitous Language).

## Structure of a Specification

Every specification file should follow this structure:

1. **Feature Title & Goal:** Why are we building this? (Value proposition).

2. **Business Rules:** High-level bullet points summarizing the constraints.

3. **Examples:** Concrete illustrations using tables, direct statements, or state-transition matrices.

## Formats for Writing Examples

Choose the format that makes the business rule easiest to read and verify:

* **Example Tables (Decision Tables):** Best for rules with multiple inputs, calculations, or boundary conditions.

* **Direct Example Statements:** Best for simple cause-and-effect rules or error messages.

* **State-Transition Matrices:** Best for workflows where an item changes status over time.

## Concrete Examples

### Example 1: Direct Example Statements (Promotional Discount Codes)

**Feature:** Promotional Discount Codes
*Shoppers can apply a discount code at checkout to save money on their order.*

**Business Rules:**

* Code `SUMMER20` gives **20% off** orders of **\$50.00 or more**.

* Orders below **\$50.00** cannot use `SUMMER20` and must show the exact remaining amount needed.

**Examples:**

* **Valid discount:** A shopper with **\$100.00** in their cart applies **`SUMMER20`**. The discount is **\$20.00**, and the new total is **\$80.00**.

* **Below minimum spend:** A shopper with **\$40.00** in their cart applies **`SUMMER20`**. The code is rejected, the total remains **\$40.00**, and the message shown is: *"Add \$10.00 more to use SUMMER20"*.

### Example 2: Decision Table (Shipping Fee Calculation)

**Feature:** Shipping Fee Calculation
*Shipping cost depends on the order total and customer membership status.*

**Business Rules:**

* Standard customers pay **\$5.99** for shipping on orders under **\$50.00**, and **\$0.00** on orders of **\$50.00 or more**.

* VIP customers always receive free shipping regardless of order total.

**Examples:**

| Membership | Cart Total | Shipping Fee | Reason / Note | 
| ----- | ----- | ----- | ----- | 
| Standard | \$25.00 | \$5.99 | Below free shipping threshold (\$50) | 
| Standard | \$49.99 | \$5.99 | Just below threshold | 
| Standard | \$50.00 | \$0.00 | Meets free shipping threshold | 
| VIP | \$10.00 | \$0.00 | VIPs always get free shipping | 

### Example 3: State-Transition Table (Canceling an Order)

**Feature:** Canceling an Order
*Customers can cancel orders only before they are shipped.*

**Examples:**

| Order ID | Current Status | Customer Action | Result | New Status | Message / Side Effect | 
| ----- | ----- | ----- | ----- | ----- | ----- | 
| `#1042` | Processing | Request Cancellation | Allowed | Canceled | Full refund initiated to original payment method | 
| `#1043` | Shipped | Request Cancellation | Denied | Shipped | *"Order already shipped. Please initiate a return after delivery."* | 
| `#1044` | Delivered | Request Cancellation | Denied | Delivered | *"Order already delivered. Please initiate a return."* | 

## Anti-Patterns to Avoid (Bad vs. Good)

| Bad (Too Technical / Vague) | Good (Example-Driven / Clear) | 
| ----- | ----- | 
| `POST to /api/v1/users with valid JSON returns 200 OK` | `Sarah signs up with "sarah@example.com" -> Account is created and welcome email is sent` | 
| `A user with a lot of points gets a reward` | `Mark has 500 loyalty points -> Unlocks a $10.00 voucher` | 
| `Database updates the status column to 2` | `Subscription moves from "Trial" to "Active"` | 

## Checklist Before Starting Development

* \[ \] Does every example illustrate **one** clear business rule?

* \[ \] Are real, concrete values used instead of placeholders?

* \[ \] Can a non-technical stakeholder read and confirm every example is correct?

* \[ \] Are edge cases and error states covered in the tables or statements?

* \[ \] Is the specification free of API routes, payloads, and UI implementation details?