# fx-invoice

Two Spring Boot 4.2 / Java 21 services, used to learn Kubernetes.

| Service | Port | Endpoint | What it does |
|---|---|---|---|
| invoice-service | 8080 | `GET /api/invoice?amount=100&currency=USD` | Converts to INR using fx-service and adds 18% GST |
| fx-service | 8081 | `GET /api/rate/{currency}` | Returns a hardcoded rate (USD, EUR, GBP) |

## Build and test
```bash
(cd fx-service && ./mvnw verify)
(cd invoice-service && ./mvnw verify)
```

## Run locally
In two terminals:
```bash
java -jar fx-service/target/fx-service-1.0.0.jar
java -jar invoice-service/target/invoice-service-1.0.0.jar
```
```bash
curl "http://localhost:8080/api/invoice?amount=100&currency=USD"
```
```json
{"currency":"USD","amount":100.0,"rate":84.0,"baseInr":8400.0,"gstPercentage":18.0,"gstInr":1512.0,"totalInr":9912.0,"invoiceHost":"...","fxHost":"..."}
```
`invoiceHost` and `fxHost` name the machine (in Kubernetes, the pod) that answered.

`FX_BASE_URL` sets where invoice-service finds fx-service (default `http://localhost:8081`).

## Logging
Logs are JSON by default. For readable text, add `--spring.profiles.active=human-logs` to the `java -jar` command.

Every request has an id (`X-Request-Id`), which invoice-service passes on to fx-service. Search both logs for it to follow one call. Send your own with `curl -H "X-Request-Id: test-1" ...`, or read it from the response headers with `curl -i`. Actuator calls are not logged.

## Errors
Errors are RFC 9457 Problem Details.

| Case | Status |
|---|---|
| Invalid `amount` or `currency` | 400 |
| Unsupported currency | 400 from invoice-service, 404 from fx-service |
| fx-service down or failing | 503 |

## Deploy
Kubernetes deployment is phase 2 and not implemented yet.
