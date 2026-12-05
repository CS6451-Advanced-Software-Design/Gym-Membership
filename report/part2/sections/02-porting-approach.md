# Porting Approach: Chen et al. (2017) {#porting-approach}

<!--
Owner: Dhruv. 4 marks. Maximum 5 pages (build.sh fails the build if it's longer), aim for 4 to 5.
Briefing: the approach we used to port the monolith to microservices, with a section on the key properties of
microservices, illustrated with examples from our Part 1 monolith.
Evidence: report/part2/porting/ (the DFDs, merge logs and candidates for each part) and the slides in the appendix.
Write it in your own words.
-->

## Key Properties of Microservices {#msa-properties}

<!--
About half a page. The properties we designed for, e.g. one business capability per service, each service owns its
data, independent deployment, communication over the network, and a failure in one service not taking down the
rest. Cite your sources in §10.
-->

*To be written by Dhruv.*

## Chen's Dataflow-Driven Approach {#chen-approach}

<!--
About half a page. The steps of the method in your own words, as in the guest lecture: from the business logic to a
purified data flow diagram, condensing it with the merge rules, and identifying the candidate services.
-->

*To be written by Dhruv.*

## Applying It to Our Monolith {#applying-chen}

<!--
Three to four pages. Show it on our own system: one purified DFD for the whole system, the merges, the candidate
services, and how they became our five services. Use sign-up (UC1) as the worked example, and say honestly where
we had to make choices the rules don't decide.
-->

*To be written by Dhruv.*
