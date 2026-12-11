# Implementation {#implementation}

These are five short pieces of code that show how the microservices actually work. Each one still does the same
job it did in the monolith, but now the services talk to each other over HTTP instead of calling a method
directly, and each service keeps its own data.

## A Service's Own REST API

```java
@PostMapping("/members/{memberId}/check-ins")
@ResponseStatus(HttpStatus.CREATED)
public CheckInResponse checkIn(@PathVariable String memberId) {
    return CheckInResponse.from(checkIns.checkIn(memberId));
}
```

*The Member service's own check-in endpoint, same as Part 1 ([`MemberController`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/controller/MemberController.java#L49))*

This controller looks the same as before. It takes the member ID from the path, calls the [`CheckInUseCase`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/port/in/CheckInUseCase.java) port,
and turns the result into a response. The controller doesn't know that checking in now has to call another
service over HTTP first.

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

*[`HttpMembershipGate`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/adapter/http/HttpMembershipGate.java#L33), how Member asks Membership if a member can check in, since it can't read
`memberships.json` itself anymore*

In the monolith this was one call to [`MembershipService`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part1/monolith/src/main/java/gym/service/MembershipService.java). Now it's two HTTP calls to the Membership service.
[`Calls.call`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/adapter/http/Calls.java) wraps both of them, so a 404, a 5xx, or no answer in time turns into the right exception, instead of
a raw HTTP error leaking out.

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

*[`JsonFileRepository.write()`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/adapter/persistence/JsonFileRepository.java#L98), used by every service to save its own JSON file*

Every service has its own copy of this class instead of one shared copy. We did that on purpose, so a bug in one
service's storage code can't break another service's build. It writes to a temporary file first and only then
moves it into place, so a crash halfway through a save can never leave a half-written file behind.

## The Gateway's Routes

```java
return route("attendance", services.attendance(), interception,
        "/bookings/{bookingId}/attended", "/bookings/{bookingId}/no-show")
        .and(route("scheduling", services.scheduling(), interception,
                "/members/{memberId}/bookings/undo", "/classes/**", "/bookings/**"))
        .and(route("member", services.member(), interception,
                "/members/{memberId}", "/members/{memberId}/check-ins"))
        .and(route("billing", services.billing(), interception,
                "/memberships/{membershipId}/invoices", "/billing-runs"))
        .and(route("membership", services.membership(), interception,
                "/plans", "/memberships/**", "/membership-checks"));
```

*[`RouteConfiguration`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/gateway/src/main/java/gym/gateway/RouteConfiguration.java#L26), one route per service, checked in this order*

The paths a client calls never changed. The gateway just decides which service answers each one. A smaller,
more specific path, like a membership's invoices, has to be listed before a bigger route like `/memberships/**`, or
it would never get a turn.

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

*Member's part of [`code/compose.yaml`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/compose.yaml#L34)*

Running `docker compose up --build` from [`code/`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/tree/v2.0.0/code) starts every service, the gateway, and the proxy that answers
`microservices.localhost`. `MEMBERSHIP_URI` here is the same setting [`ServiceProperties`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/java/gym/member/adapter/http/ServiceProperties.java) reads from
[`application.properties`](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/blob/v2.0.0/code/part2/microservices/member/src/main/resources/application.properties). Outside Compose it defaults to `localhost:8082`, so each service still works fine on
its own too.
