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

## Deploy to Minikube

```
Mac --:8080--> Ubuntu host (port-forward) --> ingress-nginx --> invoice-service (2 pods)
                                                                     |
                                                                     v
                                                              fx-service (2 pods, internal only)
```

The Ubuntu host needs Docker and a running Minikube. It does not need `kubectl`.

1. From the Mac, copy, build and deploy:
   ```bash
   ./scripts/deploy.sh
   ```
   `REMOTE` and `SSH_KEY` override the target host and ssh key.
2. On the Ubuntu host, open port 8080 (run it again after a reboot):
   ```bash
   ~/fx-invoice/scripts/expose.sh start    # also: stop, status
   ```
3. From the Mac:
   ```bash
   curl "http://192.168.1.12:8080/api/invoice?amount=100&currency=USD"
   ```

Images are built on the host because the Mac is ARM and the host is x86. They are loaded with `minikube image load`, so no registry is needed.

### Load balancing
```bash
for i in $(seq 10); do curl -s http://192.168.1.12:8080/api/invoice; echo; done
```
`invoiceHost` changes between calls. `fxHost` stays the same for a given `invoiceHost`: invoice-service reuses its connection to fx-service, and a Kubernetes Service balances connections, not requests.

### Troubleshooting
On the Ubuntu host:
```bash
alias kubectl="minikube kubectl --"
kubectl -n fx-invoice get pods
kubectl -n fx-invoice logs -l app=invoice-service --prefix --tail=100
kubectl -n fx-invoice describe pod <pod>
cat ~/.fx-invoice-forward.log
```

| Symptom | Likely cause |
|---|---|
| `ErrImageNeverPull` | The image was not loaded into Minikube; run `./scripts/deploy.sh` again |
| Connection refused from the Mac | The port-forward is not running; run `expose.sh start` |
| Connection times out from the Mac | A firewall on the host; with ufw, `sudo ufw allow 8080/tcp` |
