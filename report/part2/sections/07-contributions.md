# Contributions {#contributions}

<!--
Everyone. Pass/Fail. About half a page in all: one short paragraph each on your own Part 2 work, code and report.
-->

## Chirag Aggarwal

I split `code/` into separate directories for the monolith and microservices, set up the gateway and added CI workflows and Railway configuration (PR #182). I ported Billing and documented how I used Chen’s method to decide which operations belonged in the service (PRs #196 and #197). I restored Railway deployments by correcting the build paths, opened PR #218 for gateway cold starts on the Hobby plan and clarified which hostnames to use locally (PR #219). For §2.1 and §5, I used examples from the gym system and wrote a Python script that applies selected MicroValid tests and generates the metrics and chart (PR #217 and subsequent report revisions). I built the report PDF and am responsible for submitting the final version to Brightspace.

## Bharat Doodi

*To be written by Bharat.*

## DineshReddy Mogili

*To be written by DineshReddy.*

## Dhruv Punj

I moved my Part 1 Membership feature into its own service (PRs #191 and #192). The domain classes, including the five states and the plan factory, came across almost unchanged. The service calls Member and Billing over HTTP instead of reading their repositories, it undoes a sign-up if Billing is down, and it keeps its own `memberships.json`. I wrote 16 test classes for it. I drew the Chen DFDs and merge log for Membership (PR #193), which became the template the other three parts followed, and presented the method in our paper talk (slides 8 to 14). I also split the repository into Part 1 and Part 2 folders (PR #208), merged the Scheduling branch into main (PR #209), simplified my code in both parts (PRs #210 and #211), and set up the Part 2 report sections, work split and PDF build (PRs #212 to #214). In the report I wrote §2.2 and §2.3 and made the three sketches in them with GenAI (logged in §9).
