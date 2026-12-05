# Chen's method on the Member part

Working diagrams for porting DineshReddy's Part 1 Member code (viewing a profile, checking in) and Attendance
(marking a booking attended or a no-show, folded in here rather than staying a fifth, very thin service) with
Chen, Li & Li (2017). The notation follows [membership.md](membership.md): ovals are operations (verbs),
rectangles are data (nouns). Data stores (the JSON files) and external entities (the member, the clock) are
left out (§III-A). The code is in `code/part2/microservices/member`.

[membership.md](membership.md) already has *register member* as C1, with *sign-up details* in and *member*
out. This file opens Member's other operations up: viewing a profile, checking in, and recording attendance.

## Step 1: purified DFD (manual)

Drawn from the Part 1 use cases (UC: Check In, UC8 Record Attendance) and `MemberService`,
`AttendanceService` and the domain. In the monolith, `AttendanceService` read `BookingRepository` and
`GymClassRepository` directly, kept apart from `BookingService` only because a started class can no longer be
booked, cancelled or undone (never the two at once); the data it touches is still the booking, so it is drawn
with Scheduling's.

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    details[sign-up details]:::data --> register([register member]):::op --> member[member]:::data
    member --> checkin([check in]):::op
    decision[access decision]:::data --> checkin --> visit[check-in]:::data
    visit --> s1([send message]):::op --> n1[notification]:::data

    booking[booking]:::data --> attended([mark attended]):::op --> b1[booking]:::data
    booking --> noshow([mark no-show]):::op --> b2[booking]:::data
    b2 --> fee([charge no-show fee]):::op --> charge[charge]:::data
```

*Check in* is `MemberService.checkIn()`, which in the monolith found the current membership itself and asked
`Membership.canCheckIn`; now that whole decision (BR-M1's Off-Peak hours included) is one input, *access
decision*, asked of Membership. *Mark attended* and *mark no-show* are `AttendanceService`'s two methods;
*charge no-show fee* is the one line in `markNoShow()` that calls `RecordChargeUseCase`.

## Step 2: condense (rules 3 to 5)

| Rule | Where it applies | Result |
| --- | --- | --- |
| 3: one output per operation | *check in* output a check-in and a notification | already split in step 1, nothing more to do |
| 4: one producer type per data item | *booking* is produced by mark attended and mark no-show | both change a booking's status, so they are one type: no split |
| 5: merge same operations with the same output type | mark attended, mark no-show | **record attendance → booking** |

*Check in* and *charge no-show fee* each have only one producer and stay as they are. *Send message* is left
unmerged with the rest of the system's four send-message operations, as [membership.md](membership.md)'s M3
already covers (every service keeps its own copy of the adapter, C8/B9).

### Merge log

| # | Merged operations | Into | Output |
| --- | --- | --- | --- |
| A-M1 | mark attended, mark no-show | record attendance | booking |

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    details[sign-up details]:::data --> register([register member]):::op --> member[member]:::data
    member & decision[access decision]:::data --> checkin([check in]):::op --> visit[check-in]:::data
    visit --> send([send message]):::op --> notification[notification]:::data
    booking[booking]:::data --> record([record attendance]):::op --> updated[booking]:::data --> fee([charge no-show fee]):::op --> charge[charge]:::data
```

## Step 3: candidate microservices (operation + output data)

| # | Candidate | Part 1 code |
| --- | --- | --- |
| A1 | register member + member | `Member`, `MemberRepository`; C1 in membership.md |
| A2 | check in + check-in | `CheckIn`, `CheckInRepository`, `MemberService.checkIn` |
| A3 | record attendance + booking | `AttendanceService.markAttended`, `markNoShow` |
| A4 | charge no-show fee + charge | the `RecordChargeUseCase` call in `markNoShow`; B3 in billing.md |
| A5 | send message + notification | `NotificationSender`, `EventNotificationSender`; C8 in membership.md |

## Step 4: regroup by data ownership (our addition)

| Service | Candidates | Why these belong together |
| --- | --- | --- |
| **Member (DineshReddy)** | A1, A2 | *member* and *check-in* are Member's own data |
| Membership (Dhruv) | none, but it owns A2's input | *access decision* (`canCheckIn`) is Membership's, asked over HTTP instead of reading a shared repository |
| Scheduling (Bharat + DineshReddy) | A3, but moved here instead of Member | *booking* lives in Scheduling's own `bookings.json`, and checking it has started needs the class, also Scheduling's. Keeping A3 with Member would have meant Member calling back into Scheduling for the very same data, with nothing gained from the split |
| Billing (Chirag) | none, but it owns A4's effect | A4 asks Billing to charge the no-show fee, the same `POST /charges` Scheduling uses for late cancellations and premium classes (B3 in billing.md), now called directly from Scheduling rather than crossing back through Member |
| none | A5 | as in membership.md, a service that only writes a log line would be a nano-service |

**Where this stands:** A1 (register, find by email) and A2 (check in, calling Membership for the access
decision) are built and tested, here in Member. A3 moved to Scheduling during the shared-scheduling rebalance
(2 Dec) rather than staying here — see [scheduling.md](scheduling.md) for its diagrams. A3's gateway route
(`/bookings/{bookingId}/attended`, `/bookings/{bookingId}/no-show`) is unchanged; only which service answers
it changed, from the monolith/Member to Scheduling.

```mermaid
flowchart LR
    gateway[API gateway: Chirag]
    subgraph memberSvc [Member service: DineshReddy]
        A1([register member + member])
        A2([check in + check-in])
    end
    subgraph membershipSvc [Membership service: Dhruv]
        C4([manage lifecycle + membership])
    end
    subgraph schedulingSvc [Scheduling service: Bharat + DineshReddy]
        S1([booking + waitlist])
        A3([record attendance + booking])
    end
    subgraph billingSvc [Billing service: Chirag]
        B3([record charge + charge])
    end
    gateway -->|"/members/{id}, /members/{id}/check-ins"| A1
    gateway -->|"/bookings/{id}/attended, /bookings/{id}/no-show"| A3
    C4 -->|"GET /members?email=, POST /members"| A1
    A2 -->|"GET /memberships?memberId=, /memberships/{id}/access?at="| C4
    A3 -->|"reads and saves the same booking, in-process"| S1
    A3 -->|"POST /charges"| B3
```

A3 moved from Member onto Scheduling (2 Dec): every solid arrow here is built. See
[scheduling.md](scheduling.md) for A3's own Chen diagrams.
