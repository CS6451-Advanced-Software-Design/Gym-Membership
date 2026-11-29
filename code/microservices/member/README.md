# Member service

Owns the members' profiles: name, email, and the student ID, employer and family ID that decide the Student plan and the Corporate and Family discounts. Port 8081 when run on its own, data in `members.json` on its own volume.

## Why it is a service (Chen et al., 2017)

In the purified DFD of UC1 Sign Up, the monolith's one `signUp` method is several operations. One of them, **register member**, is the only operation whose output is **member** (rules 3 and 4), so *register member + member* is a candidate microservice. Every other operation that needs a member (check eligibility, calculate the discount) only reads it, so they call this service instead of keeping a copy.

## API

| Method and path | Who calls it | Answers |
| --- | --- | --- |
| `GET /members/{memberId}` | clients, through the gateway | the member, or 404 |
| `GET /members?email=` | Membership, to recognise a returning member at sign-up | a list of 0 or 1 members |
| `GET /members` | Billing, to find a member's family for the Family discount | every member |
| `POST /members` | Membership, at sign-up | 201 with a new member, or 200 with the returning member who had this email, id unchanged |

The gateway only routes `/members/{memberId}`, so the last three are reachable only inside the Compose network.

## Run it on its own

```bash
cd code/microservices
./mvnw -pl member spring-boot:run
curl -X POST localhost:8081/members -H 'Content-Type: application/json' -d '{"name":"Ann Byrne","email":"ann@example.com"}'
```
