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

*To be written by Dhruv.*

<!--
Dhruv's sketch: once it is drawn and saved in report/part2/sketches/, fix the date and remove these comment marks.
![Chen's method in three steps, as I worked it out](../sketches/YYYY-MM-DD-chen-steps-dhruv.jpg){width=70%}
-->

## Applying It to Our Monolith {#applying-chen}

<!--
Owner: Dhruv. About 2 pages. Show the method on our own system, up to the candidate services: one purified DFD for
the whole system, the merges, and the candidates that come out. Use sign-up (UC1) as the worked example.
Evidence: report/part2/porting/membership.md, member.md, billing.md and scheduling.md.
-->

*To be written by Dhruv.*

<!--
Dhruv's sketches: once they are drawn and saved in report/part2/sketches/, fix the dates and remove these comment marks.
![Sign-up split into operations and the data each one makes (purified DFD)](../sketches/YYYY-MM-DD-signup-dfd-dhruv.jpg){width=70%}

![Merging operations with the same output, then the candidate services](../sketches/YYYY-MM-DD-candidates-dhruv.jpg){width=70%}
-->

## From Candidates to Our Five Services {#candidates-to-services}

<!--
Owner: Bharat. About 1 page. Pick up where §2.3 ends: how the candidate services were grouped into our services
(member, membership, scheduling, billing, plus the gateway), and the choices the rules don't decide, e.g. keeping
notifications as an adapter instead of a tiny service, and moving attendance. Say honestly where who-owns-what
affected the grouping.
Evidence: the regrouping tables in report/part2/porting/, and code/part2/microservices/README.md.
-->

*To be written by Bharat.*
