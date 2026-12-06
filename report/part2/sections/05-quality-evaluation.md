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

## Results

| Service | LoC | Types | Endpoints | Ce | Ca | I |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| member | 585 | 34 | 5 | 1 | 2 | 0.33 |
| membership | 1536 | 61 | 12 | 2 | 3 | 0.40 |
| scheduling | 1306 | 55 | 7 | 2 | 0 | 1.00 |
| billing | 1196 | 59 | 7 | 2 | 2 | 0.50 |

Table: Production source counts and service dependencies.

![MicroValid scores across the four business services.](../metrics/microvalid.svg){width=90%}

## Discussion

To evaluate our approach, we focus on five questions.

- **Why does sign-up create a cycle?** When someone joins the gym, Membership sends Billing the membership ID and joining date. Billing then asks Membership for plan details to calculate the first invoice. This follows from the team’s split using Chen et al. (2017). Membership owns the plans, while Billing handles invoices and referral credits because both affect the customer’s account.

- **Why did dependency balance score 10.0?** Each service calls one or two other services (Table 1), which earns 10.0 for dependency balance.

- **Why did the cycle test score 5.0?** The cycle test follows those calls. Membership calls Billing, Billing calls Member for discount information, and Member calls Membership. Each can reach the other two, so they form one strongly connected component. Scheduling forms a second component because none of the other three calls it. Two components across four services give a score of 5.0, in MicroValid’s failed band shown in Figure 1 (Cojocaru, Uta and Oprescu, 2019).

- **What could we change?** Merging Membership and Billing would put plan management and invoicing in the same service. A smaller change would let Membership send the price and billing interval when it requests the first invoice. Both services would need to agree on which price applies at sign-up. Billing could then calculate the base charge without fetching the plan again.

- **How would we test the change?** Run the same sign-up before and after the change, compare the invoices and count the HTTP requests. The expected result is the same invoice with one fewer request. Billing would still need other members’ details for family discounts, so the service cycle could remain.

## Limitations
