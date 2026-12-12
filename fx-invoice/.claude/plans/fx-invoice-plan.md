# fx-invoice — Implementation Plan

> On approval, step 0 copies this plan to `fx-invoice/.claude/plans/fx-invoice-plan.md` (the file already exists, empty).

## Context
Learning project for Kubernetes (spec: `fx-invoice/.claude/specs/fx-invoice.md`).
- **Phase 1:** two Spring Boot microservices. `invoice-service` is public: it converts a foreign amount to INR by calling `fx-service`, which is internal and holds a hardcoded rate map. It then adds 18% GST.
- **Phase 2:** deploy both to the Minikube host on the LAN. The invoice API must be callable from the Mac, and the response must show which pod answered, so load balancing is visible.

### Environment facts (checked read-only over ssh)
| Item | Value | Impact |
|---|---|---|
| Mac | arm64, JDK 21, Docker 29 | Images are **not** built on the Mac (wrong arch) |
| k8s host | `192.168.1.12`, x86_64, Docker 29, JDK 21, Ubuntu | Spec says `.6` but ssh/IP is **.12** → use .12 |
| Minikube | profile `minikube`, **docker driver, containerd runtime**, k8s v1.37, node IP 192.168.49.2 | `minikube docker-env` does not work → use `docker build` + `minikube image load`. Node IP is reachable only from the host |
| kubectl | not installed on host | Use `minikube kubectl --` (alias in scripts) |
| Addons | ingress disabled, registry disabled | Enable `ingress` |

### Assumptions (spec says "make proper assumptions")
- Spring Boot **4.2.0** and Java 21, per spec. If Initializr rejects 4.2.0, use the latest 4.x it offers. groupId `com.example` per spec (overrides template's `pl.piomin.services`). Version `1.0.0`.
- Style: layered (Controller → Service → Client), no DB, so no JPA, Flyway or Docker Compose.
- Both responses get extra fields so load balancing is visible: invoice adds `invoiceHost` and `fxHost`, and fx adds `host`. Both are read from env `HOSTNAME`, which is the pod name in k8s.
- Money is rounded to 2 decimals (BigDecimal, HALF_UP), and the GST % is configurable (`invoice.gst-percentage: 18.0`).
- 2 replicas per service, namespace `fx-invoice`.
- Mac access: **Ingress (nginx addon) + `port-forward --address 0.0.0.0` to the ingress controller** on host port 8080. Port-forward goes to the ingress controller, not to a pod, so Service load balancing still applies.

## Target layout (`/Users/keshavkumar/learn26/spring-boot-concepts/fx-invoice/`)
```
CLAUDE.md                  # "## Architecture\nstyle: layered-crud" + run/deploy notes
README.md                  # build, run locally, deploy, curl examples
fx-service/                # Initializr: artifactId fx-service, package com.example.fx, deps webmvc,actuator,validation
invoice-service/           # Initializr: artifactId invoice-service, package com.example.invoice, deps webmvc,actuator,validation
k8s/ namespace.yaml  fx-service.yaml  invoice-service.yaml  ingress.yaml
scripts/ deploy.sh (runs on Mac)  remote-build-deploy.sh (runs on host)  expose.sh (start|stop|status, host)
```

## Phase 1 — Services

### Step 1: Scaffold both projects with Spring Initializr (curl, as in the spec)
`-d bootVersion=4.2.0 -d javaVersion=21 -d groupId=com.example -d dependencies=web,actuator,validation`. Check that the pom uses `spring-boot-starter-webmvc` (Boot 4 naming).

### Step 2: fx-service (port 8081 locally)
- `FxRateController`: `GET /api/rate/{currency}` returns `FxRateResponse(String currency, double rate, String host)`. The path variable is validated with `@Pattern("[A-Za-z]{3}")`.
- `FxRateService`: `Map.of("USD",84.0,"EUR",91.0,"GBP",106.0)`. It uppercases the input and throws `UnsupportedCurrencyException` for unknown codes.
- `GlobalExceptionHandler` (`@RestControllerAdvice`) returns RFC 9457 `ProblemDetail`:
  - unsupported currency → 404
  - validation → 400
  - catch-all → 500, without the exception message
- `HostInfo` small component that reads `HOSTNAME`, falling back to `InetAddress.getLocalHost()`.
- `application.yml` settings:
  - `server.port: 8081`
  - `spring.threads.virtual.enabled: true`
  - `spring.mvc.problemdetails.enabled: true`
  - `server.shutdown: graceful`
  - `management.endpoints.web.exposure.include: health,info`
  - `management.endpoint.health.probes.enabled: true`

### Step 3: invoice-service (port 8080)
- `FxClient`: an `@HttpExchange` interface, `@GetExchange("/api/rate/{currency}") FxRateResponse getRate(@PathVariable String currency)`. It is registered with Boot 4 `@ImportHttpServices(group="fx", types=FxClient.class)`, with the base URL `spring.http.serviceclient.fx.base-url: ${FX_BASE_URL:http://localhost:8081}`. If that property binding isn't available in 4.2, fall back to a `RestClient` + `HttpServiceProxyFactory` bean that reads `@ConfigurationProperties("fx")`.
- `InvoiceProperties` (`@ConfigurationProperties("invoice")`, record): `gstPercentage`.
- `InvoiceService.createInvoice(amount, currency)`: calls fx, then computes baseInr = amount×rate, gstInr = base×gst/100, total = base+gst, each rounded to 2dp. It returns `InvoiceResponse(currency, amount, rate, baseInr, gstPercentage, gstInr, totalInr, invoiceHost, fxHost)`. This is a superset of the spec JSON.
- `InvoiceController`: `GET /api/invoice?amount=100.0&currency=USD`. Both parameters have defaults, and they are validated with `@Positive` amount and `@Pattern` currency, using built-in method validation.
- Error mapping (ProblemDetail):
  - fx returns 404 → **400** "Unsupported currency"
  - fx unreachable or 5xx (`ResourceAccessException` / `HttpServerErrorException`) → **503**
  - validation → 400
  - catch-all → 500
- `application.yml`: the same base settings as fx, plus `invoice.gst-percentage: 18.0` and the fx base-url.

### Step 4: Tests (positive + negative, per template conventions; constructor injection, no Lombok)
- fx:
  - `FxRateServiceTest`: USD, lowercase `usd`, and JPY → exception.
  - `FxRateControllerTest` (`@WebMvcTest`): 200 body, 404 problem for JPY, 400 for `US1`.
- invoice:
  - `InvoiceServiceTest`, with Mockito `FxClient`: 100 USD → 8400.0 / 1512.0 / 9912.0, plus rounding (e.g. 33.33 EUR).
  - `InvoiceControllerTest` (`@WebMvcTest`, mocked service): default parameters, `amount=-5` → 400, unsupported currency → 400, fx down → 503.
- Run `./mvnw verify` in both services.

### Step 5: Local smoke test (Mac)
Run fx (8081) and invoice (8080), then `curl localhost:8080/api/invoice?amount=100&currency=USD` and check that totalInr is 9912.0.

## Phase 2 — Kubernetes on Minikube host

### Step 6: Dockerfile per service (multi-stage)
- Build stage: `eclipse-temurin:21-jdk`, `./mvnw -B -DskipTests package` (copy `pom.xml`/`.mvn` first, for layer caching).
- Runtime stage: `eclipse-temurin:21-jre`, non-root user, `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75`, `EXPOSE`, `ENTRYPOINT java -jar app.jar`.
- Add `.dockerignore` (excluding `target/` and `.idea`).

### Step 7: Manifests (`k8s/`)
- `namespace.yaml`: `fx-invoice`.
- `fx-service.yaml`:
  - Deployment with 2 replicas and image `fx-service:1.0.0`, `imagePullPolicy: IfNotPresent`, containerPort 8081.
  - Resources: requests 100m/192Mi, limits 512Mi.
  - Probes: liveness `/actuator/health/liveness`, readiness `/actuator/health/readiness`, and a startupProbe.
  - `terminationGracePeriodSeconds`.
  - **ClusterIP** Service `fx-service` 80→8081 (internal only).
- `invoice-service.yaml`:
  - Same shape as fx-service, plus a ConfigMap `invoice-config` with `FX_BASE_URL=http://fx-service` injected through `envFrom`.
  - ClusterIP Service `invoice-service` 80→8080.
- `ingress.yaml`: `ingressClassName: nginx`, path `/api/invoice` (Prefix) → `invoice-service:80`. fx is not exposed.

### Step 8: Scripts
- `scripts/deploy.sh` (Mac):
  1. `rsync -az --delete --exclude target --exclude .git` to `keshav@192.168.1.12:~/fx-invoice`, using `-i ~/.ssh/ubuntu_home_key`.
  2. `ssh … ~/fx-invoice/scripts/remote-build-deploy.sh`.
- `scripts/remote-build-deploy.sh` (host):
  1. `minikube addons enable ingress` (idempotent).
  2. For each service: `docker build -t <svc>:1.0.0` and `minikube image load <svc>:1.0.0 --overwrite`.
  3. `minikube kubectl -- apply -f k8s/`.
  4. `rollout restart` (so that a rebuilt image with the same tag is picked up), then `rollout status`.
- `scripts/expose.sh start|stop|status` (host):
  - `start` runs `nohup minikube kubectl -- port-forward --address 0.0.0.0 -n ingress-nginx svc/ingress-nginx-controller 8080:80`, with a pidfile and a log.
  - The script prints a hint if `ufw` is active and needs `ufw allow 8080/tcp`; it does not change the firewall itself.

### Step 9: Docs
- README: architecture diagram (text), local run, deploy steps, curl examples, troubleshooting. Troubleshooting covers `minikube kubectl -- get pods -n fx-invoice`, logs, and `ErrImageNeverPull`/`ImagePullBackOff`, which mean the image was not loaded.
- `CLAUDE.md` holds the architecture block.

## Verification
1. `./mvnw verify` passes in `fx-service/` and `invoice-service/`.
2. Local smoke test (Step 5) returns the spec numbers. With fx stopped, the call returns a 503 problem.
3. `scripts/deploy.sh` completes. On the host, `minikube kubectl -- get pods -n fx-invoice` shows 4 pods Ready.
4. On the host, `scripts/expose.sh start`.
5. From the Mac:
   - `curl "http://192.168.1.12:8080/api/invoice?amount=100&currency=USD"` returns the receipt with totalInr 9912.0.
   - `for i in $(seq 10); do curl -s ...; echo; done` shows `invoiceHost` and `fxHost` changing between pods (load balancing).
   - `currency=JPY` → 400 problem, `amount=-1` → 400.
   - `curl http://192.168.1.12:8080/api/rate/USD` → 404, which confirms fx is internal only.
6. Optional resilience check: `minikube kubectl -- delete pod -n fx-invoice -l app=fx-service`. Requests keep succeeding while the pods are recreated.
