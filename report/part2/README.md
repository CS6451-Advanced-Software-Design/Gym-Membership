# Part 2 Report

**Due: Thursday 10 December 2026, 23:59, on Brightspace.**

The report follows the order in the Part 2 briefing. Part 1 already explains the whole project, so this one stays short: about **18 pages of content**, and about **24 pages** with the cover, contents and slides.

## Who writes what

| § | Section | Marks | Pages | Who |
| --- | --- | --- | --- | --- |
| — | Cover and contents | — | — | Chirag (the PDF build makes them) |
| 1 | [The monolith (Part 1)](sections/01-monolith.md) | 1 | **max 2** (aim 1.5) | Bharat |
| 2 | [Porting approach: Chen et al. (2017)](sections/02-porting-approach.md) | 4 | **max 5** (aim 4) | Chirag §2.1, Dhruv §2.2–2.3, Bharat §2.4 |
| 3 | [Microservices architecture diagram](sections/03-architecture.md) | 2 | 1 | Bharat |
| 4 | [Implementation excerpts](sections/04-implementation.md) | 3 | 3 | DineshReddy |
| 5 | [Quality evaluation with metrics](sections/05-quality-evaluation.md) | 3 | 2.5 | Chirag |
| 6 | [Evaluation of the approach](sections/06-approach-evaluation.md) | 2 | 1.5 | DineshReddy |
| 7 | [Contributions](sections/07-contributions.md) | Pass/Fail | 0.5 | Everyone (own paragraph) |
| 8 | [Reflection](sections/08-reflection.md) | Pass/Fail | 2 | Everyone (own part) |
| 9 | [GenAI prompts](sections/09-genai-prompts.md) | Pass/Fail | 1–2 | Everyone (log your own) |
| 10 | [References](sections/10-references.md) | Pass/Fail | 0.5 | DineshReddy (everyone adds theirs) |
| — | [Appendix: paper talk slides](sections/11-appendix-slides.md) | — | 5 | Bharat |

### Each person's share

| Who | Sections | Pages to write |
| --- | --- | --- |
| Chirag | §2.1 (½), §5 (2.5), plus the PDF build | about 3 |
| Bharat | §1 (1.5), §2.4 (1), §3 (1), plus the slides appendix | about 3.5 |
| DineshReddy | §4 (3), §6 (1.5), §10 | about 5 |
| Dhruv | §2.2 (½), §2.3 (2) | about 2.5 |

§2 is worth 4 marks and is shared, so its parts must read as one section: Dhruv's §2.3 ends at the candidate services, and Bharat's §2.4 picks up from there.

Everyone also writes their own paragraph in §7, their own part of §8, and logs their own prompts for §9.

## Dates

| When | What |
| --- | --- |
| Mon 8 Dec | Every section has a first draft |
| Wed 9 Dec | Read each other's sections; fix page counts |
| Thu 10 Dec | Final PDF submitted before 23:59 |

## How to write your section

1. Open your file in [sections/](sections). The comment at the top says what to include.
2. Write it **in your own words**. The spec allows GenAI for diagrams and code, but not for improving the writing.
3. Log every prompt you use in [genai-prompts.md](genai-prompts.md), in the same pull request.
4. Open a pull request. The **Report** check builds the PDF and fails if §1 is over 2 pages or §2 is over 5.

## Material to use

| Where | What is in it |
| --- | --- |
| [porting/](porting) | Chen's DFDs, merge logs and candidate services for each part |
| [presentation/](presentation) | Our paper talk slides on Chen's approach (18 Nov) |
| [sketches/](sketches/README.md) | Hand-drawn sketches for the report, and how to add yours |
| [code/part2/microservices](../../code/part2/microservices/README.md) | The services, who owns them, and how they call each other |
| [report/part1](../part1) | The Part 1 report, diagrams and metrics |
| [papers/](papers) | MicroValid (Cojocaru, Uta and Oprescu, 2019), the metrics framework for §5: granularity, coupling and cohesion in §II-B |

## Build the PDF

Run `report/part2/pdf/build.sh` from the repository root (needs pandoc and Typst), or download the **report-part2** file from the Report check on any pull request.
