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
 product     customer   order      payment      notification
 :8081       :8082      :8083      :8084        :8085
     │          │         │          │               │
 product_db customer_db order_db payment_db  notification_db   (PostgreSQL, database per service)
```

**Order flow** (inside order-service, every remote call protected by a Resilience4j circuit breaker):

1. Get customer → customer-service
2. Get product price → product-service
3. Reserve stock → product-service (`409` if not enough stock)
4. Create payment → payment-service
5. Save the order as `CONFIRMED`, or `REJECTED` with a reason

notification-service then reads the order and the customer and creates the message for the buyer.

## Services

| Service | Port | Database | Purpose |
|---|---|---|---|
| discovery-server | 8761 | – | Eureka registry; every service registers here |
| api-gateway | 8080 | – | Routes `/api/**` to services through Eureka, with load balancing |
| product-service | 8081 | product_db | Product catalogue, stock, flash-sale reservation (`@Version` optimistic locking) |
| customer-service | 8082 | customer_db | Customer CRUD (unique email) |
| order-service | 8083 | order_db | Order orchestration, circuit breakers and fallbacks |
| payment-service | 8084 | payment_db | Payment records |
| notification-service | 8085 | notification_db | Order notifications |

Package layout in every service: `model · repository · dto · exception · service (+impl) · controller · config`.

## API (all through the gateway on port 8080)

| Method | Path | Description |
|---|---|---|
| GET / POST | `/api/products` | List / create products |
| GET / PUT / DELETE | `/api/products/{id}` | Read / update / delete a product |
| POST | `/api/products/{id}/reserve` | Reserve stock `{"quantity":2}` → `409` if insufficient |
| GET / POST | `/api/customers` | List / create customers |
| GET / PUT / DELETE | `/api/customers/{id}` | Read / update / delete a customer |
| GET / POST | `/api/orders` | List / place orders `{"customerId":1,"productId":1,"quantity":2}` |
| GET | `/api/orders/{id}` | Get one order |
| GET / POST | `/api/payments` | List / create payments |
| GET | `/api/payments/order/{orderId}` | Payment for an order |
| POST | `/api/notifications/order/{orderId}` | Send a notification for an order |

Every product response includes `servedByPort`, which shows which instance answered (load-balancing demo).

## Run locally

Requires Docker.

```bash
docker compose up -d --build
```

Open the Eureka dashboard at http://localhost:8761. All services should show **UP**.

```powershell
# create a product
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/products -ContentType "application/json" -Body '{"name":"Silk Saree","description":"Flash sale item","price":49.99,"stock":10}'

# create a customer
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/customers -ContentType "application/json" -Body '{"name":"Sivanujan","email":"siva@example.com","phone":"0770000000","address":"Kayts"}'

# place an order → CONFIRMED, stock 10 → 8
Invoke-RestMethod -Method Post -Uri http://localhost:8080/api/orders -ContentType "application/json" -Body '{"customerId":1,"productId":1,"quantity":2}'

# payment and notification
Invoke-RestMethod http://localhost:8080/api/payments/order/1
Invoke-RestMethod -Method Post http://localhost:8080/api/notifications/order/1
```

### Tested scenarios

| Scenario | Result |
|---|---|
| Normal order | `CONFIRMED`, stock reduced, payment `SUCCESS`, notification sent |
| Quantity larger than stock | `REJECTED` – insufficient stock (409 from product-service) |
| payment-service stopped | First calls fail, then `CircuitBreaker 'paymentService' is OPEN` – fallback, no waiting |
| payment-service restarted | Circuit goes HALF_OPEN → CLOSED, orders confirmed again |

Circuit breaker settings: sliding window 5, minimum calls 3, failure threshold 50 %, open state 10 s.

## Configuration

No credentials are hardcoded. Each service reads environment variables:

| Variable | Example |
|---|---|
| `SERVER_PORT` | `8081` |
| `DB_URL` | `jdbc:postgresql://<host>:5432/product_db` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | from AWS Secrets Manager / GitHub Secrets |
| `EUREKA_URL` | `http://discovery-server:8761/eureka` |

## Azure → AWS mapping

| Workbook (Azure) | This project (AWS) |
|---|---|
| Azure Virtual Machines | Amazon EC2 |
| Azure VM Scale Sets | EC2 Auto Scaling Group |
| Azure Load Balancer / Application Gateway | Application Load Balancer + Spring Cloud Gateway |
| Azure CDN | Amazon CloudFront + S3 |
| Azure Database for PostgreSQL | Amazon RDS for PostgreSQL |
| Azure Key Vault | AWS Secrets Manager |
| Azure Container Registry | Amazon ECR |
| Azure Monitor / Application Insights | Amazon CloudWatch |
| Azure Cost Management + Budgets | AWS Budgets |

## CI/CD – DevSecOps pipeline

`.github/workflows/devsecops.yml` runs for each service:

1. Maven build + unit tests (Java 17)
2. SonarCloud scan – stops if the Quality Gate fails
3. Docker build (multi-stage, non-root user), tagged with the commit SHA
4. Trivy image scan – stops on CRITICAL vulnerabilities
5. Push to Amazon ECR (`:sha` and `:latest`)

GitHub → Settings → Secrets and variables → Actions:

- **Secrets:** `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `SONAR_TOKEN`
- **Variables:** `AWS_REGION`, `SONAR_ORG`

## AWS deployment

- EC2 instance running the services with Docker Compose, images pulled from ECR
- Security group: only port **8080** (gateway) open to the public; **8761** (Eureka) restricted to the admin IP
- RDS PostgreSQL in a private subnet (optional; local Postgres container for the demo)
- Secrets Manager for the database password, IAM roles, CloudWatch logs, AWS Budgets alerts
- Tags: `Project=SmartRetail`, `Owner=Group26`

**Clean-up after the viva:** terminate EC2, delete RDS, ECR images, S3/CloudFront and the budget.
