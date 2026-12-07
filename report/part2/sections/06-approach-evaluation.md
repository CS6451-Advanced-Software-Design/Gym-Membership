# Evaluation of the Approach {#approach-evaluation}

Chen's method (Chen, Li and Li, 2017) gave us a fixed sequence to follow: draw the purified DFD, condense it with
rules 3 to 5, read off a candidate microservice per surviving operation, then regroup. The first three steps are
mechanical once the DFD is right, and that's exactly where they helped most. Rule 1 (split an operation with two
outputs) and rule 5 (merge operations with the same output) gave a plain, arguable reason for every merge we made,
for example collapsing the premium surcharge, the late-cancellation fee and the no-show fee into one `charge
booking fee` operation in [scheduling.md](../../porting/scheduling.md), rather than three services each doing one
thing to the same invoice.

What the method doesn't do is draw the DFD for you, or decide how many of its candidate microservices become one
deployable service. Step 1 is entirely by hand: reading the DFD straight off the Part 1 use cases and the existing
`BookingService`/`ScheduleService`/`AttendanceService` split took longer than any later step, and a different pair
of eyes could have drawn a different first cut. We also had to add a step the paper doesn't have. Step 3 leaves six
candidates (S1 to S6 in scheduling.md), each just an operation and its output, with no rule for which of those six
share a container. We grouped them by which JSON file they actually touch, since two candidates that both write
`bookings.json` can't become two separate services without splitting that file in two. Chen et al. (2017) doesn't
mention data ownership at all; our regroup step (scheduling.md, step 4) is a gap we filled ourselves.

The method also has nothing to say about which *team member* owns an operation once it has a home, and that's where
it was weakest in practice. S6 (attendance) was first built against the design Bharat and I had agreed before step
4: Member would answer `/bookings/{id}/attended` and call Scheduling over HTTP. Once I actually drew step 4 and saw
that Scheduling already owned both the booking and the Billing call the no-show fee needs, moving attendance there
instead removed a whole cross-service hop with no data shared between two services. Nothing in Chen's rules told us
which placement was better; it took Bharat and I talking it through and agreeing the second version was less
coupling for the same functionality (scheduling.md diary, 2 Dec). A method that only purifies and condenses a
diagram can't settle that kind of disagreement; it only narrows the argument to one page.

Service Cutter (Gysel et al., 2016), which I covered in our paper talk on Chen's method, takes the opposite
approach to that same problem. Instead of a person reading operations and nouns off use cases, it scores 16 coupling
criteria between every pair of entities (shared data, security level, structural volatility and so on) and clusters
the resulting weighted graph automatically. That would have settled the attendance question by measuring it rather
than discussing it: if the coupling between `Booking`, `GymClass` and the no-show charge actually outweighs the
coupling between a member's own check-ins and their attendance record, the graph says so without two people needing
to agree. The cost is in the input: Service Cutter needs an entity-relationship model and 16 subjective scores
before it can cluster anything, and our own slides on it noted the same weakness the authors found in their own case
studies, that scoring is itself a judgement call, just moved earlier and spread across more variables instead of
settled in one team conversation. Chen's method asks for one diagram most of the team can read and trace back to a
use case; Service Cutter asks for more upfront modelling in exchange for a repeatable, non-negotiable answer.
Mazlami et al. (2017) sit closer to Chen's side of that trade-off than Service Cutter's: they also build a coupling
graph, but from the monolith's actual call and shared-table data rather than a hand-drawn model, so the grouping is
measured instead of argued, without needing Service Cutter's full scoring exercise first. For a project this small,
with four people who could still sit down and agree on six candidate services in an afternoon, Chen's manual method
was the right size; it would be worth revisiting that choice if the gym system grew past the point where every
ownership question could still be settled by a conversation.
