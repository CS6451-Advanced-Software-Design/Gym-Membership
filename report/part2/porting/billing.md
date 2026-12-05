# Chen's method on the Billing part

Working diagrams for porting Chirag's Part 1 Billing code (first and final bills, the monthly run, penalties, referral credits, arrears, viewing invoices) with Chen, Li & Li (2017). The notation follows [membership.md](membership.md): ovals are operations (verbs), rectangles are data (nouns). Data stores (the JSON files) and external entities (the member, the card, the clock) are left out (§III-A). The code is in `code/part2/microservices/billing`.

[membership.md](membership.md) already has *bill first month* and *bill final month*, with *membership* in and *invoice* out. This file opens those two operations up and adds the rest of `BillingService`.

## Step 1: purified DFD (manual)

Drawn from the Part 1 use cases (UC1, UC6, UC7, UC11, UC14) and `BillingService`, `BillingAccountFactory` and the domain. Rule 1 splits the private `bill()`, which did five things (gathered waiting charges, took off the discount, issued the invoice, charged the card, sent the message), and `BillingAccountFactory.account()`, which read a membership, a member, the family and the plan.

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    ms[membership]:::data --> gather([gather billing account]):::op
    member[member]:::data --> gather
    plan[plan]:::data --> gather
    family[family memberships]:::data --> gather
    gather --> account[billing account]:::data

    joined[join date]:::data --> prorate([pro-rate plan fee]):::op
    account --> prorate --> fee1[charge]:::data
    today[today's date]:::data --> select([select memberships to bill]):::op
    account --> select --> due[memberships due]:::data --> monthly([add monthly fee]):::op --> fee2[charge]:::data
    account --> exit([add early-exit fee]):::op --> fee3[charge]:::data
    outcome[booking outcome]:::data --> penalty([record penalty]):::op --> fee4[charge]:::data
    code[referral code]:::data --> credit([credit referral]):::op --> refcredit[referral credit]:::data

    account --> discount([calculate discount]):::op --> disc[discount]:::data
    fee1 & fee2 & fee3 & fee4 & refcredit & disc --> issue([issue invoice]):::op --> inv1[invoice]:::data
    inv1 --> charge1([charge card]):::op --> result1[payment result]:::data --> settle1([settle invoice]):::op --> inv2[invoice]:::data

    inv2 --> arrears([total arrears]):::op --> owed[arrears]:::data --> charge2([charge card]):::op --> result2[payment result]:::data --> settle2([settle invoices]):::op --> inv3[invoice]:::data

    inv2 --> s1([send message]):::op --> n1[notification]:::data
    result2 --> s2([send message]):::op --> n2[notification]:::data
```

Bill first month is now pro-rate plan fee, then issue, charge and settle. Bill final month is add early-exit fee, then the same three. The monthly run is select memberships, then add monthly fee, then the same three.

## Step 2: condense (rules 3 to 5)

| Rule | Where it applies | Result |
| --- | --- | --- |
| 3: one output per operation | `bill()` output charges, an invoice, a payment and a notification | already split in step 1, nothing more to do |
| 4: one producer type per data item | *charge* is produced by pro-rate plan fee, add monthly fee, add early-exit fee and record penalty | all four add an amount owed to the account, so they are one type: no split |
| 4 | *invoice* is produced by issue invoice, settle invoice and settle invoices | all three write the same invoice (new, then paid or unpaid): no split |
| 5: merge same operations with the same output type | pro-rate plan fee, add monthly fee, add early-exit fee, record penalty | **record charge → charge** |
| 5 | issue invoice, settle invoice, settle invoices | **bill membership → invoice**, Dhruv's merge M2 with the steps it hid |
| 5 | charge card (×2) | **charge card → payment result** |
| 5 | send message (×2) | **send message → notification** |

*Credit referral* is not merged into record charge: its output, *referral credit*, is a different data item (taken off what is owed, and capped at €60 a year), so rule 5 doesn't apply. This keeps it as membership.md's candidate C7. *Total arrears* has only one producer and stays as it is.

### Merge log

| # | Merged operations | Into | Output |
| --- | --- | --- | --- |
| B-M1 | pro-rate plan fee, add monthly fee, add early-exit fee, record penalty | record charge | charge |
| B-M2 | issue invoice, settle invoice, settle invoices (with bill first month and bill final month from M2) | bill membership | invoice |
| B-M3 | charge card (×2) | charge card | payment result |
| B-M4 | send message (×2) | send message | notification |

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    ms[membership, member, plan, family]:::data --> gather([gather billing account]):::op --> account[billing account]:::data
    today[today's date]:::data --> select([select memberships to bill]):::op
    account --> select --> due[memberships due]:::data
    account & due & request[join date / outcome]:::data --> record([record charge]):::op --> charge[charge]:::data
    code[referral code]:::data --> credit([credit referral]):::op --> refcredit[referral credit]:::data
    account --> discount([calculate discount]):::op --> disc[discount]:::data
    charge & refcredit & disc & result[payment result]:::data --> bill([bill membership]):::op --> invoice[invoice]:::data
    invoice --> arrears([total arrears]):::op --> owed[arrears]:::data
    invoice & owed --> pay([charge card]):::op --> result
    invoice --> send([send message]):::op --> notification[notification]:::data
```

## Step 3: candidate microservices (operation + output data)

| # | Candidate | Part 1 code |
| --- | --- | --- |
| B1 | gather billing account + billing account | `BillingAccountFactory`, `BillingAccount` |
| B2 | select memberships to bill + memberships due | the loop at the top of `run()` (cancelled, frozen, already billed) |
| B3 | record charge + charge | `Charge`, `ChargeType`, `record()`, the fee lines of `billFirstMonth()`, `billFinal()` and `run()` |
| B4 | credit referral + referral credit | `creditReferral()`; C7 in membership.md |
| B5 | calculate discount + discount | `DiscountPolicy`, `BestDiscount` and the three discounts (Strategy) |
| B6 | bill membership + invoice | `Invoice`, `bill()`, `invoicesFor()`; C5 in membership.md |
| B7 | total arrears + arrears | the first half of `payArrears()` |
| B8 | charge card + payment result | `PaymentGateway`, `FakePaymentGateway`; C6 in membership.md |
| B9 | send message + notification | `NotificationSender`; C8 in membership.md |

## Step 4: regroup by data ownership (our addition)

| Service | Candidates | Why these belong together |
| --- | --- | --- |
| **Billing (Chirag)** | B1 to B8 | *charge*, *invoice* and *payment result* are all money on one account. B6 reads every charge B3 and B4 produce, and B7 and B8 change the invoices B6 issues. Split up, every bill would cross a service boundary several times |
| Membership (Dhruv) | none, but it owns B1's inputs | *membership*, *plan* and *family memberships* are Membership's data, so B1 asks for them over HTTP instead of reading memberships.json |
| Member (DineshReddy) | none, but it owns B1's input | *member* (employer and family) for the Corporate and Family discounts |
| none | B9 | as in membership.md, a service that only writes a log line would be a nano-service |

*Billing account* is never stored. B1 rebuilds it from Membership's and Member's answers for every bill, so the data flows into B1 are the only ones that cross into another service.

```mermaid
flowchart LR
    gateway[API gateway: Chirag]
    subgraph billingSvc [Billing service: Chirag]
        B1([gather billing account])
        B6([bill membership + invoice])
        B3([record charge + charge])
        B4([credit referral])
    end
    subgraph membershipSvc [Membership service: Dhruv]
        C4([manage lifecycle + membership])
    end
    subgraph memberSvc [Member service: DineshReddy]
        C1([register member + member])
    end
    scheduling[Scheduling, Attendance]
    gateway -->|"/memberships/{id}/invoices, /billing-runs"| B6
    C4 -->|"POST /invoices/first-month, /invoices/final, /arrears-payments"| B6
    C4 -->|"POST /referral-credits"| B4
    scheduling -->|"POST /charges"| B3
    B1 -->|"GET /memberships/{id}, GET /memberships, GET /plans"| C4
    B1 -->|"GET /members/{memberId}"| C1
```

Each arrow between services is a data flow in the condensed DFD between two operations that ended up in different services.
