# Contributions {#contributions}

<!--
Everyone. Pass/Fail. About half a page in all: one short paragraph each on your own Part 2 work, code and report.
-->

## Chirag Aggarwal

I split [`code/`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/tree/v2.0.0/code) into separate directories for the monolith and microservices, set up the gateway and added CI workflows and Railway configuration (PR #182). I ported Billing and documented how I used Chen’s method to decide which operations belonged in the service (PRs #196 and #197). I restored Railway deployments by correcting the build paths, opened PR #218 for gateway cold starts on the Hobby plan and clarified which hostnames to use locally (PR #219). For §2.1 and §5, I used examples from the gym system and wrote a Python script that applies selected MicroValid tests and generates the metrics and chart (PR #217 and subsequent report revisions). The Part 2 PDF reuses the Markdown-to-PDF pipeline I built for Part 1 (the pandoc filter and Typst layout); Dhruv set up its Part 2 build and publishing. I am responsible for submitting the final version to Brightspace.

## Bharat Doodi

I shared the Scheduling service with Dinesh and worked on the booking rules, undo process, and calls to Membership and Billing (#195). I moved the booking domain out of the monolith (#198) and implemented the [BookingService rules](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/scheduling/src/main/java/gym/scheduling/service/BookingService.java), including waitlists, late-cancellation fees, premium surcharges, and the saga (Garcia-Molina and Salem, 1987) used when Billing fails (#200). I also implemented undo using the Command pattern (Gamma et al., 1994) (#202), added HTTP clients for Membership and Billing so Booking no longer read their files directly (#203), and created the booking endpoints while keeping the same URLs as Part 1 (#204). I wrote 11 test classes for the booking functionality and tested the services together using Docker Compose. This exposed a gateway routing error, which I fixed in #207. I also updated the Scheduling Chen notes to include the saga and my diary entries (#205), and corrected the attendance diary entry (#206). For the report, I wrote §§1, 2.4, 3 and 8. I drafted the §3 architecture diagram with GenAI and recorded its use in §9.

## DineshReddy Mogili

I built the Member service: the domain and ports, the JSON files for members and check-ins, the notification
adapter, the REST API, and [`HttpMembershipGate`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/adapter/http/HttpMembershipGate.java), which now asks the Membership service over HTTP whether a
member can check in instead of reading its data directly. I wrote unit tests, controller tests, an adapter test
against a mocked Membership, and an end-to-end test against a real stand-in service, then wired Member into
[`compose.yaml`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/compose.yaml#L34), the gateway and the Docker build. On Scheduling, which I shared with Bharat, I set up the module
and added the class schedule with its own JSON storage and notification adapter. I also moved attendance there
from Member, once I saw Scheduling already had the booking and the Billing call the no-show fee needs; Bharat
and I agreed that was the better design. After that I built the microservices metrics job in CI (coverage, PMD,
CK and SonarQube, under its own project key), fixed a stale gateway default still pointing at Member's old port
instead of Scheduling's, removed a leftover Scheduling setting from Member that nothing used anymore, and added
[`sonar.cpd.exclusions`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/pom.xml#L47) so SonarCloud stops flagging our intentionally duplicated infrastructure files as real
duplication. For the report, I drafted §4 and §6.

## Dhruv Punj

I moved my Part 1 Membership feature into its own service, and the domain classes, including the five states and the plan factory, came across almost unchanged. The service now calls Member and Billing over HTTP instead of reading their repositories, it undoes a sign-up if Billing is down, and it also keeps its own `memberships.json`. I wrote 12 test classes for it, plus 4 shared test fakes. I drew the Chen DFDs and merge log for Membership, which became the template the other three parts followed, and I also presented the method in our paper talk (slides 8 to 14). I split the repository into Part 1 and Part 2 folders, merged the Scheduling branch into main, simplified my code in both parts, and set up the Part 2 report sections, work split and PDF build. In the report, I wrote §2.2 and §2.3 and made the three sketches(logged in §9). (PRs #191, #192, #193, #208 to #214 and #224)
