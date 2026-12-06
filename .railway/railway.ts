import { defineRailway, github, project, service, volume } from "railway/iac";

// The Railway project both versions are deployed to. Preview a change with `railway config plan`, apply it with
// `railway config apply`. Railway builds each service from its own folder under code/ and redeploys it on a merge
// to main that touches that folder, once every check on the commit has passed.
const repo = "CS6451-Advanced-Software-Design/Gym-Membership";

// Keeps both services inside the Hobby plan's $5 of usage. Each sleeps after about 5 minutes without traffic and wakes
// on the next request (the first one takes a few seconds, and may get a 502 while the app starts), and each is capped
// at 512 MB. The JVM flags trade peak speed for memory and a faster start: one GC thread, and the quick C1 compiler
// only. A sleeping monolith skips its 05:00 and 06:00 jobs; run them with POST /membership-checks and /billing-runs
const deploy = {
  sleepApplication: true,
  limitOverride: { containers: { cpu: 1, memoryBytes: 512 * 1024 * 1024 } },
};
const jvm = "-XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xss512k";

export default defineRailway(() => {
  // The JSON files the monolith stores its data in. A volume keeps them across redeploys and restarts
  const data = volume("gym-data", { sizeMB: 500, region: "iad" });

  // Part 1: the monolith, built from code/part1/monolith/Dockerfile
  const monolith = service("gym-membership", {
    source: github(repo, { branch: "main", rootDirectory: "/code/part1/monolith", checkSuites: true }),
    build: {
      builder: "DOCKERFILE",
      dockerfilePath: "Dockerfile",
      watchPatterns: ["/code/part1/monolith/src/main/**", "/code/part1/monolith/pom.xml", "/code/part1/monolith/Dockerfile"],
    },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 120,
    volumeMounts: { "/data": data },
    deploy,
    // JSON logs, so Railway colours each line by level and can filter on fields such as useCase and outcome
    env: { LOGGING_STRUCTURED_FORMAT_CONSOLE: "logstash", JAVA_TOOL_OPTIONS: jvm },
  });

  // Part 2: the API gateway, built from code/part2/microservices/Dockerfile with SERVICE as the module (Railway passes a
  // service's variables to the Dockerfile's ARGs). Like Compose, it sends every route to the monolith over Railway's
  // private network until that route's service is deployed; then that *_URI points at the service instead
  const internal = "http://${{gym-membership.RAILWAY_PRIVATE_DOMAIN}}:8080";
  const gateway = service("gateway", {
    source: github(repo, { branch: "main", rootDirectory: "/code/part2/microservices", checkSuites: true }),
    build: {
      builder: "DOCKERFILE",
      dockerfilePath: "Dockerfile",
      watchPatterns: ["/code/part2/microservices/pom.xml", "/code/part2/microservices/Dockerfile", "/code/part2/microservices/gateway/**"],
    },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 120,
    deploy,
    env: {
      SERVICE: "gateway",
      LOGGING_STRUCTURED_FORMAT_CONSOLE: "logstash",
      JAVA_TOOL_OPTIONS: jvm,
      MEMBER_URI: internal,
      MEMBERSHIP_URI: internal,
      ATTENDANCE_URI: internal,
      SCHEDULING_URI: internal,
      BILLING_URI: internal,
      // The monolith sleeps too and takes about 15 s to wake, so the first GET waits for it instead of getting a 503
      WAKE_TIMEOUT: "30s",
    },
  });

  return project("gym-membership", {
    variables: { managed: true },
    resources: [monolith, gateway, data],
  });
});
