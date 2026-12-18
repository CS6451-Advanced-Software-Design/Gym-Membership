# The live addresses, on Appwrite

Both live addresses are served by [Appwrite Functions](https://appwrite.io/docs/products/functions) on the Java runtime:

| Address | Function | What it starts |
| --- | --- | --- |
| https://gym-monolith.appwrite.network | `gym-monolith` | `gym-membership-2.0.0.jar` |
| https://gym-microservices.appwrite.network | `gym-microservices` | `gateway`, `member`, `membership`, `scheduling` and `billing`, each from its own `-2.0.0.jar` |

Until 18 December 2026 both ran on Railway, one container and one volume per service. Appwrite has no way to run a container image as it is, so this is the closest it gets: the same jars, run by the same `java -jar` command, behind a function that passes requests through.

## How it works

The two functions share one source folder, [launcher](launcher), and differ only in their id.

1. When Appwrite starts a container for the function, [Deployment](launcher/Deployment.java) downloads the jars from the [v2.0.0 release](https://github.com/CS6451-Advanced-Software-Design/Gym-Membership/releases/tag/v2.0.0), checks each against its SHA-256 ([Service](launcher/Service.java)), and starts each as its own JVM on a local port. They find each other with the same `*_URI` variables as [compose.yaml](../compose.yaml).
2. [Index](launcher/Index.java) waits until every service's `/actuator/health` answers, then passes each request to the monolith or the gateway and returns its answer unchanged. The one change is to the two OpenAPI specs, which name Railway as the live server in the release: they name the Appwrite address instead, so the Swagger UI's "Try it out" works.

## What differs from Railway

| | Railway (until 18 Dec 2026) | Appwrite |
| --- | --- | --- |
| Code | Built from `main` on every merge | The v2.0.0 release's jars; a merge changes nothing here |
| Microservices | Five containers on a private network | Five JVMs in one container, calling each other on `127.0.0.1` |
| Data | A volume per service, kept across deploys | The container's temporary disk: the JSON files start empty whenever Appwrite starts a new container |
| After a quiet spell | Each service woke on its own, in a few seconds | The container starts again: measured on 18 December 2026, the first request took about 18 s for the monolith and 37 s for the microservices. A request that waits longer than 55 s gets a 503 with `Retry-After` |
| Scheduled jobs | Ran if the service was awake | Run only while a container is up; start them with `POST /membership-checks` and `POST /billing-runs` |

## Deploying

The functions live in the Appwrite project named in [appwrite.config.json](appwrite.config.json). With the [Appwrite CLI](https://appwrite.io/docs/tooling/command-line/installation) logged in to an account that can reach it, from this folder:

```
appwrite push function --all
```

To run a later release, change the release address in `Deployment` and the jar names and SHA-256 values in `Service` (GitHub shows each asset's digest on the release page), then push again.
