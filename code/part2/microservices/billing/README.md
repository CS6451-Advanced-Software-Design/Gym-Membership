# Billing service

The Part 1 Billing feature: invoices, card payments, referral credits and penalties. Port 8085 when run on its own, data in `invoices.json` and `charges.json` on its own volume.

The code is Chirag's Part 1 Billing code moved over: `Invoice`, `Charge`, the discount Strategy (`DiscountPolicy`, `BestDiscount` and the Corporate, Family and Loyalty discounts), pro-rating, the referral cap, the early-exit fee, arrears, the frozen check and `BillingJob`. What changed is where `BillingAccountFactory` gets a membership and a member: it used to read `MembershipRepository` and `MemberRepository`, now it asks the Membership and Member services through two ports, `MembershipDirectory` and `MemberDirectory`.

## API

The Part 1 paths, JSON and problems, which the gateway sends here:

| Method and path | Does |
| --- | --- |
| `GET /memberships/{id}/invoices` | UC11, newest month first. 404 if the Membership service doesn't know the membership |
| `POST /billing-runs` `{period}` | UC7, also run at 06:00 on the first of every month |

For the other services, instead of calling Billing's use cases as methods (not routed by the gateway):

| Method and path | Caller | Answer |
| --- | --- | --- |
| `POST /invoices/first-month {membershipId, joined}` | Membership, at sign-up (UC1) | 201, the invoice |
| `POST /invoices/final {membershipId}` | Membership, at cancellation (UC6) | 201, the invoice |
| `POST /referral-credits {membershipId}` | Membership, for the referrer (BR-P3) | `{credit}`, 0 once the €60 cap is reached |
| `POST /arrears-payments {membershipId}` | Membership (UC14) | the invoices paid, `[]` if declined, 422 if none owed |
| `POST /charges {membershipId, type, amount}` | Scheduling and Attendance: `LATE_CANCELLATION`, `NO_SHOW`, `PREMIUM_SURCHARGE` | 201, the charge, which waits for the next invoice |

The first four are the contract in [HttpBilling](../membership/src/main/java/gym/membership/adapter/http/HttpBilling.java). Invoices use the JSON the monolith returned for `GET /memberships/{id}/invoices`.

## What it calls

| Service | Requests |
| --- | --- |
| Membership (Dhruv) | `GET /memberships/{id}` for the membership billed, `GET /memberships` for the monthly run and families (Family discount), `GET /plans` for prices |
| Member (DineshReddy) | `GET /members/{memberId}` for the employer (Corporate discount) and family |

Each bill or run asks for the plans and the membership list at most once, and each member once, so a run over *n* memberships makes about *n* + 2 requests, not *n*².

If Membership or Member doesn't answer within 2 s, the request gets a 503 problem. Notifications (invoice charged, payment declined, arrears paid) go to the in-process log adapter copied from the monolith, as in the Membership service, until the shared Notification adapter in the Member service exists.

## Switching the gateway over

`BILLING_URI` stays on the monolith until the Member service exists. Then `MEMBERSHIP_URI`, `MEMBER_URI` and `BILLING_URI` switch together in Compose and Railway, since a sign-up crosses all three.
