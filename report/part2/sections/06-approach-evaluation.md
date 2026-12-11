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

```{=typst}
#pagebreak(weak: true)
```

## Why extraction required reengineering

Suppose two people in the same family join the gym a month apart. When we bill the second person, we need two facts to decide whether they qualify for the family discount: do they share a family ID, and who joined first? In the monolith, [Billing could look up both facts directly](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part1/monolith/src/main/java/gym/service/BillingAccountFactory.java#L33). After the split, each fact belonged to a different service.

![Where Billing reads the same two facts before and after extraction. Arrows point from the caller to the source.](../architecture/billing-boundaries.svg){width=100%}

**What we changed.** The old discount check could look up the same relative several times during a monthly run. Translating each lookup into an HTTP request would make Billing ask Member for the same profile repeatedly. Our [revised billing run](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/billing/src/main/java/gym/billing/service/BillingAccountFactory.java#L48) fetches the membership list once, reuses plan prices and remembers each profile it has already fetched. The discount rule stayed the same. A separate change handled failure: if Billing is unavailable during sign-up, [Membership removes the record it just saved](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/membership/src/main/java/gym/membership/service/MembershipService.java#L155).

**What we grouped.** Our [billing worksheet](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/report/part2/porting/billing.md#L82) identified nine operations. Eight belonged together in Billing because they work on the same account, charges and invoices. The ninth, sending a notification, used a local adapter. One operation could be a few lines of Java, such as selecting accounts to bill. Another, calculating a discount, used several policy classes.

**What we would do differently.** We would build Part 1 as one application with four modules: Member, Membership, Scheduling and Billing. Each would own its records from the start. Billing would ask the other modules for the facts in the diagram through local interfaces. A test with two relatives and different join dates would check the discount; an architecture test would catch Billing reaching into another module’s repository. Later we could replace the local calls with HTTP and test what happens when a service is unavailable. The invoice and discount classes could stay together inside Billing.
