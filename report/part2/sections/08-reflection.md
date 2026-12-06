# Reflection {#reflection}

<!--
Everyone writes their own part, in their own voice, about half a page each: what you learned, what worked and what
didn't, and the value of the project. Write about yourself, not the team.
-->

## Chirag Aggarwal

Moving Billing out of the monolith changed how I think about a lookup. To issue the first invoice, Membership asks Billing for an invoice and Billing asks Membership for plan details. Each call made sense when I worked on it. Seeing the whole graph helped me understand why the cycle test scored 5.0 even though every service called only one or two others. The entities score of 0.0 took more investigation. I narrowed the check to the domain packages and the number of repeated names fell from 27 to 11. Comparing the fields in the two versions of `Membership` taught me more about that boundary than the zero alone (§5).

The most useful test I ran was to start a service eight seconds after the gateway had tried to reach it. This reproduced the kind of delay I saw when a service woke up on Railway’s Hobby plan. With the retry in PR #218, a local request for the plans returned them after 11.2 seconds. I kept the retry to GET and HEAD because repeating a membership sign-up could create it twice. Local testing also exposed a mistake in my setup. Plain `localhost` returned an empty 200 even though the request reached neither version. I changed it to return a 404 with the two valid hostnames (PR #219). The habit I’ll take from this project is to check what a result actually proves, whether it’s a successful HTTP status or a failed architecture test.

## Bharat Doodi

*To be written by Bharat.*

## DineshReddy Mogili

*To be written by DineshReddy.*

## Dhruv Punj

*To be written by Dhruv.*
