# PickupMate 2.0 — material matching slice

This branch adds a separate **sample-only** marketplace screen and endpoint to the existing Java 21 + Spring Boot project. The original dispatch code and home page are unchanged. No AI account, subscription, API key, payment or real customer information is needed.

## Run
From the repository root, use JDK 21 and Maven 3.9+:

```sh
mvn test
mvn spring-boot:run
```

Visit http://127.0.0.1:8081/marketplace.html . The original dispatch desk remains at http://127.0.0.1:8081/ .

1. Submit the prefilled request without dimensions. It asks for width and height.
2. Set both dimensions to 300 mm. With 8 grey tiles, ₹550 and two sellers, you receive A × 5 at ₹310 and B × 3 at ₹190, total ₹500.
3. Change budget to ₹499: the cheapest plan is ₹500, so no eligible recommendation.
4. Restore ₹550 and choose B out of stock: A × 5 + D × 3 costs ₹530.
5. Switch to whole lots only with B out of stock: D's eight tiles cost ₹570, so no eligible recommendation.

## API contract
`POST /api/marketplace/match` accepts the structured fields below. Money is integer paise (₹1 = 100 paise); the request budget includes delivery. Sample data is fixed except for the scenario.

```json
{
  "material": "floor tiles",
  "shade": "grey",
  "widthMm": 300,
  "heightMm": 300,
  "locality": "Anna Nagar",
  "quantity": 8,
  "budgetPaise": 55000,
  "maxSellers": 2,
  "scenario": "NORMAL"
}
```

Outcomes:
- `NEEDS_DETAILS`: missing required fields, including dimensions; no guessed values.
- `MATCHED`: allocation lines, delivered total, remaining budget.
- `OVER_BUDGET`: cheapest compatible total, but no offered allocations.
- `NO_MATCH`: exact quantity cannot be fulfilled within the seller limit.
- HTTP 400: invalid numeric inputs, unsupported scenario, malformed JSON etc.

## How the engine works
`MaterialMatcher.java` uses dynamic programming. It filters exact material, shade, dimensions and locality, then considers each distinct seller once. The state `dp[q][s]` stores the cheapest total for exactly q units from s sellers. Transitions try every feasible quantity from the next seller, paying delivery once. Whole-lot listings allow only their entire stock. Among equally priced plans prefer fewer sellers, then stable seller IDs/quantities. Cost uses long integer paise; no floating-point accounting.

With N eligible offers, Q requested units, and S maximum sellers, the state transitions cost O(N × Q² × S) time; comparing/copying plans adds up to O(S) per transition. Two DP layers use O(Q × S) states plus their allocation lists. Bounds: 100 offers, 200 items, five sellers. The sample uses two sellers by default.

**What it proves:** an exact allocation can be better than choosing the first or cheapest single seller. A cheap incompatible dark-grey lot is excluded; a seller's full lot can exceed budget but a permitted partial lot may be useful. A deterministic solver can be validated independently (including against a brute-force oracle), unlike asking an LLM to invent inventory or prices.

## Scope and next steps
- This is not a production marketplace and it does not use an LLM yet. A future English/Tamil/Tanglish parser can populate the same request and ask for missing information; Java remains the source of truth for eligibility, availability and totals.
- Offers are in-memory **synthetic inventory**; the existing project still runs its dispatch database in H2. No inventory mutations/reservations, real location/delivery quotes, payments, login, OCR or AI integration are included.
- One offer per compatible seller is supported; real listings may require seller-level aggregation, delivery-zone pricing, product/batch/finish validation, database locking and reservation expiry.
- Matching identical sample metadata does not guarantee real-world tile compatibility; a buyer should verify grade, finish, batch, condition, etc.

Interview walkthrough: start with request validation, show the table of offers and the DP states, explain one delivery fee per seller, then run tests for budget boundaries, stockout, whole lots, compatibility and deterministic ties. Explain honestly that the feature was built with AI assistance and that further implementation is planned.

The existing dispatch demo remains separate; this branch is intended for review and local testing before any merge or deployment.
