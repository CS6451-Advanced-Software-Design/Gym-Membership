# Monolith (Part 1)

The Part 1 app, kept as submitted. Part 2 is beside it in [../../part2/microservices](../../part2/microservices), and the report material is in [report/](../../../report).

| Path | What goes there |
| --- | --- |
| `pom.xml`, `mvnw`, `src/` | The Spring Boot project (see [tech-stack.md](../../../report/part1/tech-stack.md#setting-up-the-project)) |
| [`../../postman/`](../../postman) | Our simulated front end, shared with the microservices since both answer the same URLs: the OpenAPI spec, the Postman collection generated from it, and an environment per version. See [Postman](#postman) |
| `data/` | The JSON files behind the repository adapters, created when the app first saves something. Not committed |

## Running it

You need a JDK 21 or newer. Maven comes with the wrapper. From this folder:

| Command | What it does |
| --- | --- |
| `./mvnw verify` | Compiles, runs every test (unit, integration and end-to-end, see [Tests](#tests)) and builds `target/gym-membership-*.jar` |
| `./mvnw verify`, then open `target/site/jacoco/index.html` and `target/reports/pmd.html` | Coverage and PMD reports. CI also runs CK, keeps all three as the `metrics` artifact of every run, and posts a summary as a comment on the pull request, with coverage for each kind of test |
| `./mvnw spring-boot:run` | Starts the app on http://localhost:8080. Check http://localhost:8080/actuator/health returns `UP`. |
| `docker compose up --build monolith`, from [code/](../..) | The same app in Docker, at http://monolith.localhost, with no JDK needed |

## Tests

Every test is one of three kinds, told apart by the end of its class name:

| Kind | Name ends in | What it tests | Run by | Examples |
| --- | --- | --- | --- | --- |
| Unit | `Test` | One class on its own, with in-memory fakes: no Spring, no files, no server. Also `ArchitectureTest` | Surefire, in the `test` phase | `BillingServiceTest`, `DiscountPolicyTest` |
| Integration | `IT` | Real wiring: the Spring application, the JSON files, the generated OpenAPI spec | Failsafe, after the jar is built | `JsonFileRepositoryIT`, `OpenApiSpecIT` |
| End-to-end | `E2E` | The whole app on a real port, through HTTP and the JSON files, as Postman uses it | Failsafe, after the jar is built | `BillingE2E` |

`./mvnw verify` runs all three. Leave kinds out with `-Dskip.unit`, `-Dskip.integration` or `-Dskip.e2e`, e.g. only the end-to-end tests:

```
./mvnw verify -Dskip.unit -Dskip.integration
```

CI runs each kind as its own check (**Monolith: Unit tests**, **Monolith: Integration tests**, **Monolith: End-to-end tests**) and merges their coverage. Then:

| Check | What fails it |
| --- | --- |
| **Monolith: Metrics** | Line coverage below 90%, or PMD's `GodClass` or `CouplingBetweenObjects` coming back (§9 removed them). It also runs CK and the [SonarQube Cloud](https://sonarcloud.io/project/overview?id=CS6451-Advanced-Software-Design_Gym-Membership) scan, which reuses the merged coverage |
| **SonarCloud Code Analysis** | SonarQube's quality gate on the new code |
| **Monolith: Docker build** | A `code/part1/monolith/Dockerfile` that no longer builds, caught on the PR instead of on Railway after the merge |

## Postman

Postman is our front end. Everything is in the public [Gym Membership workspace](https://www.postman.com/spaceflight-geoscientist-47956182/gym-membership/collection/g5aqom5/gym-membership-api), and its source is in [`code/postman/`](../../postman), shared by both versions:

| Path | What it is | How it changes |
| --- | --- | --- |
| `specs/openapi.yaml` | The OpenAPI spec | Generated from the Javadoc on the controllers and DTOs, never edited by hand. `OpenApiSpecIT` fails the build when it's out of date |
| `collections/Gym Membership API` | Every endpoint, ready to send, with its docs, fields and real example responses | Generated from the spec, never edited by hand |
| `environments/monolith-local.environment.yaml` | `baseUrl` for the monolith on this machine, http://monolith.localhost | By hand |
| `environments/monolith-prod.environment.yaml` | `baseUrl` for the live monolith on Railway, https://gym-monolith.up.railway.app. The collection already defaults to it, so this is only needed to switch back from another environment | By hand |
| `environments/microservices-local.environment.yaml` | `baseUrl` for the microservices' gateway on this machine, http://microservices.localhost | By hand |
| `environments/microservices-prod.environment.yaml` | `baseUrl` for the live microservices' gateway on Railway, https://gym-microservices.up.railway.app | By hand |
| `environments/mock.environment.yaml` | `baseUrl` for the workspace's public mock server, which answers every request with its saved example, so the API can be tried without the app. Add the header `x-mock-response-code: 404` to get an error example instead | By hand |

The app also serves the spec at `/v3/api-docs` and a browsable version, built from the same Javadoc, at its root address. Live, that is https://gym-monolith.up.railway.app/v3/api-docs and https://gym-monolith.up.railway.app:

![Swagger UI showing the API overview and the Memberships, Billing, Bookings and Members endpoints](../../../report/part1/screenshots/swagger-ui.png)

**Documenting an endpoint.** Write Javadoc on the controller method (first sentence is the summary, then the details, `@param` and `@return`), on its controller class (the folder description) and on the request and response records (`@param` for each field). Mark a field that can be `null` with JSpecify's `@Nullable`, so the spec allows it. Give a new controller an `@Order`, which sets where its folder goes in Postman. Declare each error response with `@ApiResponse` on the method, and add a real example response as `src/main/resources/openapi/examples/<method>-<status>.json`. Then regenerate:

```
./mvnw verify -Dskip.unit -Dit.test=OpenApiSpecIT -Dopenapi.write=true
(cd .. && postman spec sync collection postman/specs/openapi.yaml --force)
```

**Trying it.** Open **Gym Membership API** in the workspace and send any request: it goes to the live app, so there is nothing to install. Pick the **mock** environment to get the saved examples instead, or pick the environment for the version you want: **monolith-local** or **microservices-local** for your own changes, **monolith-prod** or **microservices-prod** for the live ones. The business rules are tested in JUnit, so the collection has no tests of its own.

## Deploying

The app runs on [Railway](https://gym-monolith.up.railway.app/swagger-ui.html) and redeploys when a merge to `main` changes `code/part1/monolith/src/main`, `pom.xml` or the `Dockerfile`, once every check on the commit has passed:

| Path | What it is |
| --- | --- |
| `code/part1/monolith/Dockerfile` | Builds the jar with Maven, then runs it on a Java 21 JRE. Tests and reports are skipped, since CI already ran them |
| `.railway/railway.ts` | The Railway project as code: the service built from `code/part1/monolith/` on `main`, its health check on `/actuator/health`, and the `gym-data` volume mounted at `/data` for the JSON files |
| `.github/workflows/deploy-check.yml` | **Deploy check**: when Railway reports a deploy to GitHub as successful, polls the live app's `/actuator/info` until it reports the deployed commit. It runs after the deploy, not on the push, because Railway waits for every check on a commit before it deploys |
| `server.port=${PORT:8080}` | In `application.properties`, so the app listens on the port Railway gives it |
| `LOGGING_STRUCTURED_FORMAT_CONSOLE=logstash` | Set on the service in `railway.ts`, so the app logs JSON on Railway. Railway colours each line by its level, and every use-case call carries `useCase`, `operation`, `outcome` and `durationMs`, so a search like `@outcome:failed` lists the failed calls. Run locally, the app keeps the readable format |

To change the Railway setup, edit `.railway/railway.ts`, then from the repository root:

```
npm install --prefix .railway
railway config plan    # preview the changes
railway config apply   # apply them
```

Build and run the image locally with `docker build -t gym-membership code/part1/monolith && docker run -p 8080:8080 gym-membership`.

## Releasing

Each iteration ends with a release on GitHub. Set the new version in `pom.xml` through a PR, then tag the merge on `main`:

```
git tag v0.2.0 origin/main && git push origin v0.2.0
```

The [Release workflow](../../../.github/workflows/release.yml) checks that the tag matches `pom.xml`, runs every test, and attaches the runnable jar, `openapi.yaml` and the report PDF to the release. To write the notes yourself, create the release with `gh release create` before the workflow finishes; otherwise it lists the merged PRs.

## Packages

Package by layer with Hexagonal ports and adapters. The reasoning is in [report/part1/architecture](../../../report/part1/architecture/README.md#package-structure). Each package has a `package-info.java` saying what belongs in it.

| Package | Holds | May use |
| --- | --- | --- |
| `gym` | `GymApplication` and the `*Configuration` classes: the composition root that wires the Strategy, the Interceptor and the beans | Any package |
| `gym.controller` | REST controllers, `ErrorHandler` | `port.in`, `dto`, `domain` |
| `gym.dto` | Request and response records | `domain` |
| `gym.port.in` | Use-case interfaces | `domain` |
| `gym.port.out` | `Repository<T, ID>`, `PaymentGateway`, `NotificationSender` | `domain` |
| `gym.service` | Use-case implementations | `port.in`, `port.out`, `domain` |
| `gym.domain` | Domain model, business rules, `Money`, `Notification`, `NotFoundException`, `RuleViolationException` | The JDK only |
| `gym.adapter.persistence` | `JsonFileRepository` and each feature's JSON repository | `port.out`, `domain` |
| `gym.adapter.payment` | `FakePaymentGateway`, the simulated card provider | `port.out`, `domain` |
| `gym.adapter.notification` | `EventNotificationSender` and `NotificationLog`, delivering notifications over Spring's event bus | `port.out`, `domain` |
| `gym.adapter.logging` | `LoggingInterceptor` and other out-of-band services | `interceptor` |
| `gym.interceptor` | The Interceptor pattern: interceptor, context, dispatcher, proxy | Nothing in `gym`, so it works with any use case |

`ArchitectureTest` checks these rules, so a wrong import fails the build. If it fails, fix the dependency rather than the test.

## Shared building blocks

Use these instead of writing your own:

| Need | Use |
| --- | --- |
| A price, fee, discount or credit | `domain.Money`: always 2 decimal places, rounded half up. `Money.euros("45")`, `plus`, `minus`, `percent(15)`, `proRata(12, 30)`, `min` |
| Take a payment | Inject `port.out.PaymentGateway` and call `charge(memberId, amount)`. It returns `false` when the card is declined. List member ids under `gym.payment.declined-members` in application.properties to demo a decline |
| Tell a member something | Inject `port.out.NotificationSender` and call `send(new Notification(memberId, subject, message))`. For now `NotificationLog` writes it to the log |
| The current time | Inject the `java.time.Clock` bean |
| A repository in a unit test | Extend `gym.support.InMemoryRepository` (test sources): no files, no Spring |
| Members and memberships | `domain.Member`, `domain.Membership` (with `PlanType` and `MembershipStatus`) and their `MemberRepository` and `MembershipRepository` ports, stored in members.json and memberships.json. A membership never changes: each operation returns a new one, so save what it returns |
| Can this member book or check in? | Load the `Membership` and ask it: `canBook()` (BR-M2 trial limit, BR-M4 lapsed, BR-M3 frozen), `canCheckIn(at)` (also the Off-Peak hours), and `rules().allowsClassAt(start)` for BR-B5. After a booking, save `membership.recordBooking()` so a Trial counts it. Its `MembershipState` refuses what the state doesn't allow with a `RuleViolationException` |
| A plan's rules | `PlanFactory.create(planType)` gives the `Plan` subclass for a `PlanType`: price, trial, end date, access hours and eligibility |
| Charge a fee or penalty | Inject `port.in.RecordChargeUseCase` and call `record(membershipId, ChargeType.NO_SHOW, Money.euros(5))`. It goes on the next invoice. `creditReferral(membershipId)` gives the referrer €20 and applies the yearly cap |
| Bill a sign-up or a cancellation | Inject `port.in.CalculateChargesUseCase`: `billFirstMonth(membershipId, joined)` in UC1, `billFinal(membershipId)` in UC6 and UC13. Both take the payment and return the `Invoice`, whose `status` says whether it was paid |
| Pay arrears | Inject `port.in.PayArrearsUseCase` and call `payArrears(membershipId)` in UC14. An empty list means the card was declined, so the membership stays Lapsed |

## Adding your feature

Taking Booking as the example:

1. `domain`: `GymClass`, `Booking`, `Waitlist` and their rules. Throw `RuleViolationException` when a rule is broken and `NotFoundException` for an unknown id. The `ErrorHandler` turns them into 422 and 404 responses.
2. `port.out`: `interface GymClassRepository extends Repository<GymClass, String>`.
3. `adapter.persistence`: `JsonFileGymClassRepository extends JsonFileRepository<GymClass, String> implements GymClassRepository`. The Javadoc on `JsonFileRepository` shows the constructor.
4. `port.in`: `BookClassUseCase`, taking ids and values rather than DTOs.
5. `service`: `BookingService implements BookClassUseCase`. Inject the `java.time.Clock` bean instead of calling `now()`, so tests can fix the date.
6. `dto` and `controller`: `BookingRequest`, `BookingResponse` and `BookingController`, which calls `BookClassUseCase`.
7. Tests: unit-test the rules in `domain` and `service` with an in-memory fake of the repository port (extend `gym.support.InMemoryRepository`), plus a test for your design pattern.

## Adding an out-of-band service

Every call to a `port.in` use case already passes through the Interceptor pattern ([report/part1/architecture](../../../report/part1/architecture/README.md#pattern-3-interceptor-covered-in-lectures-week-7)), so logging, timing or auditing never goes into a controller or service:

1. Write a class in `adapter/` that implements `UseCaseInterceptor` and overrides `onBefore`, `onAfter` or `onFailure`. `UseCaseContext` gives you the use case, arguments, result, failure and elapsed time.
2. Register it in `InterceptorConfiguration` with a priority. Lower runs first on the way in and last on the way out.
