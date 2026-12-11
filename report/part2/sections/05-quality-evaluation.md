# Quality Evaluation {#quality-evaluation}

<!--
Owner: Chirag. 3 marks. About 2.5 pages.
Briefing: an evaluation of the quality of the microservices architecture, including software metrics. The briefing
suggests MicroValid (Cojocaru et al. 2019).
Include: the metrics in a table (e.g. coupling between services and cohesion inside each one), one chart, and what
the numbers say about our services. Be honest about weak spots, e.g. Membership and Billing call each other. The
Microservices CI metrics job (coverage, PMD, CK, SonarQube) can back it up.
-->

## Method

We wrote a Python implementation of selected MicroValid tests to evaluate the granularity, coupling and cohesion of the four business services (Cojocaru, Uta and Oprescu, 2019). We excluded the gateway because it routes requests and owns no business data. The analysis script, [`report/part2/metrics/microvalid.py`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/report/part2/metrics/microvalid.py), counts production Java source lines and top-level types. We ran the entities test twice, first on all production types and then only on types in each service’s `domain` package and its subpackages. The duplicate check excludes application entry points. The script treats a type as an entity, a field or record component as a nanoentity, and an endpoint as one responsibility. For each service, Ce counts the other services it calls over HTTP and Ca counts the services that call it. Instability is Ce / (Ca + Ce), adapting Martin’s (1994) measure to services.

MicroValid compares services within the system. This suits a project with no external baseline for how large a service should be. Most tests use the coefficient of variation (Cv), the population standard deviation divided by the mean. We followed the authors’ published implementation to convert Cv to a score using 10 × |Cv − 1|. The dependency, cycle and duplicate-name rules are explained below. Scores up to 5 fail, scores above 5 and up to 7.5 are acceptable, and scores above 7.5 are good (Cojocaru, Uta and Oprescu, 2019, §III-B).

## Results

| Service | LoC | Types | Endpoints | Ce | Ca | I |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| member | 585 | 34 | 5 | 1 | 2 | 0.33 |
| membership | 1536 | 61 | 12 | 2 | 3 | 0.40 |
| scheduling | 1306 | 55 | 7 | 2 | 0 | 1.00 |
| billing | 1196 | 59 | 7 | 2 | 2 | 0.50 |

Table: Production source counts and service dependencies.

![Selected MicroValid scores, with two checks on how the choice of entities affects the result.](../metrics/microvalid.svg){#fig:microvalid width=90%}

## Discussion

To evaluate the quality of the resulting architecture, we focus on five questions.

- **Why did the entities test score 0.0?** One name shared by two services is enough to trigger a zero (Cojocaru, Uta and Oprescu, 2019). Across all production types, our script found 27 such names. Some come from infrastructure, including [`ErrorHandler`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/controller/ErrorHandler.java). Restricting the check to domain packages reduces the count to 11 and still gives 0.0 (@fig:microvalid). One of those 11 is `Membership`. [Member](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/domain/Membership.java) uses three fields to identify a membership and track its status. [Billing](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/billing/src/main/java/gym/billing/domain/Membership.java) also needs the plan and start date. The name matches even though the services use different views of a membership. The 7.9 in @fig:microvalid answers a separate question. It measures the balance of all four type counts in Table 1 with the duplicate-name rule switched off.

- **How evenly is the work divided?** Granularity scored 7.0 for lines of code and 6.8 for nanoentities, both acceptable (@fig:microvalid). Member has 585 lines to Membership’s 1,536, but it also exposes fewer endpoints, five against twelve (Table 1). Responsibilities scored 6.7 across the four services. The size difference is consistent with Membership handling more operations, including sign-up, cancellation and freezes (Membership porting log, step 1).

- **Why did dependency balance score 10.0?** The outgoing dependency counts in Table 1 are 1, 2, 2 and 2. Every service calls at least one other and the count changes just once in that sequence. These counts meet MicroValid’s balanced-dependencies rule, which awards 10.0 (Cojocaru, Uta and Oprescu, 2019, accompanying implementation). The relations score of 5.9 is acceptable. Membership’s calls to Billing involve three JSON types covering invoices, charges and credits, the widest of the seven connections. That measures how much data structure the two services share. Measuring how often they call each other would require request traces.

- **Why did the cycle test fail?** At sign-up, Membership asks Billing for the first invoice. Billing calls back for plan details and asks Member for information it uses to calculate discounts. When applying Chen et al. (2017), the team grouped charges and invoices under Billing and kept plan data under Membership (Billing porting log, step 4, candidate B1). Member also calls Membership, so each of the three services can reach the other two. They form one strongly connected component. Scheduling forms a second because none of the other three calls it. Two components across four services give a score of 5.0 (@fig:microvalid). Membership has three callers (Table 1), so a change to its API could affect every other business service.

- **What change would we test first?** Merging Membership and Billing would put plan management and invoicing in one service. A smaller change would be for Membership to send the agreed price and billing interval when it requests the first invoice. Billing could then skip the plan lookup. We would run the same sign-up before and after the change and check for the same invoice with one fewer HTTP request. Billing would still need other members’ details for family discounts, so the cycle could remain.

## Limitations

With only four services, adding one endpoint or dependency can shift a score. A high balance score can also hide a weakness shared by all four services. The script estimates fields and exchanged types from text patterns, and counting endpoints gives a simple lookup the same weight as a multi-step sign-up. The domain-only check uses package location as a proxy for business concepts. It still includes exceptions kept in those packages. The script checks exact type names only. It does not implement MicroValid’s WordNet (Miller, 1995) comparison, so it misses similar concepts with different names. Finally, the static call graph shows which services can call one another. It cannot tell us how often requests time out, how long a cold start takes or whether a failure actually spreads.
