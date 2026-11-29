import { defineRailway, github, project, service, volume } from "railway/iac";

// The Railway project both versions are deployed to. Preview a change with `railway config plan`, apply it with
// `railway config apply`. Railway builds each service from its own folder under code/ and redeploys it on a merge
// to main that touches that folder, once every check on the commit has passed.
const repo = "CS6451-Advanced-Software-Design/Gym-Membership";

export default defineRailway(() => {
  // The JSON files the monolith stores its data in. A volume keeps them across redeploys and restarts
  const data = volume("gym-data", { sizeMB: 500, region: "iad" });

  // Part 1: the monolith, built from code/monolith/Dockerfile
  const monolith = service("gym-membership", {
    source: github(repo, { branch: "main", rootDirectory: "/code/monolith", checkSuites: true }),
    build: {
      builder: "DOCKERFILE",
      dockerfilePath: "Dockerfile",
      watchPatterns: ["/code/monolith/src/main/**", "/code/monolith/pom.xml", "/code/monolith/Dockerfile"],
    },
    healthcheck: "/actuator/health",
    healthcheckTimeout: 120,
    volumeMounts: { "/data": data },
    // JSON logs, so Railway colours each line by level and can filter on fields such as useCase and outcome
    env: { LOGGING_STRUCTURED_FORMAT_CONSOLE: "logstash" },
  });

  // Part 2: the API gateway, built from code/microservices/Dockerfile with SERVICE as the module (Railway passes a
  // service's variables to the Dockerfile's ARGs). Like Compose, it sends every route to the monolith over Railway's
  // private network until that route's service is deployed; then that *_URI points at the service instead
  const internal = "http://${{gym-membership.RAILWAY_PRIVATE_DOMAIN}}:8080";
  const gateway = service("gateway", {
    source: github(repo, { branch: "main", rootDirectory: "/code/microservices", checkSuites: true }),
    build: {
      builder: "DOCKERFILE",
      dockerfilePath: "Dockerfile",
      watchPatterns: ["/code/microservices/pom.xml", "/code/microservices/Dockerfile", "/code/microservices/gateway/**"],
    },
    healthcheck: "/actuator/health",
    // Its public address, fixed here so the deploy check knows where to look
    networking: { serviceDomains: { "gym-microservices-production.up.railway.app": { port: 8080 } } },
    healthcheckTimeout: 120,
    env: {
      SERVICE: "gateway",
      LOGGING_STRUCTURED_FORMAT_CONSOLE: "logstash",
      MEMBER_URI: internal,
      MEMBERSHIP_URI: internal,
      ATTENDANCE_URI: internal,
      SCHEDULING_URI: internal,
      BILLING_URI: internal,
    },
  });

  return project("gym-membership", {
    variables: { managed: true },
    resources: [monolith, gateway, data],
  });
});
