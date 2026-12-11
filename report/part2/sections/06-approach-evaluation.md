# Evaluation of the Approach {#approach-evaluation}

Chen's method (Chen, Li and Li, 2017) gave us clear steps to follow: draw the purified DFD, condense it with
rules 3 to 5, turn each operation that's left into a candidate microservice, then group them. The first three
steps worked well, since they're mostly mechanical once the DFD is drawn correctly. Rule 5 gave us a
clear reason for merging the surcharge, the late fee and the no-show fee into one `charge booking fee` operation
(see [scheduling.md](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/report/part2/porting/scheduling.md)), instead of three services each touching the same invoice.

What the method doesn't help with is drawing the DFD in the first place, or deciding how many candidates become
one real service. Step 1 took the longest, since it had to be drawn by hand from the Part 1 use cases and the old
[`BookingService`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part1/monolith/src/main/java/gym/service/BookingService.java)/[`ScheduleService`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part1/monolith/src/main/java/gym/service/ScheduleService.java)/[`AttendanceService`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part1/monolith/src/main/java/gym/service/AttendanceService.java) code, and someone else on the team might have drawn it a
bit differently. We also had to add a step ourselves. Step 3 leaves six candidates (S1 to S6 in scheduling.md),
but nothing in the paper says which of them should end up in the same service. We grouped them by which JSON file
they write to, since two candidates writing to `bookings.json` can't really become two separate services. Chen et
al. (2017) never talks about who owns which data; that extra step was something we added ourselves, although
the later journal version (Li et al., 2019) clusters operations with their data stores.

The method also says nothing about which team member should own an operation once it has a home, and that's
where it helped the least. Attendance (S6) was first built so that Member would answer `/bookings/{id}/attended`
and call Scheduling over HTTP, which is what Bharat and I had agreed before step 4. Once I actually drew step 4, I
saw that Scheduling already had the booking and the Billing call the no-show fee needs, so moving attendance
there removed a whole HTTP call with no data shared between the two services. Chen's rules didn't tell us which
option was better; Bharat and I just had to talk it through and agree the second version made more sense
([scheduling.md diary, 2 Dec](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/report/part2/porting/scheduling.md)). A method that only simplifies a diagram can't make that kind of call for you.

Service Cutter (Gysel et al. 2016), which I presented in our paper talk on Chen's method, works the opposite way.
Instead of a person reading nouns and verbs off use cases, it scores 16 coupling rules between every pair of
entities, like shared data or security level, and groups them with an algorithm. That could have answered the
attendance question for us by measuring the coupling instead of us talking it through. But it needs more setup
first: an entity-relationship model and 16 scores, and our own slides on it pointed out that those scores are
still someone's judgement call, just made earlier instead of in one team conversation. Chen's method only needs
one diagram that most of the team can read and trace back to a use case. Mazlami et al. (2017) sit somewhere in
between the two: they also build a coupling graph, but from the monolith's real calls and shared tables instead
of a hand-drawn diagram, so the grouping is measured rather than argued about, without needing Service Cutter's
full scoring step first. For a team our size, where four people could sit down and agree on four services and a gateway in one
afternoon, Chen's manual method was the right fit. If the gym system grew a lot bigger, this would be worth
rethinking, since not every ownership question would stay a quick conversation.

## Why extraction required reengineering

The monthly billing run shows where moving classes into separate builds would have broken the application.
In Part 1, [`BillingAccountFactory`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part1/monolith/src/main/java/gym/service/BillingAccountFactory.java#L33)
could read both the membership and member repositories. To work out a family discount, it could scan other
memberships and look up their members in the same process. Once Member owned profiles and Membership owned
plans and memberships, Billing lost direct access to both sets of records.

The [billing decomposition worksheet](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/report/part2/porting/billing.md#L82)
identified nine candidate operations across the billing feature. Eight went into the Billing service. The ninth,
sending a notification, stayed behind a local adapter. Those eight counted responsibilities: selecting accounts
to bill was a loop inside one method, while calculating a discount already involved several policy classes.
Grouping charges, invoices and payment results under one owner let Billing settle an invoice locally.

Three services participate in the monthly run. Membership supplies membership and plan data, Member supplies
profile data, and Billing calculates charges and issues invoices. Replacing every old repository lookup with an
HTTP call would have repeated network requests inside the family-discount loop. We therefore changed the
[account lookup for a billing run](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/billing/src/main/java/gym/billing/service/BillingAccountFactory.java#L48)
to load memberships once, reuse the plan list and fetch each distinct member only when needed. Crossing a process
boundary also introduced partial failure. At sign-up, for example, Membership can save a record before Billing
becomes unavailable. The [first-invoice failure handler](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/membership/src/main/java/gym/membership/service/MembershipService.java#L155)
removes that newly saved membership when the billing call reports service unavailability.

**If we rebuilt Part 1**, we would start with four business modules in one application and give each module
ownership of its records. Billing would request the facts needed for a run through explicit Member and
Membership interfaces. We would test that contract with a family whose members joined on different dates, and
add an architecture test that rejects direct imports of another module's repositories. Each module could then
be extracted as a service while retaining separate classes for invoices, discount policies and account lookup.
HTTP adapters and failure handling would still need work; the billing rules and data ownership would already
be in place.
