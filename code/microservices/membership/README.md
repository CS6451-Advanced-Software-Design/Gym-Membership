# Membership service

The Part 1 Membership feature: the four plans and every membership's lifecycle (Trial, Active, Frozen, Lapsed, Cancelled). Port 8082 when run on its own, data in `memberships.json` on its own volume.

## How Chen et al. (2017) shaped it

| Step | What happened to the Part 1 code |
| --- | --- |
| 1. Purified DFD | Sign up, freeze, cancel, pay arrears and the daily checks drawn as operations (verbs) and data (nouns). `signUp()` alone is six operations (rule 1) |
| 2. Rules 3 and 4 | Each operation has one output; *membership* has seven producers, all of one kind |
| 2. Rule 5 | Open, record payment, freeze, unfreeze, cancel, restore and check memberships merge into **manage membership lifecycle → membership**. The State pattern already was that one operation |
| 3. Candidates | create plan + plan, check eligibility + decision, manage lifecycle + membership, register member + member, bill membership + invoice, charge card + payment result, send message + notification |
| Regroup (our step) | create plan, check eligibility and manage lifecycle form this service (plans have no store, eligibility only opens a membership). Register member is the Member service; billing and charging are Billing's. Send message stays an adapter in each service, as a service it would be a nano-service |

## API

The Part 1 paths, JSON and problems, which the gateway sends here:

| Method and path | Does |
| --- | --- |
| `GET /plans` | the four plans |
| `POST /memberships` | UC1 sign up: registers the member with the Member service, has Billing take the first charge |
| `GET /memberships/{id}` | a membership |
| `POST /memberships/{id}/freeze`, `/unfreeze` | UC5 |
| `POST /memberships/{id}/cancel` | UC6, with Billing's final bill |
| `POST /memberships/{id}/pay-arrears` | UC14, Billing charges the arrears |
| `POST /membership-checks` | UC13, also run at 05:00 every day |

For the other services, instead of reading memberships themselves:

| Method and path | Caller |
| --- | --- |
| `GET /memberships?memberId=` | Scheduling, Attendance: the member's current membership is the one not `CANCELLED` |
| `GET /memberships` | Billing: the monthly run, and families for the Family discount |
| `GET /memberships/{id}/access?at=2026-11-02T11:00:00` | Scheduling, Attendance: `canCheckIn`, `canBook`, `paysLateCancellationFee`, from the state and the plan together |
| `POST /memberships/{id}/bookings`, `/bookings/undo` | Scheduling: counts a Trial's 2 bookings |

## What it calls

| Service | Requests |
| --- | --- |
| Member (DineshReddy) | `GET /members?email=` (a list of 0 or 1 members, each with `memberId`), `POST /members` with the applicant's name, email, studentId, employer and familyId (the member, same `memberId` for a returning email) |
| Billing (Chirag) | `POST /invoices/first-month {membershipId, joined}`, `POST /invoices/final {membershipId}`, `POST /referral-credits {membershipId}`, `POST /arrears-payments {membershipId}`, `GET /memberships/{id}/invoices` |

These requests are the contract for the Member and Billing services, written out on `HttpMemberDirectory` and `HttpBilling`. Invoices use the JSON the monolith already returned for `GET /memberships/{id}/invoices`.

If Member or Billing doesn't answer within 2 s, the request gets a 503 problem. A sign-up that reaches Billing and fails removes its membership again (a compensating step), so the applicant can retry.

## Switching the gateway over

`MEMBERSHIP_URI` stays on the monolith until the Member service (DineshReddy) and the Billing service (Chirag) exist: sign-up registers the member with one and needs the first charge from the other. `MEMBER_URI` moves at the same time, since sign-up is what creates members. At the same switch, Scheduling and Attendance need to read memberships from the API above, because the monolith's own copy stops changing.
