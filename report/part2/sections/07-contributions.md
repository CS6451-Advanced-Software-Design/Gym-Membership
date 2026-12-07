# Contributions {#contributions}

<!--
Everyone. Pass/Fail. About half a page in all: one short paragraph each on your own Part 2 work, code and report.
-->

## Chirag Aggarwal

I split `code/` into separate directories for the monolith and microservices, set up the gateway and added CI workflows and Railway configuration (PR #182). I ported Billing and documented how I used Chen’s method to decide which operations belonged in the service (PRs #196 and #197). I restored Railway deployments by correcting the build paths, opened PR #218 for gateway cold starts on the Hobby plan and clarified which hostnames to use locally (PR #219). For §2.1 and §5, I used examples from the gym system and wrote a Python script that applies selected MicroValid tests and generates the metrics and chart (PR #217 and subsequent report revisions). I built the report PDF and am responsible for submitting the final version to Brightspace.

## Bharat Doodi

*To be written by Bharat.*

## DineshReddy Mogili

I built the Member service: the domain and ports, the JSON files for members and check-ins, the notification
adapter, the REST API, and `HttpMembershipGate`, which now asks the Membership service over HTTP whether a
member can check in instead of reading its data directly. I wrote unit tests, controller tests, an adapter test
against a mocked Membership, and an end-to-end test against a real stand-in service, then wired Member into
`compose.yaml`, the gateway and the Docker build. On Scheduling, which I shared with Bharat, I set up the module
and added the class schedule with its own JSON storage and notification adapter. I also moved attendance there
from Member, once I saw Scheduling already had the booking and the Billing call the no-show fee needs; Bharat
and I agreed that was the better design. After that I built the microservices metrics job in CI (coverage, PMD,
CK and SonarQube, under its own project key), fixed a stale gateway default still pointing at Member's old port
instead of Scheduling's, removed a leftover Scheduling setting from Member that nothing used anymore, and added
`sonar.cpd.exclusions` so SonarCloud stops flagging our intentionally duplicated infrastructure files as real
duplication. For the report, I drafted §4 and §6.

## Dhruv Punj

*To be written by Dhruv.*
