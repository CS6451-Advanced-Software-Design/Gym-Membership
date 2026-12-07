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

*To be written by Dhruv.*
