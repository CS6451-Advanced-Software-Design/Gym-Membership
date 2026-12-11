# Porting Approach: Chen et al. (2017) {#porting-approach}

<!--
Shared: Chirag §2.1, Dhruv §2.2 and §2.3, Bharat §2.4. 4 marks. Maximum 5 pages in all (build.sh fails the build if
it's longer), aim for about 4.
Briefing: the approach we used to port the monolith to microservices, with a section on the key properties of
microservices, illustrated with examples from our Part 1 monolith.
Evidence: report/part2/porting/ (the DFDs, merge logs and candidates for each part) and the slides in the appendix.
Each owner writes their part in their own words, and the parts should read as one section.
-->

## Key Properties of Microservices {#msa-properties}

<!--
Owner: Chirag. About half a page. The properties we designed for, e.g. one business capability per service, each
service owns its data, independent deployment, communication over the network, and a failure in one service not
taking down the rest. Cite your sources in §10.
-->

The table uses examples from booking and billing to show how four properties of microservices changed the design of the gym system.

| Property | Evidence from the gym system |
| --- | --- |
| Business capabilities (Lewis and Fowler, 2014) | In Part 1, booking a class and issuing an invoice ran in the same application. After the split, Scheduling owns booking rules and Billing owns invoices and charges (Scheduling and Billing porting logs, step 4). |
| Data ownership (Lewis and Fowler, 2014) | In the monolith, Billing’s account factory read both the member and membership repositories. Each of the four business services now has its own data volume. Billing asks Member for member details and Membership for plan details (Billing porting log, step 4, B1). |
| Lightweight communication (Lewis and Fowler, 2014) | At sign-up, Membership sends the membership ID and joining date to Billing over HTTP. Billing calculates the invoice. HTTP carries the data between the services (Membership porting log, step 4). |
| Independent deployment (Newman, 2021) | Part 1 packaged booking and billing together. In Part 2 the build produces a separate Docker image for each service. Billing was added as its own build target in PR #215. |

To decide which operations belonged together, we used Chen et al.’s (2017) method to trace how data moved through the monolith.

## Chen's Dataflow-Driven Approach {#chen-approach}

<!--
Owner: Dhruv. About half a page. The steps of the method in your own words, as in the paper talk: from the
business logic to a purified data flow diagram, condensing it with the merge rules, and identifying the candidate
services.
-->

Chen, Li and Li (2017) split a monolith by following its data instead of its classes. The idea is quite simple: if two operations produce the same kind of data then they belong together, and the place where the data changes hands is a good place to cut. The method has three steps, where the first one is done by hand and the other two follow fixed rules.

1. **Build a purified data flow diagram (DFD).** Every operation in the business logic is drawn as a verb (an oval), and every piece of data it reads or writes is drawn as a noun (a box). Data stores and external actors, such as the database, the user or the clock, are left out, so only operations and data remain. Rule 1 says an operation must be small enough to show a single processing step, and Rule 2 says operations and data must use names from the business logic.
2. **Condense it into a decomposable DFD.** This means making the diagram smaller until it is ready to be split. Rule 3 gives each operation only one output, and Rule 4 lets each data item come from only one type of operation. Rule 5 then merges operations of the same kind that produce the same type of data into one operation.
3. **Identify candidate microservices.** Each operation that is left, together with its output data, is one candidate. The paper stresses that these are the most fine-grained candidates possible and not the final services, so the designer still has to group them.

Now, the paper only takes the method as far as the candidates. Therefore, we added a fourth step of our own, which groups the candidates by which service owns the data (§2.4). The later journal version of the method (Li et al., 2019) also keeps the data stores and clusters operations with them.

![Chen's method in three steps, applied to our own operations](../sketches/2026-12-08-chen-steps-dhruv.jpg){width=65%}

## Applying It to Our Monolith {#applying-chen}

<!--
Owner: Dhruv. About 2 pages. Show the method on our own system, up to the candidate services: one purified DFD for
the whole system, the merges, and the candidates that come out. Use sign-up (UC1) as the worked example.
Evidence: report/part2/porting/membership.md, member.md, billing.md and scheduling.md.
-->

Each of us drew the purified DFD for the feature we built in Part 1, working from the use cases and the service classes, and then we joined the four diagrams where they shared data. The full diagrams and merge logs are in `report/part2/porting/`. This section works through sign-up (UC1), because it touches the most data in the system.

**Step 1: the purified DFD.** In Part 1, [`MembershipService.signUp()`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part1/monolith/src/main/java/gym/service/MembershipService.java#L68) did everything in one method – it registered the member, made the plan, checked the student ID, opened the membership, billed the first month, recorded the payment, credited the referrer and also sent the welcome message. Rule 1 does not allow that, so I split it into one operation per job and drew the data each one produces. Now, in the code it had just looked like one long method, but the drawing showed that it actually touches four different kinds of data: a member, a plan, a membership and an invoice. I drew the other Membership use cases the same way, which are freeze, unfreeze, cancel, pay arrears and the daily checks.

![Sign-up split into operations (ovals) and the data each one produces (boxes)](../sketches/2026-12-08-signup-dfd-dhruv.jpg){width=65%}

**Step 2: condensing.** Rule 3 was already met in step 1, because each operation now had one output. Rule 4 needed more thought, because seven operations produce a *membership*: open, record payment, freeze, unfreeze, cancel, restore and the daily check. The question was whether these are different types of operation, and I decided they are all one type because each one moves the same membership from one state to another. In fact, this is the same State pattern from Part 1, only seen as data flow. Rule 5 then gave three merges:

| # | Merged operations | Into | Output |
| --- | --- | --- | --- |
| M1 | open, record payment, freeze, unfreeze, cancel, restore, daily check | manage membership lifecycle | membership |
| M2 | bill first month, bill final month | bill membership | invoice |
| M3 | the four *send message* operations | send message | notification |

**Step 3: candidates.** After condensing, the Membership part gave eight candidates, C1 to C8, and each one is an operation with its output. They are register member, create plan, check eligibility, manage membership lifecycle, bill membership, charge card, credit referral and send message.

![Merging operations with the same output (M1 to M3), then the eight candidates](../sketches/2026-12-08-candidates-dhruv.jpg){width=65%}

**Across the whole monolith.** The other three parts followed the same steps – Billing gave nine candidates (B1 to B9), Member gave five (A1 to A5) and Scheduling gave six (S1 to S6). Where two diagrams shared an operation, the candidate was the same. For example, *bill membership* (C5) is Billing's B6, *send message* appears in all four parts, and recording a no-show fee is the same *record charge* operation as Billing's B3. So, once these duplicates are removed, the monolith gives 18 candidates, centred on five kinds of data: members, memberships, classes and bookings, charges and invoices, and notifications.

Two things stood out to me. First, the method only looks at data, so it cannot tell when a candidate is too small to be a service on its own. *Check eligibility* is a good example, because it only exists so that a membership can be opened. Second, the arrows that are left between candidates show where the services will have to call each other. Membership needs an invoice from Billing at sign-up, and Billing also needs the plan back from Membership to work out the price. Therefore, the candidates still had to be grouped properly, which §2.4 shows, and §5 measures the effect of these cross-service calls.

## From Candidates to Our Five Services {#candidates-to-services}

<!--
Owner: Bharat. About 1 page. Pick up where §2.3 ends: how the candidate services were grouped into our services
(member, membership, scheduling, billing, plus the gateway), and the choices the rules don't decide, e.g. keeping
notifications as an adapter instead of a tiny service, and moving attendance. Say honestly where who-owns-what
affected the grouping.
Evidence: the regrouping tables in report/part2/porting/, and code/part2/microservices/README.md.
-->

From Chen's paper, its method helped us identify candidate services, but it did not clearly explain how to decide which candidates should be grouped together. So to resolve this, we added a fourth step called regrouping by data ownership. Our idea was to place the candidates that create or modify the same data into the same service and this was an important thing as some candidates were too small to work as independent services. For example, checking membership eligibility does not make much sense as a separate service because it is directly related to creating a membership.

What we did is, we grouped the candidates into four main services. The Member service contains member registration (C1/A1) and check-in (A2) and these operations deal with member information. The Membership service contains plan creation (C2), eligibility checking (C3) and membership lifecycle management (C4), because these operations are closely related to creating and managing memberships. The Scheduling service contains candidates S1–S6, as they all work with class and booking data. The Billing service contains B1–B8, along with the related membership billing candidates C5–C7, because charges, invoices and payments all relate to the same financial account. Although some candidates appeared in more than one diagram, each was assigned to only one final service. Moreover, we also introduced an API Gateway as a fifth component. It was not identified by Chen's method but was added to provide a single entry point for clients (Richardson, 2019) while keeping the existing Part 1 API URLs, as explained in §3.

However, not every decision could be made using data ownership alone. For example, sending notifications appeared as a candidate in all four feature diagrams (C8, B9, A5 and S4). We decided not to create a separate notification service because its responsibility was too small to justify running and maintaining another service. Instead, each service has its own notification adapter. Attendance was another decision that changed during development. It was initially planned for the Member service, but was later moved to Scheduling. This made more sense because Scheduling already manages bookings and class timings, and it already calls Billing for its other fees (late cancellation and premium surcharge), so the no-show fee could use the same call. Keeping attendance in Member would have required additional communication between the services. Membership and Billing still depend on each other during sign-up, as Membership needs an invoice from Billing while Billing needs plan information from Membership. This dependency was accepted as a trade-off and is discussed further in §5.

Team responsibilities also influenced the final grouping. Team members generally worked on the features we had developed in Part 1, so the service boundaries partly followed team ownership rather than data ownership alone. However, the small size of the Member service and the need to balance development work influenced some decisions. Scheduling was shared between team members, with booking operations and schedule management divided between them. Overall, data ownership guided the grouping, while team responsibilities and practical implementation decisions also played a role.

