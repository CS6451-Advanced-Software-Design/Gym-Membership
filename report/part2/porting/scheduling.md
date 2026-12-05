# Chen's method on the Scheduling part

Working diagrams for porting the Part 1 Booking feature (book, cancel, waitlist, undo, the class timetable, and
attendance) with Chen, Li & Li (2017), shared between Bharat (booking rules, undo, the calls to Membership and
Billing) and DineshReddy (the schedule, module setup, JSON adapters, attendance, the notification adapter, CI
and the E2E tests). The notation follows [membership.md](membership.md): ovals are operations (verbs),
rectangles are data (nouns). Data stores (the JSON files) and external entities (the member, the clock) are
left out (§III-A). The code is in `code/part2/microservices/scheduling`.

## Step 1: purified DFD (manual)

Drawn from the Part 1 use cases (UC2 Book Class, UC3 Cancel Booking, UC8 Record Attendance, UC10 Manage Class
Schedule) and `BookingService`, `ScheduleService`, `AttendanceService` and the domain. Rule 1 splits
`BookingService.book()`, which both gave a place (or a waitlist spot) and charged the premium surcharge, and
`cancel()`, which both freed the place and charged the late fee.

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    details[class details]:::data --> add([add class]):::op --> gymclass[class]:::data
    gymclass --> upcoming([list upcoming classes]):::op --> schedule[schedule]:::data

    access[access decision]:::data --> book([book class]):::op --> b1[booking]:::data
    gymclass --> waitlist([join waitlist]):::op --> w1[class]:::data
    b1 --> surcharge([charge premium surcharge]):::op --> fee1[charge]:::data

    b1 --> cancel([cancel booking]):::op --> b2[booking]:::data
    b2 --> latefee([charge late-cancellation fee]):::op --> fee2[charge]:::data
    w1 --> promote([promote from waitlist]):::op --> w2[class]:::data
    promote --> s1([send message]):::op --> n1[notification]:::data

    b2 --> restore([restore booking]):::op --> b3[booking]:::data
    w2 --> leave([leave waitlist]):::op --> w3[class]:::data

    b1 --> attended([mark attended]):::op --> b4[booking]:::data
    b1 --> noshow([mark no-show]):::op --> b5[booking]:::data
    b5 --> noshowfee([charge no-show fee]):::op --> fee3[charge]:::data
```

Book class is give a place or join the waitlist, then (for a premium class) charge the surcharge. Cancel
booking is cancel, then (if late) charge the fee, then promote from the waitlist. Undo is the Command pattern
over book/cancel: it replays `restore` or `leave waitlist` (and hands a Trial booking back to Membership), so it
adds no new operation here. Fees are not refunded: Billing takes charges, not credits.
Record attendance (UC8) is mark attended or mark no-show, the second followed by the no-show fee.

## Step 2: condense (rules 3 to 5)

| Rule | Where it applies | Result |
| --- | --- | --- |
| 3: one output per operation | book class output a booking/waitlist place and a charge; cancel booking output a booking and a charge | already split in step 1, nothing more to do |
| 4: one producer type per data item | *charge* is produced by charge premium surcharge, charge late-cancellation fee, charge no-show fee | all three add a fee to a membership's invoice: no split |
| 4 | *booking* is produced by book, cancel, restore, mark attended, mark no-show | all five store the same booking (a new state): no split |
| 5: merge same operations with the same output type | charge premium surcharge, charge late-cancellation fee, charge no-show fee | **charge booking fee → charge** |
| 5 | mark attended, mark no-show | **record attendance → booking**, as in member.md's A3 |

*Add class* and *list upcoming classes* each have only one producer and stay as they are; together they are
Manage Class Schedule (UC10), kept apart from booking because adding and listing classes has nothing to do
with who holds a place in them (the same reason the monolith kept `ScheduleService` separate from
`BookingService`). *Join/leave waitlist* and *promote from waitlist* stay apart from *book*/*cancel*: BR-B1's
waitlist is its own rule, triggered by a full class rather than every booking.

### Merge log

| # | Merged operations | Into | Output |
| --- | --- | --- | --- |
| S-M1 | charge premium surcharge, charge late-cancellation fee, charge no-show fee | charge booking fee | charge |
| S-M2 | mark attended, mark no-show | record attendance | booking |

```mermaid
flowchart LR
    classDef op fill:#e8f0fe,stroke:#1a56db
    classDef data fill:#fff,stroke:#555

    details[class details]:::data --> add([add class]):::op --> gymclass[class]:::data
    gymclass --> upcoming([list upcoming classes]):::op --> schedule[schedule]:::data

    access[access decision]:::data & gymclass --> book([book class]):::op --> b1[booking]:::data
    gymclass --> waitlist([join / leave waitlist]):::op --> w1[class]:::data
    b1 --> cancel([cancel booking / restore]):::op --> b2[booking]:::data
    w1 --> promote([promote from waitlist]):::op --> w2[class]:::data
    promote --> s1([send message]):::op --> n1[notification]:::data

    b1 & b2 --> charge([charge booking fee]):::op --> fee[charge]:::data
    b2 --> record([record attendance]):::op --> b3[booking]:::data
    record --> fee
```

## Step 3: candidate microservices (operation + output data)

| # | Candidate | Part 1 code |
| --- | --- | --- |
| S1 | add class + list upcoming classes + schedule | `ManageScheduleUseCase`, `ScheduleService`, `GymClass` |
| S2 | book class + waitlist + booking | `BookClassUseCase`, `GymClass.joinWaitlist`, `Waitlist`, `Booking.book` |
| S3 | cancel booking + restore + booking | `CancelBookingUseCase`, `UndoBookingUseCase`, `Booking.cancel`/`restore` |
| S4 | promote from waitlist + notification | the waitlist half of `BookingService.cancel()`; C8 in membership.md |
| S5 | charge booking fee + charge | the surcharge/fee lines in `book()`/`cancel()`; B3 in billing.md |
| S6 | record attendance + booking | `RecordAttendanceUseCase`, `AttendanceService`; A3 in member.md |

## Step 4: regroup by data ownership (our addition)

| Service | Candidates | Why these belong together |
| --- | --- | --- |
| **Scheduling (Bharat: S2–S5; DineshReddy: S1, S6)** | S1 to S6 | *class* and *booking* are the same two data stores throughout: S1 adds to and reads the class timetable, S2–S4 all change who holds a place in a class, and S6 changes the same booking S2/S3 do, once it can no longer be booked, cancelled or undone. Splitting any of these apart would mean two services sharing one JSON file |
| Membership (Dhruv) | none, but it owns S2's input | *access decision* (state + plan rules, BR-B5) is Membership's, asked over HTTP (`Memberships`) instead of reading memberships.json, as in member.md's A2 |
| Billing (Chirag) | none, but it owns S5's effect | S5 asks Billing to add the fee to the membership's next invoice, the same `POST /charges` member.md's A4 would have used had attendance stayed there |
| none | the *send message* half of S4 | as in membership.md, a service that only writes a log line would be a nano-service |

**Where this stands:** S1 (the schedule) and S2–S4 (book, cancel, waitlist, undo, the surcharge and
late-cancellation fee) are built and tested. S6 (attendance) was originally drawn in member.md as A3, owned by
Member; it moved here instead, since S3 already owns the booking and the class S6 needs, and Billing's
no-show charge is the same call S5 already makes. See [member.md](member.md) for how that decision was made.

```mermaid
flowchart LR
    gateway[API gateway: Chirag]
    subgraph schedulingSvc [Scheduling service: Bharat + DineshReddy]
        S1([manage schedule + schedule])
        S2([book class + waitlist])
        S3([cancel / undo booking])
        S5([charge booking fee])
        S6([record attendance])
    end
    subgraph membershipSvc [Membership service: Dhruv]
        C4([manage lifecycle + membership])
    end
    subgraph billingSvc [Billing service: Chirag]
        B3([record charge + charge])
    end
    gateway -->|"/classes/**"| S1
    gateway -->|"/classes/{id}/bookings, /bookings/**, /members/{id}/bookings/undo"| S2
    gateway -->|"/bookings/{id}/attended, /bookings/{id}/no-show"| S6
    S2 & S3 -->|"GET /memberships?memberId=, /memberships/{id}/access?at=, POST /memberships/{id}/bookings, POST .../bookings/undo"| C4
    S5 & S6 -->|"POST /charges"| B3
```

Each arrow between services is a data flow in the condensed DFD between two operations that ended up in
different services; every one of them is built.

With no transaction across services, booking a place is a small saga: S2 first records the Trial booking with
Membership (which can be taken back), then charges the premium surcharge last (which can't, as Billing takes no
credits). If the charge fails, the Trial booking is handed back and the member gets a 503 with nothing kept. A
member promoted from the waitlist whose charge fails keeps their turn, rather than losing the place. Any call to
a service that is down answers 503.

## Diary

| Date | What | Who |
| --- | --- | --- |
| 30 Nov | Agreed the split: Bharat takes booking rules, waitlist, undo and the Membership/Billing calls (S2–S5); DineshReddy takes the schedule, module setup, JSON adapters, Compose, CI and the E2E tests (S1) | Bharat, DineshReddy |
| 1 Dec | Booking domain and ports (`Booking`, `Waitlist`, `NoShows`; `Memberships`, `Billing` and the repositories), PR #198 | Bharat |
| 1 Dec | `BookingService`: the booking rules, waitlist promotion, late-cancellation fee, premium surcharge and the saga above (S2–S5), PR #200 | Bharat |
| 1 Dec | Undo with the Command pattern (`BookClassCommand`, `CancelBookingCommand`, `BookingCommandService`), PR #202 | Bharat |
| 1 Dec | HTTP clients `HttpMemberships` and `HttpBilling` for the calls in step 4, PR #203 | Bharat |
| 2 Dec | Booking endpoints with the Part 1 URLs (book, cancel, undo) and the `ErrorHandler`, PR #204 | Bharat |
| 2 Dec | Merged `feat/scheduling` with `main`'s `member`/`billing` work, rebuilt the module scaffold (`SchedulingApplication`, `application.properties`) that had been dropped, added the JSON adapters for `BookingRepository`/`GymClassRepository`, the `/classes` endpoints (S1), and the notification adapter `BookingService` already depended on | DineshReddy |
| 2 Dec | Moved attendance (S6) here from Member, since the booking, the class and the Billing call it needs are already here, keeping the Part 1 URLs (`/bookings/{id}/attended`, `/no-show`) unchanged, only which service answers them | DineshReddy |
| 2 Dec | Ran the whole system with `docker compose up --build` and every booking path through the gateway. Found that the gateway still sends `/memberships` and billing to the monolith, so a member who signs up there can't book until `MEMBERSHIP_URI` and `BILLING_URI` move to the services | Bharat |
| 2 Dec | Bharat flagged that moving attendance into Scheduling (above) was a different design from what Bharat had proposed earlier (Member answering and calling Scheduling's URLs, Member charging the no-show fee) and had not been agreed beforehand; Bharat agreed the same day that DineshReddy's Scheduling version is better, since Scheduling already owns the booking and the Billing call, so it is one fewer cross-service hop with no shared data | Bharat, DineshReddy |
