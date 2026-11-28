# Microservices for the DS assignment

This folder contains the Spring Cloud architecture and monitoring setup for the coursework:

- Config Server
- Service discovery (Eureka)
- API Gateway
- Product service with resilience patterns
- Order service using Axon CQRS and a MySQL read model
- Facture service with an independent MySQL database
- Prometheus metrics collection and a provisioned Grafana dashboard

## Start the infrastructure

From the repository root, start three independent MySQL databases and Axon Server:

`docker compose -f .\microservices\cqrs-compose.yaml up -d`

Check all database containers with
`docker compose -f .\microservices\cqrs-compose.yaml ps` and wait for the three
MySQL health checks to show `healthy`. Then start each application in a
separate terminal from the repository root:

1. `.\backend\mvnw -f .\microservices\pom.xml -pl config-server spring-boot:run`
2. `.\backend\mvnw -f .\microservices\pom.xml -pl service-discovery spring-boot:run`
3. Product, normal run: `.\backend\mvnw -f .\microservices\pom.xml -pl product-service spring-boot:run`.
   For the optional latency demonstration, set `$env:DEMO_FAULTS_ENABLED="true"` first in that terminal, then run the same command. Remove the variable after stopping the demo process with `Remove-Item Env:DEMO_FAULTS_ENABLED`.
4. `.\backend\mvnw -f .\microservices\pom.xml -pl order-service spring-boot:run`
5. `.\backend\mvnw -f .\microservices\pom.xml -pl facture-service spring-boot:run`
6. `.\backend\mvnw -f .\microservices\pom.xml -pl api-gateway spring-boot:run`

Start monitoring in another terminal:

`docker compose -f .\microservices\compose.yaml up -d`

Then test the routing:

- `http://localhost:8761` -> Eureka dashboard
- `http://localhost:8081/api/products` -> product service direct call
- `http://localhost:8080/product/api/products` -> API gateway route
- `http://localhost:8080/api/orders` -> CQRS order query through the gateway
- `http://localhost:8080/api/factures` -> facture service through the gateway
- `http://localhost:8083/api/factures` -> facture service direct call
- `http://localhost:8024` -> Axon Server dashboard
- `http://localhost:8081/actuator/prometheus` -> Prometheus metrics
- `http://localhost:8082/actuator/prometheus` -> order service metrics
- `http://localhost:8083/actuator/prometheus` -> facture service metrics
- `http://localhost:8081/swagger-ui/index.html` -> Product API documentation
- `http://localhost:8082/swagger-ui/index.html` -> Order API documentation
- `http://localhost:8083/swagger-ui/index.html` -> Facture API documentation
- `http://localhost:9411` -> Zipkin distributed traces
- `http://localhost:9090/targets` -> Prometheus scrape target status
- `http://localhost:3001` -> Grafana (`admin` / `admin` on first start); open the **Achat / Achat Microservices** dashboard

## Angular front-end for microservices

The existing Angular app has a separate **Microservices** page at
`http://localhost:4200/microservices`. It reads the product catalog, creates and
cancels orders, and creates/lists invoices through the API Gateway. The legacy
pages continue to call the original backend.

Start the microservices listed above, then start the Angular app from
`frontend/` with `npm start`. The development proxy forwards `/ms-api/*` to
`MICROSERVICES_GATEWAY_URL` (default `http://localhost:8080`) without changing
the existing `/api/*` backend proxy. For Docker Compose, set
`MICROSERVICES_GATEWAY_URL` in the root `.env`; the default points from the
frontend container to the host Gateway at port 8080.

## SonarQube quality analysis

The Jenkins pipeline runs tests for the Maven microservices and publishes a
separate SonarQube project named `achat-microservices`. JaCoCo reports are
generated for each service during `verify` and included in that analysis. Set
up the existing local SonarQube instance and the Jenkins `sonar-token`
credential as described in [`../ci/README.md`](../ci/README.md), then run the
pipeline with `RUN_SONAR` enabled.

Import `postman/microservice s.postman_collection.json` and
`postman/microservices-local.postman_environment.json` into Postman to run the
API examples. The collection saves the created order ID for the cancel request.

## CQRS order API

Axon Server stores the order events; the order service rebuilds and updates its query projection in its own MySQL database (`achat_cqrs`). Commands and events use Jackson so Java record payloads can be serialized. The general Axon serializer remains at its default so existing XML tracking tokens in MySQL remain readable. Flyway creates the projection and Axon persistence tables. Reads may briefly lag behind accepted commands while the event projection is being updated.

Create an order:

```http
POST http://localhost:8080/api/orders
Content-Type: application/json

{"productId":"p-1","quantity":2}
```

Cancel an order with `POST http://localhost:8080/api/orders/{orderId}/cancel`, then query the projection with `GET http://localhost:8080/api/orders`.

The local database defaults in `order-service/application.yml` are for development only. Override them with `CQRS_DB_URL`, `CQRS_DB_USERNAME`, and `CQRS_DB_PASSWORD` for other environments.

## Facture API

The facture service owns invoices and invoice lines in the `achat_factures` database. It resolves every product ID through an OpenFeign client registered in Eureka before accepting the invoice; supplier IDs remain references because no supplier microservice is included here. The requested unit price is still snapshotted on each invoice line. Totals and discounts are calculated by the service.

Create an invoice through the gateway:

```http
POST http://localhost:8080/api/factures
Content-Type: application/json

{
  "fournisseurId": 42,
  "detailsFacture": [
    {
      "productId": "p-1",
      "qteCommandee": 2,
      "prixUnitaire": 1200.00,
      "pourcentageRemise": 10
    }
  ]
}
```

List invoices with `GET /api/factures`, fetch one with `GET /api/factures/{id}`, filter by supplier with `GET /api/factures/fournisseur/{fournisseurId}`, and archive one with `PUT /api/factures/{id}/archive`.

## Resilience and metrics

Product data is stored in the separate `achat_products` database. The product
service uses the `productService` Resilience4j instance:

- Retry: 3 total attempts with a fixed 500 ms wait.
- Rate limiter: 5 calls per second, rejecting excess calls immediately.
- Circuit breaker: opens at a 50% failure rate after at least 5 calls in a 10-call window, then waits 10 seconds before recovery checks.
- Time limiter: 5 seconds for asynchronous product reads.
- Fallbacks return an explicit HTTP error instead of fabricated product data.

The facture-to-product Feign call uses Eureka load balancing, 2-second connect /
4-second read timeouts, three attempts and a circuit breaker. An unknown product
is rejected; if the catalogue service is unavailable, the invoice request fails
with HTTP 503 rather than silently accepting an unverified product. The remote
response is checked for a matching product ID and a price; malformed data fails
with HTTP 502. The requested invoice price remains snapshotted as in the API
contract.

For a bounded local latency demonstration, start product-service with
`DEMO_FAULTS_ENABLED=true`, then call
`GET http://localhost:8081/api/demo/faults/slow?delayMs=6000`. It should return
HTTP 504 at the configured 5-second limit. This test-only endpoint is disabled
by default and must not be enabled in a production deployment.

To demonstrate dependency availability handling, leave facture-service running,
stop the Product Java process, and create an invoice through the Gateway. The
Feign catalogue call should fail closed with HTTP 503. Restart Product before
continuing. For the product database case, stop only `mysql-products` as shown
below; the product API should return a controlled service error rather than
returning fabricated product data.

To demonstrate Eureka load balancing, start a second product-service instance
in another terminal on port 8084:

`.\backend\mvnw -f .\microservices\pom.xml -pl product-service "-Dspring-boot.run.arguments=--server.port=8084" spring-boot:run`

Confirm both product instances in Eureka, then send repeated requests to
`http://localhost:8080/product/api/products` and inspect the
`X-Service-Instance` response header. The two instances share the same
development database and each enforces its own local rate limit.

Spring Actuator exposes Prometheus-format metrics at `/actuator/prometheus` for each application. Prometheus scrapes those endpoints from Docker using `host.docker.internal`; ensure the applications are running before checking targets. Resilience4j metrics are also exported by Micrometer and visualized on the provisioned dashboard. Micrometer Tracing exports distributed traces to Zipkin at `http://localhost:9411`; make a request through the Gateway and search by service or trace ID in Zipkin.

For database-dependency testing, stop only the product database with
`docker compose -f .\microservices\cqrs-compose.yaml stop mysql-products`, call
the product API, and observe the controlled error/metrics. Restart it with
`docker compose -f .\microservices\cqrs-compose.yaml start mysql-products`.
Repeat carefully for `mysql-factures` only after a successful invoice has been
created. Do not use `down -v` during a demo.

Stop monitoring with `docker compose -f .\microservices\compose.yaml down`. Stop the CQRS dependencies separately with `docker compose -f .\microservices\cqrs-compose.yaml down`; this keeps their named volumes. Add `-v` only when intentionally deleting local metrics, events, or database data.
