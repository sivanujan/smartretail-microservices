# SmartRetail – Flash Sale E-Commerce Microservices on AWS

**Group 26 · EEI6369 Cloud Computing · The Open University of Sri Lanka**
Case Study 4: E-Commerce & Smart Retail (LuxeRetail) — implemented on **AWS**.
The workbook is written for Azure, so each Azure service is mapped to its AWS equivalent below.

## Team

| Member | Student ID | Responsibility |
|---|---|---|
| T. Sivanujan | 121423710 | discovery-server, api-gateway, docker-compose, CI/CD, AWS deployment |
| C. Thirukumaran | 221421139 | _service_ |
| S. Luxshana | 421420763 | _service_ |
| T. Tharmiga | 121427708 | _service_ |
| A. Anthony Pillai | 721435057 | _service_ |

## Architecture

In the full local Docker Compose setup, all seven Spring Boot applications run as separate processes inside one application container (`smartretail`), with PostgreSQL in a separate `postgres` container (`postgres_data` volume):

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

## Repository Status (`main` vs Local)

- **Already on `main`:** `discovery-server/`, `api-gateway/`, `product-service/`, `order-service/`, `docker-compose.yml`, `.github/workflows/devsecops.yml`, `README.md`.
- **Still local (pending push):** `customer-service/`, `payment-service/`, `inventory-service/`, root `Dockerfile`, `docker/start-services.sh`, `docker/init-databases.sql`, and `docker/migrate-to-inventory.ps1`.
- **Fresh-clone note:** `docker-compose.yml` builds the single `smartretail` image from the root `Dockerfile` and mounts `./docker/init-databases.sql`. A fresh clone of `main` cannot run `docker compose up --build` until the remaining services (`customer-service`, `payment-service`, `inventory-service`), root `Dockerfile`, and `docker/` scripts are published.

## API (all through the gateway on port 8080)

| Method | Path | Description |
|---|---|---|
| GET / POST | `/api/products` | List / create products (catalog only; no quantity field) |
| GET / PUT / DELETE | `/api/products/{id}` | Read / update / delete a product |
| GET | `/api/inventory` | List all inventory records |
| GET | `/api/inventory/{productId}` | Get available stock for a product |
| POST | `/api/inventory/{productId}/add` | Add stock `{"quantity":10}` (validates product exists) |
| GET / POST | `/api/customers` | List / create customers |
| GET / PUT / DELETE | `/api/customers/{id}` | Read / update / delete a customer |
| GET / POST | `/api/orders` | List / place orders `{"customerId":1,"productId":1,"quantity":2}` (supports `Idempotency-Key`) |
| GET | `/api/orders/{id}` | Get one order |
| GET / POST | `/api/payments` | List / process payments |
| GET | `/api/payments/order/{orderId}` | Payment for an order |

Every product response includes `servedByPort`, which shows which instance answered (load-balancing demo).

## Run locally (Verified Local Setup)

Requires Docker and the full local workspace (see **Repository Status** above).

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

## CI/CD – DevSecOps pipeline (Planned / Pending Update)

`.github/workflows/devsecops.yml` on `main` still contains the earlier multi-service workflow (`inventory-service`, `order-service`) and has not yet been updated for the full 7-service single-image (`smartretail`) setup. Target pipeline stages:

1. Maven build + unit tests (Java 17)
2. SonarCloud scan – stops if the Quality Gate fails
3. Docker build (multi-stage, non-root user), tagged with the commit SHA
4. Trivy image scan – stops on CRITICAL vulnerabilities
5. Push to Amazon ECR (`:sha` and `:latest`)

GitHub → Settings → Secrets and variables → Actions:

- **Secrets:** `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `SONAR_TOKEN`
- **Variables:** `AWS_REGION`, `SONAR_ORG`

## AWS deployment (Target Architecture — Not Yet Deployed)

- EC2 instance running the `smartretail` container with Docker Compose, image pulled from ECR
- Security group: only port **8080** (gateway) open to the public; **8761** (Eureka) restricted to the admin IP
- RDS PostgreSQL in a private subnet (optional; local `postgres` container is used for the verified local setup)
- Secrets Manager for the database password, IAM roles, CloudWatch logs, AWS Budgets alerts
- Tags: `Project=SmartRetail`, `Owner=Group26`

**Clean-up after the viva:** terminate EC2, delete RDS, ECR images, S3/CloudFront and the budget.
