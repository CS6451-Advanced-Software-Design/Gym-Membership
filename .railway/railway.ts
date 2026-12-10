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

  // Part 2: each microservice is built from code/part2/microservices/Dockerfile with SERVICE as the module (Railway
  // passes a service's variables to the Dockerfile's ARGs), listens on 8080 and keeps its JSON files on a volume of its
  // own. They reach each other over Railway's private network, with the same *_URI variables as compose.yaml
  const at = (name: string) => `http://\${{${name}.RAILWAY_PRIVATE_DOMAIN}}:8080`;
  const microservice = (name: string, uris: Record<string, string>) => {
    const files = volume(`${name}-data`, { sizeMB: 500, region: "iad" });
    return [
      service(name, {
        source: github(repo, { branch: "main", rootDirectory: "/code/part2/microservices", checkSuites: true }),
        build: {
          builder: "DOCKERFILE",
          dockerfilePath: "Dockerfile",
          watchPatterns: ["/code/part2/microservices/pom.xml", "/code/part2/microservices/Dockerfile", `/code/part2/microservices/${name}/**`],
        },
        healthcheck: "/actuator/health",
        healthcheckTimeout: 120,
        volumeMounts: { "/data": files },
        deploy,
        env: { SERVICE: name, PORT: "8080", LOGGING_STRUCTURED_FORMAT_CONSOLE: "logstash", JAVA_TOOL_OPTIONS: jvm, ...uris },
      }),
      files,
    ];
  };
  const member = microservice("member", { MEMBERSHIP_URI: at("membership") });
  const membership = microservice("membership", { MEMBER_URI: at("member"), BILLING_URI: at("billing") });
  const scheduling = microservice("scheduling", { MEMBERSHIP_URI: at("membership"), BILLING_URI: at("billing") });
  const billing = microservice("billing", { MEMBER_URI: at("member"), MEMBERSHIP_URI: at("membership") });

  // The API gateway, the only public entry to the microservices. Marking a booking attended or a no-show goes to
  // Scheduling (ATTENDANCE_URI), which owns the booking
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
      MEMBER_URI: at("member"),
      MEMBERSHIP_URI: at("membership"),
      ATTENDANCE_URI: at("scheduling"),
      SCHEDULING_URI: at("scheduling"),
      BILLING_URI: at("billing"),
      // The services sleep too and take about 15 s to wake, so the first GET waits for them instead of getting a 503
      WAKE_TIMEOUT: "30s",
    },
  });

  return project("gym-membership", {
    variables: { managed: true },
    resources: [monolith, data, ...member, ...membership, ...scheduling, ...billing, gateway],
  });
});
