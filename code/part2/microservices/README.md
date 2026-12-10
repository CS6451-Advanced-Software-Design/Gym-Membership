# Services (Part 2)

The Part 1 monolith in [monolith/](../../part1/monolith), split into microservices behind an API gateway. One Maven module per service; [pom.xml](pom.xml) only pins versions (Spring Boot 4.1.2, Spring Cloud 2025.1.5), so no service depends on another's code.

```mermaid
flowchart LR
    client([Postman / Swagger]) -->|"microservices.localhost, the Part 1 URLs"| gateway
    subgraph gateway [gateway: Chirag]
        direction TB
        interception[RequestInterception] --> routes[RouteConfiguration]
    end
    routes --> member & membership & scheduling & billing
    member[member: DineshReddy]
    membership[membership: Dhruv]
    scheduling["scheduling + attendance: Bharat + DineshReddy"]
    billing[billing: Chirag]
    membership -->|"register and find members"| member
    membership -->|"first, final and arrears bills, referral credits"| billing
    billing -->|"memberships, members"| membership
    scheduling -->|"access decision, trial bookings"| membership
```

Each service owns its own JSON files. The arrows between services are the requests that replace reading another feature's data in the monolith.

**Rebalance (30 Nov):** `attendance` moves from Bharat to DineshReddy, since check-in was Member's in Part 1 and Member was otherwise by far the smallest service. DineshReddy's `member` also becomes the home of the shared `Notification` adapter that Membership and Billing call to send messages — an internal adapter, not a routed path, so it doesn't touch the gateway either.

**Shared scheduling (30 Nov):** Scheduling is now shared, Bharat is working on booking rules (book, waitlist, cancel, fees) + undo + the calls to membership and billing whereas DineshReddy is working on `/classes` (the schedule), the module setup, JSON adapters, Compose, CI and the E2E tests. This sharing was done to even out the load.

**Attendance moves again, onto Scheduling (2 Dec):** `attendance`'s two endpoints (`/bookings/{bookingId}/attended`, `/bookings/{bookingId}/no-show`) ended up built on Scheduling instead of Member. Scheduling already owns the booking being marked, the class's start time (to check it has started) and the call to Billing for the no-show fee; Member calling back into Scheduling for all three would have meant the exact same cross-service call with nothing gained. `attendance` keeps its own gateway route and `ATTENDANCE_URI` — Chirag's `RouteConfiguration` and `ServiceProperties` are untouched — only the `ATTENDANCE_URI` value changes, from the monolith/member container (or port 8083 standalone) to `scheduling` (port 8084), in both `compose.yaml` and the gateway's own `application.properties` default. DineshReddy builds this part alongside the rest of his shared-scheduling work.

## Run it

From [code/](../..), with Docker running:

```bash
docker compose up --build    # the microservices, behind the gateway at http://microservices.localhost
curl microservices.localhost/plans
docker compose down          # stop; add -v to delete the data too
```

Until a service exists, [compose.yaml](../../compose.yaml) points its route at the monolith, so the whole API works now and each service takes its paths over when it is ready (the strangler fig). That is why the monolith starts too, at http://monolith.localhost. To run only the monolith, use `docker compose up --build monolith`.

## Who owns which path

| Service | Owner | Paths (the monolith's own) | Port without Docker |
| --- | --- | --- | --- |
| member | DineshReddy | `/members/{memberId}`, `/members/{memberId}/check-ins` | 8081 |
| membership | Dhruv | `/plans`, `/memberships/**`, `/membership-checks` | 8082 |
| scheduling | Bharat (booking rules, undo); DineshReddy (classes, setup, attendance, E2E tests) | `/classes/**`, `/bookings/**`, `/members/{memberId}/bookings/undo` | 8084 |
| billing | Chirag | `/memberships/{membershipId}/invoices`, `/billing-runs` | 8085 |

`attendance` (`/bookings/{bookingId}/attended`, `/bookings/{bookingId}/no-show`) keeps its own gateway route and `ATTENDANCE_URI`, which now points at `scheduling` (port 8084) — see the note above.

Routes are in [RouteConfiguration](gateway/src/main/java/gym/gateway/RouteConfiguration.java). The more specific ones come first, because they carve paths out of another service's prefix.

## Add your service

1. Create `microservices/<name>/` with a `pom.xml` whose parent is `gym:services` (copy [gateway/pom.xml](gateway/pom.xml) and swap the dependencies), and add `<module><name></module>` to [pom.xml](pom.xml).
2. Use package `gym.<name>`, `server.port=${PORT:808x}` from the table, and expose `/actuator/health` (add `spring-boot-starter-actuator`).
3. Add a block to [compose.yaml](../../compose.yaml), and point the gateway's `<NAME>_URI` at it:

   ```yaml
   billing:
     build:
       context: microservices
       args:
         SERVICE: billing
     environment:
       PORT: "8080"    # every container listens on 8080; the 808x ports are only for running without Docker
     volumes:
       - billing-data:/data
     healthcheck: *healthcheck
   ```

   Then set the gateway's `BILLING_URI: http://billing:8080`, add `billing-data:` under `volumes:`, and add the service under the gateway's `depends_on`. Every service keeps its own JSON files on its own volume; no service reads another's.
4. Run `docker compose up --build` and send your paths through `microservices.localhost`.

## Logging

The monolith logged every use-case call through its Interceptor ([`gym.interceptor`](../../part1/monolith/src/main/java/gym/interceptor)). That point no longer sees a whole request, so the same pattern now sits in the gateway ([`gym.gateway.interceptor`](gateway/src/main/java/gym/gateway/interceptor)) and logs every routed request:

```
call   POST /billing-runs -> billing
done   POST /billing-runs -> billing in 11 ms: 201
failed POST /bookings/nope/attended -> attendance in 10 ms: 404
```

The gateway gives each request an `X-Request-Id` (or keeps the caller's) and forwards exactly one, so a service can log the same id. Each response also names the route that handled it in `X-Gateway-Route`. A service that is down gets 503 with its name, after at most 2 seconds.

## CI and deploys

Each version has its own workflow, which runs only when its folder changes:

| Workflow | Runs on | Jobs |
| --- | --- | --- |
| [Monolith](../../../.github/workflows/monolith.yml) | `code/part1/monolith/**` | Monolith: Unit tests, Integration tests, End-to-end tests, Metrics (coverage, PMD, CK, SonarQube), Docker build |
| [Microservices](../../../.github/workflows/microservices.yml) | `code/part2/microservices/**` | Microservices: Tests, Metrics (coverage, PMD, CK, SonarQube), Docker build (one per service) |

**Metrics (DineshReddy, confirmed with Chirag):** the Microservices workflow's `metrics` job mirrors [the monolith's](../../../.github/workflows/monolith.yml), one service at a time, then a single SonarQube Cloud scan across the whole reactor under its own project, `CS6451-Advanced-Software-Design_Gym-Membership-microservices`, so it never overwrites the monolith's own SonarQube project or its §9 report. There's no coverage or PMD gate yet (the monolith's were calibrated over months of its own tests; these five modules are too new for either threshold to mean anything) - the job only reports, same as the monolith did before §9.

### Deployment

Railway deploys six services from [.railway/railway.ts](../../../.railway/railway.ts), all in the `production` environment of the `gym-membership` project:

| Railway service | Built from | Public URL | Volume |
| --- | --- | --- | --- |
| `gym-membership` | the monolith, `code/part1/monolith` | https://gym-monolith.up.railway.app | `gym-data` |
| `gateway` | this folder, `SERVICE=gateway` | https://gym-microservices.up.railway.app | none |
| `member`, `membership`, `scheduling`, `billing` | this folder, `SERVICE=<name>` | none: reached only through the gateway, over Railway's private network | `<name>-data` |

The services find each other with the same `*_URI` variables as [compose.yaml](../../compose.yaml), set to each service's private domain on port 8080. A merge to main redeploys only the services whose folder (or the shared `pom.xml` and `Dockerfile`) changed, once every check on the commit has passed. [Deploy check](../../../.github/workflows/deploy-check.yml) confirms each deploy went live. Merging a change to `railway.ts` does not apply it: run `railway config plan`, then `railway config apply`, from a linked checkout. After the folder move in #208 nobody did, so Railway kept building the old paths and skipped every deploy until 6 Dec. Until 10 Dec only the monolith and the gateway were deployed, with every gateway route pointing at the monolith.

**Staying inside the Hobby plan ($5 a month of usage).** All six Railway services sleep after about 5 minutes without traffic and wake on the next request, so the first request after a quiet spell takes a few seconds. The gateway can wake before the service it calls does, so for up to `WAKE_TIMEOUT` (30 s on Railway) it keeps retrying a GET or HEAD that can't reach its service instead of answering 503; writes are never retried. If a write gets a 503 after a quiet spell, send it again a few seconds later. Each is capped at 512 MB and runs the JVM with `-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k`; measured on 29 Nov, each used about 135 MB and started in under 2 seconds, so each costs about $1.50 a month awake, and all six about $9, close to the hard limit: that is why they sleep. The workspace emails at $5 of usage and takes everything offline at $10, the lowest hard limit Railway allows. Calls between services are not retried, so a sign-up after a quiet spell can get a 503 while Membership, Member and Billing wake: send a GET to each route first (e.g. `/plans`, `/members/{id}`, `/memberships/{id}/invoices`), or send the write again.
