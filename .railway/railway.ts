import { defineRailway, github, project, service, volume } from "railway/iac";

// The Railway project the app is deployed to. Preview a change with `railway config plan`, apply it with
// `railway config apply`. Railway builds code/monolith/Dockerfile and redeploys on every merge to main once CI passes.
export default defineRailway(() => {
  // The JSON files the app stores its data in. A volume keeps them across redeploys and restarts
  const data = volume("gym-data", { sizeMB: 500, region: "iad" });

  const gym = service("gym-membership", {
    source: github("CS6451-Advanced-Software-Design/Gym-Membership", { branch: "main", rootDirectory: "/code/monolith", checkSuites: true }),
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

  return project("gym-membership", {
    variables: { managed: true },
    resources: [gym, data],
  });
});
