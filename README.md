# Gym & Fitness Club Membership System

CS6451 Advanced Software Design, Team-Based Assignment Part 1 (Brightspace Group 1), University of Limerick, Autumn 2026/27.

A monolithic (package-by-layer MVC + Hexagonal, with Interceptor) business tier for a gym and fitness club: membership plans and billing, class bookings with capacity and waitlists, check-in, freezes, penalties, and referral credits. The front end is simulated with Postman and the data layer with file I/O behind repositories and DTOs.

**The report:** the [final report PDF](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/releases/download/report-latest/report.pdf) is built from [report/part1/sections](report/part1/sections). Each release has the report as it stood at that version.

**Try it, no setup needed:** both versions are live on [Railway](https://railway.com), as separate deployments that answer the same API:

| Version | Live at | What runs there |
| --- | --- | --- |
| Monolith (Part 1) | https://gym-monolith.up.railway.app, which opens its Swagger UI | One service, `gym-membership`, with its JSON files on a volume |
| Microservices (Part 2) | https://gym-microservices.up.railway.app, e.g. [/plans](https://gym-microservices.up.railway.app/plans) | Six Railway services: the API gateway, the only public one, in front of `member`, `membership`, `scheduling` and `billing`. Each service is its own deployment with its own volume, and they call each other over Railway's private network |

The two versions keep separate data. Every service sleeps after about 5 minutes without traffic, so the first request after a quiet spell takes a few seconds while it wakes. Each response from the gateway has an `X-Gateway-Route` header naming the service that answered. Railway builds each service from [.railway/railway.ts](.railway/railway.ts) and redeploys it when a merge to main changes its folder and every check has passed; see [code/part2/microservices](code/part2/microservices/README.md#deployment).

The public [Postman workspace](https://www.postman.com/spaceflight-geoscientist-47956182/gym-membership/collection/g5aqom5/gym-membership-api) has every endpoint, documented from the code, and sends to the live app by default. Pick the **mock** environment for Postman's saved examples, or the environment for the version you run: **monolith-local**, **microservices-local**, **monolith-prod** or **microservices-prod**. See [code/part1/monolith/README.md](code/part1/monolith/README.md#postman).

**Check either version end to end:** the **Gym Membership end-to-end** collection, in the same workspace and in [code/postman/collections](code/postman/collections), signs someone up, checks them in, books and cancels a class, undoes the cancellation and cancels the membership. Each request passes the IDs it creates to the next and tests the response. Run it against any environment, e.g. `postman collection run "code/postman/collections/Gym Membership end-to-end" -e code/postman/environments/microservices-prod.environment.yaml`; both live versions pass all 14 checks.

![Booking a class, in the public Postman workspace, with its saved example response](report/part1/screenshots/postman.png)

## Run it

Both versions start with one command, from [code/](code), with Docker running:

| Version | Command | Then open |
| --- | --- | --- |
| Monolith (Part 1) | `docker compose up --build monolith` | http://monolith.localhost, the Swagger UI |
| Microservices (Part 2) | `docker compose up --build` | http://microservices.localhost, the API gateway, e.g. http://microservices.localhost/plans |

Both answer the same URLs. Until every service is built, the microservices version also starts the monolith, which serves the routes no service has taken over yet (see [code/part2/microservices](code/part2/microservices/README.md#run-it)). `docker compose down` stops either one; add `-v` to delete their data too.

A small proxy on port 80 gives each version its name; `*.localhost` always means this machine, so there is nothing to set up. Plain http://localhost is neither version: it answers 404 and names the two. To check a request really went through the gateway, look for its `X-Gateway-Route` header, which names the service that answered. Without Docker, the monolith also runs with `./mvnw spring-boot:run` from [code/part1/monolith](code/part1/monolith/README.md#running-it), at http://localhost:8080. The same Postman collection works with both, through the environments in [code/postman](code/postman).

## Team

| Member | GitHub | Roles |
| --- | --- | --- |
| Chirag Aggarwal | @ChiragAgg5k | Architect, Designer. Owns Billing |
| Bharat Doodi | @AKABharat | Project Manager, Tester. Owns Booking |
| DineshReddy Mogili | @sanjuD1603 | Documentation Manager, Technical Lead + DevOps. Owns Member |
| Dhruv Punj | @DHRUVx22 | Business Analyst, Systems Analyst. Owns Membership |

See [report/part1/roles.md](report/part1/roles.md) for the full role split.

## Repository layout

| Folder | What lives there |
| --- | --- |
| [report/part1/](report/part1) | Part 1 report, as submitted: write-ups, diagrams, diary, GenAI log, plans |
| [report/part2/](report/part2/README.md) | Part 2 report: the sections, who writes each one, Chen's porting notes, the paper talk slides and the Part 2 GenAI log |
| [code/part1/monolith/](code/part1/monolith) | Part 1, the monolith, kept as submitted: the Spring Boot project and its JSON data |
| [code/part2/microservices/](code/part2/microservices) | Part 2: the microservices and the API gateway in front of them, one Maven module each. [compose.yaml](code/compose.yaml) runs them all |
| [code/postman/](code/postman) | The Postman collection, OpenAPI spec and environments, shared by both versions: one environment each for the monolith and the microservices, locally and live |

## Documents

| Doc | Purpose |
| --- | --- |
| [report/part1/requirements](report/part1/requirements/README.md) | Actors, use cases, business rules, quality attributes (report §4) |
| [report/part1/architecture](report/part1/architecture/README.md) | MVC + Hexagonal + Interceptor, package diagram, hosting stack (report §5) |
| [report/part1/analysis](report/part1/analysis/README.md) | Candidate objects, class, sequence, state chart and ER diagrams (report §6) |
| [report/part1/sketches](report/part1/sketches/README.md) | Photos of our rough work and hand-drawn sketches (report §6). |
| [report/part1/tech-stack.md](report/part1/tech-stack.md) | Java 21 + Spring Boot, Maven, tests, CI/CD, metrics, UML workbench, hosting stack (report §5, §8, §9, §10) |
| [report/part1/sample-project-lessons.md](report/part1/sample-project-lessons.md) | What past submissions did well and where they lost marks |
| [report/part1/sections](report/part1/sections) | **The report itself**: one Markdown file per section, in the spec's order. Each file starts with a comment saying what it needs and who owns it |
| [report/part1/pdf](report/part1/pdf) | Builds the PDF: front cover, the blank marking scheme, contents and page numbers. Run `report/part1/pdf/build.sh` (needs pandoc and Typst), or download it from the **Report** check on any PR. Names and student IDs for the cover are in `report/part1/pdf/report.yaml` |
| [report/part1/blueprints](report/part1/blueprints/README.md) | Package, component and deployment diagrams recovered from the code in Visual Paradigm (report §10) |
| [report/part1/metrics](report/part1/metrics) | PMD and CK snapshots before and after each refactoring (report §9) |
| [report/part1/version-control](report/part1/version-control) | The commit and pull request charts, drawn from the git history by `charts.py` (report §8) |
| [report/part1/lessons.md](report/part1/lessons.md) | Lessons learned, with evidence, for the critique and reflections (report §11, §12) |
| [report/part1/report-plan.md](report/part1/report-plan.md) | Owner, evidence and quality bar for every report section (§1–14) |
| [report/part1/roles.md](report/part1/roles.md) | Roles and package ownership (report §3) |
| [report/part1/diary.md](report/part1/diary.md) | Weekly diary (report §7) |
| [report/part1/genai-prompts.md](report/part1/genai-prompts.md) | Every GenAI prompt used in Part 1 (report §13). |
| [report/part2/README.md](report/part2/README.md) | Part 2: the report plan, who writes what, and the dates |
| [report/part2/sections](report/part2/sections) | **The Part 2 report itself**: one Markdown file per section, in the briefing's order. Each file starts with a comment saying what it needs and who owns it |
| [report/part2/porting](report/part2/porting) | Part 2: Chen's purified DFDs, merge logs and candidate services for each part |
| [report/part2/presentation](report/part2/presentation) | Part 2: the paper talk slides on Chen's approach (report appendix) |
| [report/part2/genai-prompts.md](report/part2/genai-prompts.md) | Every GenAI prompt used in Part 2 |

## Patterns

Each pattern is listed with its roles (as named in the lectures, GoF or POSA2) and the class that plays each one. Every class links to its file. Only patterns the code really has are listed as in place. Details in [report/part1/architecture](report/part1/architecture/README.md).

**In place**

| Pattern | Role | Class |
| --- | --- | --- |
| **Model View Controller**<br>Architectural (lectures) | Model | `domain` and `service`, e.g. [`BillingService`](code/part1/monolith/src/main/java/gym/service/BillingService.java), [`BookingService`](code/part1/monolith/src/main/java/gym/service/BookingService.java) |
|  | View | the JSON responses in `dto`, e.g. [`InvoiceResponse`](code/part1/monolith/src/main/java/gym/dto/InvoiceResponse.java) |
|  | Controller | [`BillingController`](code/part1/monolith/src/main/java/gym/controller/BillingController.java), with [`ErrorHandler`](code/part1/monolith/src/main/java/gym/controller/ErrorHandler.java) for errors |
| **Hexagonal (Ports and Adapters)**<br>Architectural (self-researched) | Inbound port | `port.in`, e.g. [`RunMonthlyBillingUseCase`](code/part1/monolith/src/main/java/gym/port/in/RunMonthlyBillingUseCase.java), [`BookClassUseCase`](code/part1/monolith/src/main/java/gym/port/in/BookClassUseCase.java), [`CancelBookingUseCase`](code/part1/monolith/src/main/java/gym/port/in/CancelBookingUseCase.java) |
|  | Driving adapter | [`BillingController`](code/part1/monolith/src/main/java/gym/controller/BillingController.java), [`MembershipController`](code/part1/monolith/src/main/java/gym/controller/MembershipController.java) and [`MemberController`](code/part1/monolith/src/main/java/gym/controller/MemberController.java) for Postman, [`BillingJob`](code/part1/monolith/src/main/java/gym/controller/BillingJob.java) and [`MembershipChecksJob`](code/part1/monolith/src/main/java/gym/controller/MembershipChecksJob.java) for the clock |
|  | Outbound port | `port.out`, e.g. [`ChargeRepository`](code/part1/monolith/src/main/java/gym/port/out/ChargeRepository.java), [`BookingRepository`](code/part1/monolith/src/main/java/gym/port/out/BookingRepository.java), [`PaymentGateway`](code/part1/monolith/src/main/java/gym/port/out/PaymentGateway.java) |
|  | Driven adapter | `adapter.*`, e.g. [`JsonFileChargeRepository`](code/part1/monolith/src/main/java/gym/adapter/persistence/JsonFileChargeRepository.java), [`FakePaymentGateway`](code/part1/monolith/src/main/java/gym/adapter/payment/FakePaymentGateway.java) |
|  | Checked by | [`ArchitectureTest`](code/part1/monolith/src/test/java/gym/ArchitectureTest.java), which fails the build if a dependency points outwards |
| **Interceptor**<br>Architectural (lectures, POSA2) | Interceptor | [`UseCaseInterceptor`](code/part1/monolith/src/main/java/gym/interceptor/UseCaseInterceptor.java) |
|  | Concrete interceptor | [`LoggingInterceptor`](code/part1/monolith/src/main/java/gym/adapter/logging/LoggingInterceptor.java) (logging, the out-of-band service) |
|  | Context object | [`UseCaseContext`](code/part1/monolith/src/main/java/gym/interceptor/UseCaseContext.java) |
|  | Dispatcher | [`UseCaseDispatcher`](code/part1/monolith/src/main/java/gym/interceptor/UseCaseDispatcher.java) |
|  | Callback mechanism | [`UseCaseInterception`](code/part1/monolith/src/main/java/gym/interceptor/UseCaseInterception.java) |
|  | Registration | [`InterceptorConfiguration`](code/part1/monolith/src/main/java/gym/InterceptorConfiguration.java) |
| **Proxy (dynamic)**<br>Design (GoF) | Subject | each use case in `port.in`, e.g. [`RunMonthlyBillingUseCase`](code/part1/monolith/src/main/java/gym/port/in/RunMonthlyBillingUseCase.java) |
|  | Real subject | [`BillingService`](code/part1/monolith/src/main/java/gym/service/BillingService.java) |
|  | Proxy | the `java.lang.reflect.Proxy` that [`UseCaseInterception`](code/part1/monolith/src/main/java/gym/interceptor/UseCaseInterception.java) wraps around each use case |
|  | Client | [`BillingController`](code/part1/monolith/src/main/java/gym/controller/BillingController.java) |
| **Strategy**<br>Design (GoF) | Strategy | [`DiscountPolicy`](code/part1/monolith/src/main/java/gym/domain/DiscountPolicy.java) |
|  | Concrete strategies | [`CorporateDiscount`](code/part1/monolith/src/main/java/gym/domain/CorporateDiscount.java), [`FamilyDiscount`](code/part1/monolith/src/main/java/gym/domain/FamilyDiscount.java), [`LoyaltyDiscount`](code/part1/monolith/src/main/java/gym/domain/LoyaltyDiscount.java), and [`BestDiscount`](code/part1/monolith/src/main/java/gym/domain/BestDiscount.java), which applies only the largest (BR-P2) |
|  | Context | [`BillingService`](code/part1/monolith/src/main/java/gym/service/BillingService.java) |
|  | Checked by | [`DiscountPolicyTest`](code/part1/monolith/src/test/java/gym/domain/DiscountPolicyTest.java) |
| **State**<br>Design (GoF) | Context | [`Membership`](code/part1/monolith/src/main/java/gym/domain/Membership.java), which hands every operation to the state for its status, looked up by [`MembershipStateFactory`](code/part1/monolith/src/main/java/gym/domain/MembershipStateFactory.java) |
|  | State | [`MembershipState`](code/part1/monolith/src/main/java/gym/domain/MembershipState.java), which refuses every operation by default |
|  | Concrete states | [`TrialState`](code/part1/monolith/src/main/java/gym/domain/TrialState.java), [`ActiveState`](code/part1/monolith/src/main/java/gym/domain/ActiveState.java), [`FrozenState`](code/part1/monolith/src/main/java/gym/domain/FrozenState.java), [`LapsedState`](code/part1/monolith/src/main/java/gym/domain/LapsedState.java), [`CancelledState`](code/part1/monolith/src/main/java/gym/domain/CancelledState.java), each allowing only what the state chart allows |
|  | Client | [`MembershipService`](code/part1/monolith/src/main/java/gym/service/MembershipService.java), and [`BookingService`](code/part1/monolith/src/main/java/gym/service/BookingService.java), which asks `canBook()` (a Trial allows 2 bookings) and `paysLateCancellationFee()` (not on a Trial) |
|  | Checked by | [`MembershipStateTest`](code/part1/monolith/src/test/java/gym/domain/MembershipStateTest.java), one test per arrow of the state chart |
| **Factory**<br>Design (GoF) | Factory | [`PlanFactory`](code/part1/monolith/src/main/java/gym/domain/PlanFactory.java), which turns a stored `PlanType` into its plan |
|  | Product | [`Plan`](code/part1/monolith/src/main/java/gym/domain/Plan.java) |
|  | Concrete products | [`MonthlyPlan`](code/part1/monolith/src/main/java/gym/domain/MonthlyPlan.java), [`AnnualPlan`](code/part1/monolith/src/main/java/gym/domain/AnnualPlan.java), [`StudentPlan`](code/part1/monolith/src/main/java/gym/domain/StudentPlan.java), [`OffPeakPlan`](code/part1/monolith/src/main/java/gym/domain/OffPeakPlan.java) |
|  | Client | [`MembershipService`](code/part1/monolith/src/main/java/gym/service/MembershipService.java) at sign-up, and [`Membership`](code/part1/monolith/src/main/java/gym/domain/Membership.java) for check-in |
|  | Checked by | [`PlanFactoryTest`](code/part1/monolith/src/test/java/gym/domain/PlanFactoryTest.java) |
|  | Also | [`MembershipStateFactory`](code/part1/monolith/src/main/java/gym/domain/MembershipStateFactory.java) turns a stored `MembershipStatus` into its `MembershipState`, and [`BillingAccountFactory`](code/part1/monolith/src/main/java/gym/service/BillingAccountFactory.java) builds a member's `BillingAccount` for `BillingService` |
| **Observer**<br>Design (GoF) | Subject | [`NotificationSender`](code/part1/monolith/src/main/java/gym/port/out/NotificationSender.java), implemented by [`EventNotificationSender`](code/part1/monolith/src/main/java/gym/adapter/notification/EventNotificationSender.java) on Spring's event bus |
|  | Observer | [`NotificationLog`](code/part1/monolith/src/main/java/gym/adapter/notification/NotificationLog.java), an `@EventListener` |
|  | Client | [`MemberService`](code/part1/monolith/src/main/java/gym/service/MemberService.java) on check-in, and [`MembershipService`](code/part1/monolith/src/main/java/gym/service/MembershipService.java) and [`BillingService`](code/part1/monolith/src/main/java/gym/service/BillingService.java) for membership and invoice notices |
|  | Checked by | [`MemberServiceTest`](code/part1/monolith/src/test/java/gym/service/MemberServiceTest.java), which checks a check-in notifies the member |
|  | Also | [`BookingService`](code/part1/monolith/src/main/java/gym/service/BookingService.java) tells a member promoted from the waitlist (BR-B2), checked by [`BookingServiceTest`](code/part1/monolith/src/test/java/gym/service/BookingServiceTest.java) |
| **Command**<br>Design (GoF) | Command | [`BookingCommand`](code/part1/monolith/src/main/java/gym/service/BookingCommand.java), with `execute()` and `undo()` |
|  | Concrete commands | [`BookClassCommand`](code/part1/monolith/src/main/java/gym/service/BookClassCommand.java), [`CancelBookingCommand`](code/part1/monolith/src/main/java/gym/service/CancelBookingCommand.java) |
|  | Invoker | [`BookingCommandService`](code/part1/monolith/src/main/java/gym/service/BookingCommandService.java), which keeps each member's history for undo |
|  | Receiver | [`BookingService`](code/part1/monolith/src/main/java/gym/service/BookingService.java), through its use-case interfaces |
|  | Checked by | [`BookingCommandServiceTest`](code/part1/monolith/src/test/java/gym/service/BookingCommandServiceTest.java) |
| **Repository**<br>Design | Repository | [`Repository<T, ID>`](code/part1/monolith/src/main/java/gym/port/out/Repository.java), e.g. [`InvoiceRepository`](code/part1/monolith/src/main/java/gym/port/out/InvoiceRepository.java), [`GymClassRepository`](code/part1/monolith/src/main/java/gym/port/out/GymClassRepository.java) |
|  | Implementation | [`JsonFileRepository`](code/part1/monolith/src/main/java/gym/adapter/persistence/JsonFileRepository.java), e.g. [`JsonFileInvoiceRepository`](code/part1/monolith/src/main/java/gym/adapter/persistence/JsonFileInvoiceRepository.java) |
| **Dependency Injection**<br>Design | Injector | Spring, from the `@Bean` methods in [`GymApplication`](code/part1/monolith/src/main/java/gym/GymApplication.java) and the `*Configuration` classes |
|  | Client | every class that takes its dependencies in its constructor, e.g. [`BillingService`](code/part1/monolith/src/main/java/gym/service/BillingService.java) |
|  | Swappable service | the `Clock` bean in [`GymApplication`](code/part1/monolith/src/main/java/gym/GymApplication.java), which [`BillingE2E`](code/part1/monolith/src/test/java/gym/BillingE2E.java) replaces to fix the date |

## Diagrams

The current diagrams, in report order. Each one is explained in the doc it links to.

### Use cases (report §4)

What each actor can do in the system. Details in [report/part1/requirements](report/part1/requirements/README.md).

<p align="center"><img src="report/part1/requirements/use-case-diagram.png" alt="Use case diagram" width="480"></p>

### Packages (report §5)

The MVC + Hexagonal layers. Every dependency points towards `domain`. Details in [report/part1/architecture](report/part1/architecture/README.md).

![Package diagram](report/part1/architecture/package-diagram.png)

### One request through the Interceptor (report §5)

A freeze request reaches the use-case proxy, which calls `onBefore`, the real service, then `onAfter` or `onFailure`. `LoggingInterceptor` writes every log line, with none in the controller or service. Details in [report/part1/architecture](report/part1/architecture/README.md#pattern-3-interceptor-covered-in-lectures-week-7).

![One request through the Interceptor](report/part1/architecture/interceptor-request.png)

### Classes (report §6)

The domain classes, with pre- and postconditions on the interfaces. Details in [report/part1/analysis](report/part1/analysis/README.md).

![Class diagram](report/part1/analysis/class-diagram.png)

### Booking a class (report §6)

The UC2 sequence: the member gets a place, or joins the waitlist when the class is full.

![UC2 sequence diagram](report/part1/analysis/sequence-book-class.png)

### Membership lifecycle (report §6)

The states a `Membership` moves through, which the State pattern implements.

![Membership state chart](report/part1/analysis/membership-statechart.png)

### Data (report §6)

The entities stored in the JSON files, with cardinality.

<p align="center"><img src="report/part1/analysis/er-diagram.png" alt="ER diagram" width="680"></p>

### Recovered packages (report §10)

The package diagram reverse-engineered from the compiled code, to compare with the design above. Details in [report/part1/blueprints](report/part1/blueprints/README.md).

![Recovered package diagram](report/part1/blueprints/package-diagram.png)

## How we worked

- A branch per task and a pull request for each, with CI passing before merge.
- Conventional commit messages, e.g. `feat(booking): add waitlist promotion`.
- Each member committed under their own GitHub account (report §7 and §8).
- The report only claims what the code shows. Every pattern, test and pipeline it mentions can be found in the repo.
- GenAI prompts are logged in `report/genai-prompts.md`.
