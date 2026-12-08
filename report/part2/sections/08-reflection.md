# Reflection {#reflection}

<!--
Everyone writes their own part, in their own voice, about half a page each: what you learned, what worked and what
didn't, and the value of the project. Write about yourself, not the team.
-->

## Chirag Aggarwal

Moving Billing out of the monolith changed how I think about a lookup. To issue the first invoice, Membership asks Billing for an invoice and Billing asks Membership for plan details. Each call made sense when I worked on it. Seeing the whole graph helped me understand why the cycle test scored 5.0 even though every service called only one or two others. The entities score of 0.0 took more investigation. I narrowed the check to the domain packages and the number of repeated names fell from 27 to 11. I compared the `Membership` records in Member and Billing. Member needs the two IDs and status, while Billing also needs the plan and start date. That difference helped me understand why the same name appeared on both sides of the boundary (§5).

I tested the gateway by stopping the Membership service and sending a GET request for the plans. Eight seconds after stopping Membership, I started it again while the request was still waiting. This reproduced the kind of delay I saw when a service woke up on Railway’s Hobby plan. With the retry in PR #218, a local request for the plans returned them after 11.2 seconds. I kept the retry to GET and HEAD because repeating a membership sign-up could create it twice. Local testing also exposed a mistake in my setup. Plain `localhost` returned an empty 200 even though the request reached neither version. I changed it to return a 404 with the two valid hostnames (PR #219). The habit I’ll take from this project is to check what a result actually proves, whether it’s a successful HTTP status or a failed architecture test.

## Bharat Doodi

*To be written by Bharat.*

## DineshReddy Mogili

*To be written by DineshReddy.*

## Dhruv Punj

Drawing the purified DFD for sign-up showed me something about my own code that I had missed in Part 1. `signUp()` looked like one use case, but once every job inside it became an oval, it touched four kinds of data that would end up in three services. In Part 1 the method was fine, because a method call can't fail halfway. In Part 2 it could. If Billing is down after the membership has been saved, the member has a membership they never paid for. Two services can't share a transaction, so I added an undo step that deletes the new membership again and returns a 503. I also moved every check before the first write, so a refused sign-up saves nothing in any service. I now think of a call to another service as something that can fail.

The part that went better than I expected was the domain. The states, plans and `PlanFactory` moved into the service almost unchanged, and only the adapters around them were new. That is the point of the hexagon we built in Part 1, and this time I could see it pay off instead of just reading about it. The one domain change was that plans now check an `Applicant` instead of a stored `Member`, because members now live in DineshReddy's service.

What didn't work as well was applying Chen's method one part at a time. Each of us drew our own feature, so *send message* appeared in four diagrams and the no-show fee was drawn in two different parts before we joined them. One diagram for the whole system, drawn together, would have shown the shared data sooner. The method also stops at candidates. Rule 5 told me to merge seven operations into *manage membership lifecycle*, but deciding what makes a service was still our own judgement. MicroValid later showed the cost of that judgement: Membership, Billing and Member all call each other (§5).

A smaller lesson came from my folder move in PR #208. The code built fine, but Railway kept building the old paths and skipped every deploy until 6 December, because the Railway config change had to be applied by hand and nobody did it. Moving files in a repository can also break the deployment, so I should check that too after this kind of change.
