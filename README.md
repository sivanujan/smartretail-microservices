# SmartRetail – Flash Sale E-Commerce Microservices on AWS

**Group 26 · EEI6369 Cloud Computing · The Open University of Sri Lanka**
Case Study 4: E-Commerce & Smart Retail (LuxeRetail) — implemented on **AWS**.
The workbook is written for Azure, so each Azure service is mapped to its AWS equivalent below.

## Team

| Member | Student ID | GitHub | Responsibility |
|---|---|---|---|
| T. Sivanujan | 121423710 | `sivanujan` | discovery-server, api-gateway, product-service, Docker setup, CI/CD pipeline, AWS infrastructure and deployment |
| C. Thirukumaran | 221421139 | `thiru1308` | inventory-service (stock management, reservations, releases) |
| S. Luxshana | 421420763 | `luxshanasiva` | payment-service |
| T. Tharmiga | 121427708 | `Tharmiga12` | customer-service |
| A. Anthony Pillai | 721435057 | `ajanthika510` | order-service (order orchestration, circuit breakers, compensation) |

## Architecture

All seven Spring Boot applications run as separate processes inside one application container (`smartretail`). Locally, PostgreSQL runs in a separate `postgres` container; on AWS, the same image connects to **Amazon RDS for PostgreSQL** in private subnets:

```
                Client (browser / Postman)
                          │
                          ▼
              ┌────────────────────────┐
              │  api-gateway  :8080    │  Spring Cloud Gateway (single public entry)
              └───────────┬────────────┘
                          │ lb://SERVICE-NAME
                          ▼
              ┌────────────────────────┐
              │ discovery-server :8761 │  Netflix Eureka (service registry)
              └───────────┬────────────┘
     ┌──────────┬─────────┼──────────┬───────────────┐
     ▼          ▼         ▼          ▼               ▼
 product     customer   order      payment       inventory
 :8081       :8082      :8083      :8084         :8085
     │          │         │          │               │
 product_db customer_db order_db payment_db   inventory_db   (PostgreSQL, database per service)
```

**Order → Inventory → Payment flow** (inside `order-service`, remote calls protected by Resilience4j circuit breakers):

1. Validate customer → `customer-service`
2. Get product price → `product-service` (catalog details and price only)
3. Reserve stock → `inventory-service` (`POST /api/inventory/reserve` with stable `orderId` for idempotency and pessimistic row locking; `409` if insufficient stock)
4. Create payment → `payment-service` (idempotent per `orderId`)
5. Save the order as `CONFIRMED` on success, `PENDING` if payment times out with an unknown outcome (when `Idempotency-Key` is provided so retries reuse the same `orderId`), or `REJECTED` on failure (releasing reserved stock via `POST /api/inventory/release` if payment definitively fails)

## Services

| Service | Port | Database | Purpose |
|---|---|---|---|
| discovery-server | 8761 | – | Eureka registry; every service registers here |
| api-gateway | 8080 | – | Routes `/api/**` to services through Eureka, with load balancing |
| product-service | 8081 | product_db | Product catalogue details and price (new products start with 0 stock) |
| customer-service | 8082 | customer_db | Customer CRUD (unique email) |
| order-service | 8083 | order_db | Order orchestration, idempotency, circuit breakers and compensation |
| payment-service | 8084 | payment_db | Idempotent payment processing |
| inventory-service | 8085 | inventory_db | Stock management, pessimistic-locked reservations and idempotent releases |

Package layout in every service: `model · repository · dto · exception · service (+impl) · controller · config`.

## API (all through the gateway on port 8080)

| Method | Path | Description |
|---|---|---|
| GET / POST | `/api/products` | List / create products (catalog only; no quantity field) |
| GET / PUT / DELETE | `/api/products/{id}` | Read / update / delete a product |
| GET | `/api/inventory` | List all inventory records |
| GET | `/api/inventory/{productId}` | Get available stock for a product |
| POST | `/api/inventory/{productId}/add` | Add stock `{"quantity":10}` (validates product exists) |
| POST | `/api/inventory/reserve` · `/api/inventory/release` | Internal: reserve / release stock for an order (called by order-service) |
| GET / POST | `/api/customers` | List / create customers |
| GET / PUT / DELETE | `/api/customers/{id}` | Read / update / delete a customer |
| GET / POST | `/api/orders` | List / place orders `{"customerId":1,"productId":1,"quantity":2}` (supports `Idempotency-Key`) |
| GET | `/api/orders/{id}` | Get one order |
| POST | `/api/payments` | Process a payment |
| GET | `/api/payments/{id}` | Get one payment |
| GET | `/api/payments/order/{orderId}` | Payment for an order |

Every product response includes `servedByPort`, which shows which instance answered (load-balancing demo).

## Run locally

Requires Docker.

```powershell
docker compose up -d --build --remove-orphans
```

Open the Eureka dashboard at http://localhost:8761. All services should show **UP**.

```powershell
# create a product (starts with 0 units in inventory)
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/products -ContentType "application/json" -Body '{"name":"Silk Saree","description":"Flash sale item","price":49.99}'

# add 10 units of stock in inventory-service
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/inventory/1/add -ContentType "application/json" -Body '{"quantity":10}'

# create a customer
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/customers -ContentType "application/json" -Body '{"name":"Sivanujan","email":"siva@example.com","phone":"0770000000","address":"Kayts"}'

# place an order → CONFIRMED, inventory 10 → 8
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/orders -Headers @{ "Idempotency-Key" = "order-1" } -ContentType "application/json" -Body '{"customerId":1,"productId":1,"quantity":2,"paymentMethod":"CARD"}'

# verify remaining inventory and payment
Invoke-RestMethod http://localhost:8080/api/inventory/1
Invoke-RestMethod http://localhost:8080/api/payments/order/1
```

### Verified local scenarios

| Scenario | Verified Result |
|---|---|
| Normal order (`2` units from `10`) | `CONFIRMED`, inventory reduced to `8`, product details unchanged, payment `SUCCESS` |
| Quantity larger than stock (`9` when `8` remain) | `REJECTED` – insufficient stock (`409` from `inventory-service`), `8` remain, no charge |
| Retry same order (`Idempotency-Key`) | Returns existing `CONFIRMED` order without double-deducting stock (`8` remain) |
| Payment failure (`paymentMethod: "FAIL"`) | `REJECTED`, reserved stock released back to `8` |
| Concurrent orders for the final unit | Only one order `CONFIRMED`, the other `REJECTED`, inventory reaches `0` |

Circuit breaker settings in `order-service`: sliding window 5, minimum calls 3, failure threshold 50 %, open state 10 s (`HttpClientErrorException` ignored).

## Configuration

No credentials are hardcoded. The `smartretail` container and services read environment variables:

| Variable | Example |
|---|---|
| `DB_HOST` | `postgres` (or Amazon RDS endpoint) |
| `DB_PORT` | `5432` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | from AWS Secrets Manager / GitHub Secrets |
| `EUREKA_URL` | `http://localhost:8761/eureka/` |

## CI/CD – DevSecOps pipeline

`.github/workflows/devsecops.yml` runs on every push and pull request to `main`:

1. **Build + unit tests** – Maven `clean verify` for all 7 services (Java 17)
2. **SAST** – SonarQube Cloud scan of the whole repository; the pipeline stops if the **Quality Gate** fails
3. **Container build** – one `smartretail` image from the root multi-stage `Dockerfile` (non-root user), tagged with the commit SHA
4. **Container scan** – Trivy; the pipeline fails on **CRITICAL** vulnerabilities
5. **Push to Amazon ECR** – `:<commit-sha>` and `:latest` (only on push to `main`, not on pull requests)

Supply-chain hardening: third-party actions are pinned to full commit SHAs and the workflow token is read-only (`permissions: contents: read`).

GitHub → Settings → Secrets and variables → Actions:

- **Secrets:** `ACCESS_KEY`, `SECRET_ACCESS_KEY` (IAM user for CI, ECR push only), `SONAR_TOKEN`
- **Variables:** `AWS_REGION` (`ap-south-1`), `SONAR_ORG`, `SONAR_PROJECT_KEY`, `ECR_REPOSITORY`

## AWS deployment (ap-south-1, Mumbai)

```
Internet ──► Internet Gateway ──► Public subnet (10.0.0.0/20, 10.0.16.0/20)
                                   EC2 Ubuntu 24.04 (m7i-flex.large) – smartretail container
                                   Security group smartretail-app-sg: 8080 public, 22 key-based SSH
                                                │ 5432 (only from smartretail-app-sg)
                                                ▼
                                   Private subnets (10.0.128.0/20, 10.0.144.0/20)
                                   RDS PostgreSQL 16 (db.t4g.micro, Single-AZ, encrypted)
                                   Security group smartretail-db-sg · Public access: No
```

| Area | Implementation |
|---|---|
| Network | Custom VPC `smartretail-vpc` (10.0.0.0/16) across 2 Availability Zones, 2 public + 2 private subnets, Internet Gateway, no NAT gateway (cost) |
| Compute | EC2 in a public subnet running the `smartretail` image with Docker Compose |
| Database | Amazon RDS for PostgreSQL 16 in a private DB subnet group; five databases (database-per-service); TLS connections; storage encryption (KMS `aws/rds`); automated backups |
| Access control | IAM users per team member in `Group26-Admins`, root account used only for billing with MFA; EC2 IAM role instead of access keys on the server |
| Network security | `smartretail-app-sg` (8080 public, SSH key-based only) and `smartretail-db-sg` (5432 only from the app security group); Eureka 8761 is not exposed publicly (viewed through an SSH tunnel) |
| Secrets | DB password supplied through environment variables (`.env` on the server, never committed); CI credentials in GitHub Secrets |
| Monitoring & cost | RDS PostgreSQL logs exported to CloudWatch, AWS Budgets alert, `Project=SmartRetail` cost-allocation tags, Free-tier instance classes |

On EC2 the database host is the RDS endpoint and the local `postgres` container is not used:

```bash
# .env on the EC2 server (not committed)
DB_HOST=<rds-endpoint>.ap-south-1.rds.amazonaws.com
DB_USERNAME=postgres
DB_PASSWORD=********
```

Production improvements (not enabled to stay within the Free tier): RDS Multi-AZ, Application Load Balancer with an Auto Scaling Group, NAT gateway, AWS Secrets Manager rotation, and SSM Session Manager instead of SSH.

**Clean-up after the viva:** terminate EC2, delete RDS, ECR images, S3/CloudFront and the budget.
