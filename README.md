# Securing Microservices and Containers

A two-service Spring Boot application with a complete container and Kubernetes security story: hardened Docker images, Pod Security Standards, default-deny NetworkPolicies, secrets managed via `Secret` objects, Helm packaging, and a Trivy-based vulnerability assessment workflow.

## 1. Architecture

```
                          +------------------------+
  HTTPS (TLS)             |  ingress-nginx         |
  --------------->        |  (TLS termination,     |
                          |   rate limiting)       |
                          +-----------+------------+
                                      |
               +----------------------+------------------------+
               |                                               |
               v                                               v
     +-------------------+                            +-------------------+
     |   auth-service    |                            |  product-service  |
     |   Spring Boot     |<--- JWT validate ---<-----|   Spring Boot     |
     |   port 8081       |   (internal only)         |   port 8082       |
     +-------------------+                            +-------------------+
          |  issues JWT                                    |
          |                                                |
          +-------- K8s Secret: jwt-secret ----------------+
                       (mounted as env JWT_SECRET)
```

Both services are stateless, run as non-root uid 65532 from distroless base images, and sit behind default-deny NetworkPolicies that whitelist only the flows in the diagram.

## 2. Project layout

```
microservices-security/
├── auth-service/          # Spring Boot JWT issuer
├── product-service/       # Spring Boot CRUD API, verifies JWT locally
├── k8s/                   # Raw Kubernetes manifests (namespace, secrets, deployments, network policies, ingress)
├── helm/microservices-app # Helm chart that templates everything in k8s/
├── security/              # Trivy scan script, CI workflow, vulnerability report
├── docker-compose.yml     # Quick local bring-up without Kubernetes
└── README.md
```

## 3. Running locally with Docker Compose

```bash
# From repo root
docker compose up --build

# Register + login
curl -X POST http://localhost:8081/api/auth/register \
     -H 'Content-Type: application/json' \
     -d '{"username":"alice","password":"SuperStrong!123"}'

TOKEN=$(curl -s -X POST http://localhost:8081/api/auth/login \
             -H 'Content-Type: application/json' \
             -d '{"username":"admin","password":"Admin@12345"}' | jq -r .token)

# Call the product service with the token
curl http://localhost:8082/api/products -H "Authorization: Bearer $TOKEN"
```

Default demo admin is `admin` / `Admin@12345`. Change before any real deployment.

## 4. Deploying to Kubernetes

### 4.1 With raw manifests

```bash
# Build and push images to your registry
docker build -t <registry>/valignit/auth-service:1.0.0    ./auth-service
docker build -t <registry>/valignit/product-service:1.0.0 ./product-service
docker push <registry>/valignit/auth-service:1.0.0
docker push <registry>/valignit/product-service:1.0.0

# Apply manifests in order
kubectl apply -f k8s/00-namespace.yaml
kubectl apply -f k8s/01-secrets.yaml
kubectl apply -f k8s/10-auth-deployment.yaml
kubectl apply -f k8s/20-product-deployment.yaml
kubectl apply -f k8s/30-network-policies.yaml
kubectl apply -f k8s/40-ingress.yaml
```

### 4.2 With Helm

```bash
helm install microservices-app ./helm/microservices-app \
     --set authService.image.repository=<registry>/valignit/auth-service \
     --set productService.image.repository=<registry>/valignit/product-service \
     --set-file jwt.secret=./secrets/jwt.b64     # provide real secret out-of-band
```

Upgrade with `helm upgrade` and roll back with `helm rollback`.

## 5. Security controls implemented

### 5.1 Container image security
- Multi-stage build: JDK only in the build stage; final image is `gcr.io/distroless/java17-debian12:nonroot`.
- Runs as uid/gid 65532 (`nonroot`); no shell, no package manager, no setuid binaries.
- `.dockerignore` keeps build artifacts and local IDE metadata out of the context.

### 5.2 Kubernetes hardening
- Namespace labelled `pod-security.kubernetes.io/enforce: restricted`.
- Pod `securityContext`: `runAsNonRoot`, explicit uid, `seccompProfile: RuntimeDefault`.
- Container `securityContext`: `readOnlyRootFilesystem`, `allowPrivilegeEscalation: false`, `capabilities.drop: [ALL]`.
- Dedicated `ServiceAccount` per service, `automountServiceAccountToken: false`.
- Resource requests/limits on every container to prevent noisy-neighbor and resource-exhaustion attacks.
- Liveness and readiness probes using the actuator health endpoint.

### 5.3 Network policies
- Namespace default-denies all ingress and egress.
- Explicit allow-list:
  - DNS egress to `kube-system`.
  - Ingress to `auth-service` from `ingress-nginx` namespace and from `product-service` pods only.
  - Ingress to `product-service` from `ingress-nginx` only.
  - Egress from `product-service` to `auth-service` only.

### 5.4 Secrets management
- JWT signing key stored in a Kubernetes `Secret`, mounted as an env var (`JWT_SECRET`).
- Demo secret is clearly marked; production guidance is to inject via SealedSecrets, External Secrets Operator, or a KMS-backed CSI driver.
- Secret is never logged by the application (`application.yml` turns off Spring error detail; actuator health shows no details).

### 5.5 Application-level security
- BCrypt cost 12 for password hashes.
- JWTs signed with HS256, 1-hour TTL, issuer claim pinned.
- Product service authorizes per-endpoint by role (`USER` for reads, `ADMIN` for writes).
- Bean Validation on every request DTO, generic "invalid credentials" response to prevent user enumeration.
- Security headers (frameOptions deny, nosniff, XSS-protection) enabled.

## 6. Vulnerability assessment

Full before/after report at [`security/VULNERABILITY-ASSESSMENT.md`](security/VULNERABILITY-ASSESSMENT.md).

Run locally:

```bash
./security/trivy-scan.sh
```

This runs three Trivy scans (filesystem, image, config) and fails the build on any HIGH/CRITICAL finding. CI integration in `security/trivy-ci.yaml` uploads SARIF to the GitHub Security tab.

## 7. API reference

| Method | Path                    | Auth          | Description                       |
|--------|-------------------------|---------------|-----------------------------------|
| POST   | /api/auth/register      | public        | Register a new USER                |
| POST   | /api/auth/login         | public        | Exchange username/password for JWT |
| POST   | /api/auth/validate      | internal only | Validate a bearer token            |
| GET    | /api/products           | USER, ADMIN   | List products                      |
| GET    | /api/products/{id}      | USER, ADMIN   | Get one product                    |
| POST   | /api/products           | ADMIN         | Create a product                   |
| DELETE | /api/products/{id}      | ADMIN         | Delete a product                   |

## 8. Tooling summary

| Area                | Tool                          |
|---------------------|-------------------------------|
| Build               | Maven + Spring Boot 3.2.5     |
| Container           | Docker, distroless base       |
| Orchestration       | Kubernetes 1.29+              |
| Packaging           | Helm 3                        |
| Image / IaC scan    | Trivy 0.51+                   |
| CI                  | GitHub Actions                |
| TLS / routing       | ingress-nginx                 |

## 9. Next steps for production

- Sign images with cosign and enforce signature verification via Kyverno or Gatekeeper admission policies.
- Move from a shared HS256 JWT secret to asymmetric RS256 / Ed25519 so only the auth-service holds the private key.
- Enable mTLS between services with a service mesh (Istio or Linkerd).
- Replace in-memory user and product stores with PostgreSQL; manage credentials via External Secrets.
- Add distributed tracing (OpenTelemetry) and a SIEM pipeline for auth-failure events.
