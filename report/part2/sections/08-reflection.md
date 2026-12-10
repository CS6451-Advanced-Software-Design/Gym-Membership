# Reflection {#reflection}

<!--
Everyone writes their own part, in their own voice, about half a page each: what you learned, what worked and what
didn't, and the value of the project. Write about yourself, not the team.
-->

## Chirag Aggarwal

Moving Billing out of the monolith changed how I think about a lookup. To issue the first invoice, Membership asks Billing for an invoice and Billing asks Membership for plan details. Each call made sense when I worked on it. Seeing the whole graph helped me understand why the cycle test scored 5.0 even though every service called only one or two others. The entities score of 0.0 took more investigation. I narrowed the check to the domain packages and the number of repeated names fell from 27 to 11. I compared the `Membership` records in Member and Billing. Member needs the two IDs and status, while Billing also needs the plan and start date. That difference helped me understand why the same name appeared on both sides of the boundary (§5).

I tested the gateway by stopping the Membership service and sending a GET request for the plans. Eight seconds after stopping Membership, I started it again while the request was still waiting. This reproduced the kind of delay I saw when a service woke up on Railway’s Hobby plan. With the retry in PR #218, a local request for the plans returned them after 11.2 seconds. I kept the retry to GET and HEAD because repeating a membership sign-up could create it twice. Local testing also exposed a mistake in my setup. Plain `localhost` returned an empty 200 even though the request reached neither version. I changed it to return a 404 with the two valid hostnames (PR #219). The habit I’ll take from this project is to check what a result actually proves, whether it’s a successful HTTP status or a failed architecture test.

## Bharat Doodi

The biggest change I noticed when moving my Booking code from the monolith to its own service was how it communicated with Membership. In Part 1, BookingService could check a member's membership directly through MembershipRepository using a method call. It was quick, and I did not have to worry about the call failing halfway. In Part 2, this check became an HTTP request to the Membership service using HttpMemberships (#203). To handle this, I added a small saga to the booking process (#200). The system first records the booking with Membership, which counts it if the member is on a Trial and can be undone if something goes wrong, and only applies the premium surcharge at the end because a completed charge cannot simply be reversed. If the charge fails, the booking is handed back and the member receives a 503 response without keeping the booking.

In Part 1, I had to mainly think about whether the method worked correctly. In Part 2, I also had to think about what could happen if another service failed after some work had already been completed. One thing that worked well was how I handled errors from other services. I used Calls.java (#203), following the same approach Dhruv used in Membership, to convert Membership and Billing errors into the same exceptions that were used in Part 1. This meant I did not have to rewrite my booking rules just because the system was now using HTTP calls instead of direct method calls. It also showed me that the Hexagonal Architecture from Part 1 was useful when moving towards microservices.

However, testing each service separately was not enough to catch every problem. All the services passed their individual tests, but when I ran the full system using Docker Compose, every booking request through the gateway returned a 404 error. After investigating, I found that the gateway was still sending sign-up requests to the monolith instead of the correct service. I fixed this in PR #207. This taught me that some problems only become visible when all the services are running together, because that is when their connections and routing can be properly tested. In future projects, I will make sure to test the complete system early, rather than relying only on individual service tests.

## DineshReddy Mogili

Working on Member and Scheduling taught me that splitting a monolith up is less about the code and more about
agreeing who owns what. I first built attendance into Member, which is what Bharat and I had planned before
step 4 of Chen's method. Once I actually drew the diagram, I saw it fit much better under Scheduling instead,
since that's where the booking and the Billing call already were. Redoing it after it was already built and
tested was annoying, but it also taught me that drawing the diagram properly before writing code would have
caught this earlier.

Setting up the metrics job in CI was the part I learned the most from. I copied the shape of the monolith's own
job, but I had to work out how a shared PMD ruleset actually resolves inside a Maven multi-module build. I also
nearly shipped a script that would have crashed on the gateway, since it has no tests and makes no coverage
report. Running it against the real build output before committing it is what caught that.

I also learned not to just trust a green build. Reading the actual SonarCloud report line by line is what showed
me the duplication flagged on Bharat's PR was old and on purpose, not a new bug, and that the right fix was a
line in `pom.xml`, not a setting in SonarCloud itself.

One thing I would do differently next time is agree a design with whoever else is affected before building it,
not after. It would have saved me redoing the attendance feature.

## Dhruv Punj

Drawing the purified DFD for sign-up showed me something about my own code that I had missed in Part 1. `signUp()` looked like one use case, but once every job inside it became an oval, it touched four kinds of data that would end up in three services. In Part 1 the method was fine, because a method call can't fail halfway. In Part 2 it could. If Billing is down after the membership has been saved, the member has a membership they never paid for. Two services can't share a transaction, so I added an undo step that deletes the new membership again and returns a 503. I also moved every check before the first write, so a refused sign-up saves nothing in any service. I now think of a call to another service as something that can fail.

The part that went better than I expected was the domain. The states, plans and `PlanFactory` moved into the service almost unchanged, and only the adapters around them were new. That is the point of the hexagon we built in Part 1, and this time I could see it pay off instead of just reading about it. The one domain change was that plans now check an `Applicant` instead of a stored `Member`, because members now live in DineshReddy's service.

What didn't work as well was applying Chen's method one part at a time. Each of us drew our own feature, so *send message* appeared in four diagrams and the no-show fee was drawn in two different parts before we joined them. One diagram for the whole system, drawn together, would have shown the shared data sooner. The method also stops at candidates. Rule 5 told me to merge seven operations into *manage membership lifecycle*, but deciding what makes a service was still our own judgement. MicroValid later showed the cost of that judgement: Membership, Billing and Member all call each other (§5).

A smaller lesson came from my folder move in PR #208. The code built fine, but Railway kept building the old paths and skipped every deploy until 6 December, because the Railway config change had to be applied by hand and nobody did it. Moving files in a repository can also break the deployment, so I should check that too after this kind of change.

