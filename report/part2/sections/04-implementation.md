# Implementation {#implementation}

Five short excerpts show what actually changed in the code once the services were split: each one still answers the
same REST API as the monolith, but now reaches the others only over HTTP, keeps its own data, and is wired together
by the gateway and `code/compose.yaml`.

## A Service's Own REST API

```java
@PostMapping("/members/{memberId}/check-ins")
@ResponseStatus(HttpStatus.CREATED)
public CheckInResponse checkIn(@PathVariable String memberId) {
    return CheckInResponse.from(checkIns.checkIn(memberId));
}
```

*The Member service's own check-in endpoint, unchanged from Part 1 (`MemberController`)*

The controller is the same shape it always was: it takes the path variable, calls the inbound port
(`CheckInUseCase`), and maps the result to a DTO. Nothing here knows that `checkIns.checkIn` now has to ask another
service over HTTP before it can save anything; that's the point of keeping the port between them.

## One Service Calling Another Over HTTP

```java
public CurrentMembership currentMembership(String memberId, LocalDateTime at) {
    List<Membership> memberships = Calls.call(SERVICE, () -> membership.get()
            .uri(uri -> uri.path("/memberships").queryParam("memberId", memberId).build())
            .retrieve()
            .body(MEMBERSHIPS));
    String membershipId = (memberships == null ? List.<Membership>of() : memberships).stream()
            .filter(current -> current.status() != MembershipStatus.CANCELLED)
            .findFirst()
            .map(Membership::membershipId)
            .orElseThrow(() -> new NotFoundException("Current membership for member", memberId));
    AccessJson access = Calls.call(SERVICE, () -> membership.get()
            .uri(uri -> uri.path("/memberships/{membershipId}/access").queryParam("at", at).build(membershipId))
            .retrieve()
            .body(AccessJson.class));
    return new CurrentMembership(membershipId, access.canCheckIn());
}
```

*`HttpMembershipGate`, the driven adapter Member uses for the check-in rule, now that `MembershipGate` can no longer
read `memberships.json` directly*

In the monolith this was one method call into `MembershipService`. Here it's two HTTP requests to the Membership
service, wrapped in `Calls.call` so a 404, a 5xx or a timeout each turn into the right domain exception instead of a
raw `RestClientException` leaking out of the adapter.

## Each Service Keeping Its Own Data

```java
private void write() {
    try {
        Path directory = file.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path temporary = Files.createTempFile(directory, file.getFileName().toString(), ".tmp");
        mapper.writerWithDefaultPrettyPrinter().writeValue(temporary.toFile(), entities.values());
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    } catch (IOException exception) {
        throw new UncheckedIOException("Could not write " + file, exception);
    }
}
```

*`JsonFileRepository.write()`, the generic adapter behind `members.json`, `check-ins.json` and every other service's
own files*

Each service got its own copy of this class rather than a shared library, on purpose: a bug or a version bump in one
service's persistence can't break another's build. Writing to a temporary file and moving it into place means a
crash mid-write never leaves a half-written `members.json` behind.

## The Gateway's Routes

```java
return route("attendance", services.attendance(), interception,
        "/members/{memberId}/check-ins", "/bookings/{bookingId}/attended", "/bookings/{bookingId}/no-show")
        .and(route("scheduling", services.scheduling(), interception,
                "/members/{memberId}/bookings/undo", "/classes/**", "/bookings/**"))
        .and(route("member", services.member(), interception,
                "/members/{memberId}"))
        .and(route("billing", services.billing(), interception,
                "/memberships/{membershipId}/invoices", "/billing-runs"))
        .and(route("membership", services.membership(), interception,
                "/plans", "/memberships/**", "/membership-checks"));
```

*`RouteConfiguration`, one `RouterFunction` per service, tried in the order they're declared*

The API a client sees never changed: the gateway just decides which container answers each path. Routes that carve
a path out of another service's prefix, like a member's own check-ins against the rest of `/members/**`, have to be
listed before the broader route or they'd never be reached.

## Running Everything Together

```yaml
member:
  build:
    context: part2/microservices
    args:
      SERVICE: member
  environment:
    PORT: "8080"
    MEMBERSHIP_URI: http://membership:8080
  volumes:
    - member-data:/data
  healthcheck: *healthcheck
```

*Member's block in `code/compose.yaml`*

`docker compose up --build` from `code/` builds and starts every service, the gateway and the proxy that answers
`microservices.localhost`. `MEMBERSHIP_URI` here is exactly the property `ServiceProperties` reads in
`application.properties`; outside Compose it defaults to `localhost:8082`, so each service can also run and be
tested completely on its own.
