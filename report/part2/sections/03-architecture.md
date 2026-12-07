# Microservices Architecture {#architecture}

<!--
Owner: Bharat. 2 marks. About 1 page.
One clear diagram of the microservices: the API gateway, every service with its own data, and arrows labelled with
the calls between services. A short caption under it says what the reader should notice.
Evidence: the diagram and owner table in code/part2/microservices/README.md, and code/compose.yaml
-->

![Our microservices: the gateway, each service with its own JSON data, and the calls between services](../architecture/microservices-architecture.png){width=95%}

The diagram is about how the Part 1 monolith was split into separate services and how those services work now together in Part 2 as microservices.

In the diagram, the client talks through Postman or Swagger to the gateway. The gateway handles every URL and it passes the respective request to their right service. No data is stored on the gateway side. The URL is the same as it was in Part 1, for the end user nothing looks different in terms of using the application even though the system in the backend has changed completely from a monolith to microservices.

Each solid arrow shows which paths the gateway sends to each service such as /members/… towards member (profiles, check-ins) service, /plans, /memberships/… towards membership (sign-up, freeze, cancel) and so on. So now each service is now responsible for one feature.

The dashed arrows show the HTTP calls from one service to another service. It's about when one service wants to communicate with another service for an information request or asking for performing an operation. In the monolith, method calls were used. Now, in microservices there are network calls between programs.

Each service has its own data now, which means, each microservice is responsible for storing, reading, updating and managing its own data. For example, in Scheduling, now it owns classes.json and bookings.json and now billing can not open them. Other services cannot directly access or modify its data files.

Overall, the diagram shows that now each service has its own data and the URLs which refer to them from gateway and HTTP call is done when one service wants to communicate or needs another service data.

