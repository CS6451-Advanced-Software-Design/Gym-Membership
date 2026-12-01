# Member service

The Part 1 Member feature: profiles and check-in, plus Attendance (check-in was Member's in Part 1; the Part 2
split's `attendance` service moved here rather than staying a fifth, very thin service). Port 8081 when run on
its own, data in `members.json` and `check-ins.json` on its own volume.

The code is DineshReddy's Part 1 Member code moved over: `Member`, `CheckIn`, `MemberService`, the JSON
adapters and the notification adapter, unchanged. What changed is where the check-in rule comes from: the
monolith's `MemberService` read `MembershipRepository` directly and asked `Membership.canCheckIn`; now
Membership owns that decision, so this asks `MembershipGate` over HTTP instead.

## API

The Part 1 paths, JSON and problems, which the gateway sends here:

| Method and path | Does |
| --- | --- |
| `GET /members/{memberId}` | a member's profile |
| `POST /members/{memberId}/check-ins` | UC: Check In, if the current membership's state and plan allow it right now |
| `GET /members/{memberId}/check-ins` | every check-in, oldest first |

For the other services, instead of reading or writing members themselves:

| Method and path | Caller | Replaces |
| --- | --- | --- |
| `GET /members?email=` | Membership | finding a returning member by email at sign-up (UC1) |
| `POST /members` | Membership | registering a new member at sign-up |

## What it calls

| Service | Requests |
| --- | --- |
| Membership (Dhruv) | `GET /memberships?memberId=` to find the member's current (not cancelled) membership, then `GET /memberships/{id}/access?at=` for `canCheckIn` |

These requests are the contract for the Membership service, written out on `HttpMembershipGate`. If Membership
doesn't answer within 2 s, check-in gets a 503 problem; viewing a profile and registering don't call out at all.

## Switching the gateway over

`MEMBER_URI` moves off the monolith once this service exists, since Membership and Billing both call it
directly. `ATTENDANCE_URI` points here too, since attended/no-show marking moved here with check-in - that
still needs a call out to Scheduling (which owns the booking being marked), not yet built.
