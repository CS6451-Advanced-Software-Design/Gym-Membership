# Services (Part 2)

The Part 1 monolith in [monolith/](../monolith), split into microservices behind an API gateway. One Maven module per service; [pom.xml](pom.xml) only pins versions (Spring Boot 4.1.2, Spring Cloud 2025.1.5), so no service depends on another's code.

```mermaid
flowchart LR
    client([Postman / Swagger]) -->|"microservices.localhost, the Part 1 URLs"| gateway
    subgraph gateway [gateway: Chirag]
        direction TB
        interception[RequestInterception] --> routes[RouteConfiguration]
    end
    routes --> member & membership & attendance & scheduling & billing
    member[member: DineshReddy]
    membership[membership: Dhruv]
    attendance[attendance: DineshReddy]
    scheduling[scheduling: Bharat + DineshReddy]
    billing[billing: Chirag]
    membership -->|"register and find members"| member
    membership -->|"first, final and arrears bills, referral credits"| billing
    billing -->|"memberships, members"| membership
    scheduling & attendance -->|"access decision, trial bookings"| membership
```

Each service owns its own JSON files. The arrows between services are the requests that replace reading another feature's data in the monolith.

**Rebalance (30 Nov):** `attendance` moves from Bharat to DineshReddy, since check-in was Member's in Part 1 and Member was otherwise by far the smallest service. Paths and routing are unchanged — `attendance` was already its own service with its own gateway route and `ATTENDANCE_URI`, so this is a change of who builds it, not of the gateway (Chirag's `RouteConfiguration`, `ServiceProperties` and `compose.yaml` stay exactly as they are). DineshReddy's `member` also becomes the home of the shared `Notification` adapter that Membership and Billing call to send messages — an internal adapter, not a routed path, so it doesn't touch the gateway either.

**Shared scheduling (30 Nov):** Scheduling is now shared, Bharat is working on booking rules (book, waitlist, cancel, fees) + undo + the calls to membership and billing whereas DineshReddy is working on `/classes` (the schedule), the module setup, JSON adapters, Compose, CI and the E2E tests. This sharing was done to even out the load.

## Run it

From [code/](..), with Docker running:

```bash
docker compose up --build    # the microservices, behind the gateway at http://microservices.localhost
curl microservices.localhost/plans
docker compose down          # stop; add -v to delete the data too
```

Until a service exists, [compose.yaml](../compose.yaml) points its route at the monolith, so the whole API works now and each service takes its paths over when it is ready (the strangler fig). That is why the monolith starts too, at http://monolith.localhost. To run only the monolith, use `docker compose up --build monolith`.

## Who owns which path

| Service | Owner | Paths (the monolith's own) | Port without Docker |
| --- | --- | --- | --- |
| member | DineshReddy | `/members/{memberId}` | 8081 |
| membership | Dhruv | `/plans`, `/memberships/**`, `/membership-checks` | 8082 |
| attendance | DineshReddy | `/members/{memberId}/check-ins`, `/bookings/{bookingId}/attended`, `/bookings/{bookingId}/no-show` | 8083 |
| scheduling | Bharat (booking rules, undo); DineshReddy (classes, setup, E2E tests) | `/classes/**`, `/bookings/**`, `/members/{memberId}/bookings/undo` | 8084 |
| billing | Chirag | `/memberships/{membershipId}/invoices`, `/billing-runs` | 8085 |

Routes are in [RouteConfiguration](gateway/src/main/java/gym/gateway/RouteConfiguration.java). The more specific ones come first, because they carve paths out of another service's prefix.

## Add your service

1. Create `microservices/<name>/` with a `pom.xml` whose parent is `gym:services` (copy [gateway/pom.xml](gateway/pom.xml) and swap the dependencies), and add `<module><name></module>` to [pom.xml](pom.xml).
2. Use package `gym.<name>`, `server.port=${PORT:808x}` from the table, and expose `/actuator/health` (add `spring-boot-starter-actuator`).
3. Add a block to [compose.yaml](../compose.yaml), and point the gateway's `<NAME>_URI` at it:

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

The monolith logged every use-case call through its Interceptor ([`gym.interceptor`](../monolith/src/main/java/gym/interceptor)). That point no longer sees a whole request, so the same pattern now sits in the gateway ([`gym.gateway.interceptor`](gateway/src/main/java/gym/gateway/interceptor)) and logs every routed request:

```
call   POST /billing-runs -> billing
done   POST /billing-runs -> billing in 11 ms: 201
failed POST /bookings/nope/attended -> attendance in 10 ms: 404
```

The gateway gives each request an `X-Request-Id` (or keeps the caller's) and forwards exactly one, so a service can log the same id. Each response also names the route that handled it in `X-Gateway-Route`, which the Microservices workflow's end-to-end job checks for every route. A service that is down gets 503 with its name, after at most 2 seconds.

## CI and deploys

Each version has its own workflow, which runs only when its folder changes:

| Workflow | Runs on | Jobs |
| --- | --- | --- |
| [Monolith](../../.github/workflows/monolith.yml) | `code/monolith/**` | Monolith: Unit tests, Integration tests, End-to-end tests, Metrics (coverage, PMD, CK, SonarQube), Docker build |
| [Microservices](../../.github/workflows/microservices.yml) | `code/microservices/**`, `code/compose.yaml`, and `code/monolith/**` since Compose runs it | Microservices: Tests, Docker build (one per service), End-to-end tests (Compose up, then one request per route through the gateway) |

**Metrics (DineshReddy, confirmed with Chirag):** the Microservices workflow has no equivalent to the Monolith workflow's `metrics` job yet, so no microservice gets coverage, CK, PMD or SonarQube checked. Adding that job (looping over whichever service modules exist) is in progress, mirroring [the monolith's `metrics` job](../../.github/workflows/monolith.yml).

Railway deploys both from [.railway/railway.ts](../../.railway/railway.ts): the monolith as `gym-membership`, and the gateway as `gateway` at https://gym-microservices.up.railway.app, which reaches the monolith over Railway's private network. When your service is ready, add it there as well (its `SERVICE`, its watch patterns, a volume) and point the gateway's `*_URI` at it, then add it to the Docker build matrix in the Microservices workflow. [Deploy check](../../.github/workflows/deploy-check.yml) confirms each deploy went live.

**Staying inside the Hobby plan ($5 a month of usage).** Both Railway services sleep after about 5 minutes without traffic and wake on the next request, so the first request after a quiet spell takes a few seconds (and can get a 502 while the app starts). Each is capped at 512 MB and runs the JVM with `-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k`; measured on 29 Nov, each used about 135 MB and started in under 2 seconds, so even awake all month the two cost about $3. The workspace emails at $5 of usage and takes everything offline at $10, the lowest hard limit Railway allows. A new service should get the same `deploy` and `JAVA_TOOL_OPTIONS` in `railway.ts`, and adds roughly $1.50 a month if it never sleeps.
