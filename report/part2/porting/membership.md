# Chen's method on the Membership part

Working diagrams for porting Dhruv's Part 1 code (sign up, freeze/unfreeze, cancel, pay arrears, daily checks, plans) with Chen, Li & Li (2017). Ovals are operations (verbs), rectangles are data (nouns), as in the paper's purified DFD. Data stores (the JSON files) and external entities (the member, the card, the clock) are left out (§III-A). The code is in `code/part2/microservices/membership`. In the Part 2 split, the Member service is DineshReddy's and Billing is Chirag's; they appear here because Membership's data flows reach them.

## Step 1: purified DFD (manual)

Drawn from the Part 1 use cases and `MembershipService`, `MembershipDailyChecksService` and the domain. Rule 1 splits `signUp()`, which did six things, into six operations.

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    details[sign-up details]:::data --> register([register member]):::op --> member[member]:::data
    ptype[plan type]:::data --> create([create plan]):::op --> plan[plan]:::data
    details --> eligible([check eligibility]):::op
    plan --> eligible --> decision[eligibility decision]:::data
    member --> open([open membership]):::op
    plan --> open
    decision --> open
    open --> ms1[membership]:::data --> billFirst([bill first month]):::op --> inv1[invoice]:::data
    inv1 --> record([record payment]):::op --> ms2[membership]:::data
    code[referral code]:::data --> credit([credit referral]):::op --> refcredit[referral credit]:::data
    inv1 --> credit

    freq[freeze request]:::data --> freeze([freeze membership]):::op --> ms3[membership]:::data
    ms3 --> unfreeze([unfreeze membership]):::op --> ms4[membership]:::data
    ms2 --> cancel([cancel membership]):::op --> ms5[membership]:::data --> billFinal([bill final month]):::op --> inv2[invoice]:::data
    arrears[arrears]:::data --> charge([charge card]):::op --> result[payment result]:::data --> restore([restore membership]):::op --> ms6[membership]:::data
    today[today's date]:::data --> check([check memberships]):::op --> ms7[membership]:::data
    inv1 --> check

    ms1 --> s1([send message]):::op --> n1[notification]:::data
    ms3 --> s2([send message]):::op --> n2[notification]:::data
    ms5 --> s3([send message]):::op --> n3[notification]:::data
    ms7 --> s4([send message]):::op --> n4[notification]:::data
```

## Step 2: condense (rules 3 to 5)

| Rule | Where it applies | Result |
| --- | --- | --- |
| 3: one output per operation | `signUp()` output a member, a membership, an invoice and a notification | already split in step 1, nothing more to do |
| 4: one producer type per data item | *membership* is produced by open, record payment, freeze, unfreeze, cancel, restore and check memberships | all seven change a membership's state, so they are one type: no split |
| 5: merge same operations with the same output type | the seven above | **manage membership lifecycle → membership** |
| 5 | bill first month, bill final month | **bill membership → invoice** |
| 5 | the four send message operations | **send message → notification** |

### Merge log

| # | Merged operations | Into | Output |
| --- | --- | --- | --- |
| M1 | open, record payment, freeze, unfreeze, cancel, restore, check memberships | manage membership lifecycle | membership |
| M2 | bill first month, bill final month | bill membership | invoice |
| M3 | send message (×4) | send message | notification |

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    details[sign-up details]:::data --> register([register member]):::op --> member[member]:::data
    ptype[plan type]:::data --> create([create plan]):::op --> plan[plan]:::data
    details --> eligible([check eligibility]):::op --> decision[eligibility decision]:::data
    plan --> eligible
    member & plan & decision & request[freeze / cancel / date / payment result]:::data --> lifecycle([manage membership lifecycle]):::op --> membership[membership]:::data
    membership --> bill([bill membership]):::op --> invoice[invoice]:::data --> lifecycle
    arrears[arrears]:::data --> charge([charge card]):::op --> result[payment result]:::data
    code[referral code]:::data --> credit([credit referral]):::op --> refcredit[referral credit]:::data
    membership --> send([send message]):::op --> notification[notification]:::data
```

## Step 3: candidate microservices (operation + output data)

| # | Candidate | Part 1 code |
| --- | --- | --- |
| C1 | register member + member | `Member`, `MemberRepository`, the first lines of `signUp()`; Member service (DineshReddy) |
| C2 | create plan + plan | `Plan` and its four subclasses, `PlanFactory` |
| C3 | check eligibility + eligibility decision | `Plan.checkEligible`, `StudentPlan` |
| C4 | manage membership lifecycle + membership | `Membership`, the five states, `MembershipStateFactory`, the daily checks |
| C5 | bill membership + invoice | Billing (Chirag) |
| C6 | charge card + payment result | `PaymentGateway`, Billing (Chirag) |
| C7 | credit referral + referral credit | `creditReferral`, Billing (Chirag) |
| C8 | send message + notification | `NotificationSender`, `EventNotificationSender` |

Eight candidates from one feature: the fine granularity the paper's own case studies show.

## Step 4: regroup by data ownership (our addition)

| Service | Candidates | Why these belong together |
| --- | --- | --- |
| Member (DineshReddy) | C1 | the only producer of *member*; everyone else only reads it |
| **Membership (Dhruv)** | C2, C3, C4 | a plan has no store and nobody else creates one; eligibility only exists to open a membership; both always change with the lifecycle |
| Billing (Chirag) | C5, C6, C7 | invoices, payments and credits are all money on one account |
| none | C8 | a service that only writes a log line is a nano-service, so each service keeps the notification adapter |

```mermaid
flowchart LR
    gateway[API gateway: Chirag]
    subgraph memberSvc [Member service: DineshReddy]
        C1([register member + member])
    end
    subgraph membershipSvc [Membership service: Dhruv]
        C2([create plan + plan])
        C3([check eligibility + decision])
        C4([manage lifecycle + membership])
    end
    subgraph billingSvc [Billing service: Chirag]
        C5([bill membership + invoice])
        C6([charge card + payment result])
        C7([credit referral + credit])
    end
    gateway -->|"/members/{id}"| C1
    gateway -->|"/plans, /memberships/**, /membership-checks"| C4
    C4 -->|"GET /members?email=, POST /members"| C1
    C4 -->|"POST /invoices/first-month, /invoices/final, /referral-credits, /arrears-payments"| C5
    C5 -->|"GET /memberships/{id}/invoices"| C4
```

Each arrow between services is a data flow the condensed DFD has between two operations that ended up in different services.
