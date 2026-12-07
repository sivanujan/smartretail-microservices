# LuxeRetail – Flash Sale Inventory & Order Microservices

**Group 26 · EEI6369 Cloud Computing · The Open University of Sri Lanka**
Case Study 4: E-Commerce & Smart Retail — implemented on **AWS** (the workbook is written for Azure; each Azure service is mapped to its AWS equivalent below).

| Member | Reg. No. | Role |
|---|---|---|
| T. Sivanujan | 121423710 | _fill in_ |
| C. Thirukumaran | 221421139 | _fill in_ |
| S. Luxshana | 421420763 | _fill in_ |
| T. Tharmiga | 121427708 | _fill in_ |
| A. Anthony Pillai | 721435057 | _fill in_ |

## Architecture

```
Global users
   │
[CloudFront CDN] ───────► [S3: product images / static assets]
   │
[App Runner: inventory-service]   [App Runner: order-service]
   │                                   │  (calls inventory to reserve stock)
   └──────────► [RDS PostgreSQL, private subnets] ◄──┘

Secrets Manager (DB password) · IAM roles · CloudWatch · AWS Budgets · Tags
CI/CD: GitHub Actions → Maven → SonarCloud → Docker → Trivy → ECR → App Runner
```

## Azure → AWS mapping

| Workbook (Azure) | This project (AWS) |
|---|---|
| Azure App Service (auto-scale) | AWS App Runner |
| Azure VM Scale Sets | EC2 Auto Scaling Group (comparison only) |
| Azure CDN | Amazon CloudFront + S3 |
| Azure SQL | Amazon RDS for PostgreSQL |
| Azure Key Vault | AWS Secrets Manager |
| Azure Container Registry | Amazon ECR |
| Application Insights / Azure Monitor | Amazon CloudWatch |
| Azure Budgets | AWS Budgets |

## Services and APIs

**inventory-service**
| Method | Path | Purpose |
|---|---|---|
| GET | `/api/products` | List products |
| GET | `/api/products/{id}` | Get one product |
| POST | `/api/products` | Create product |
| PUT | `/api/products/{id}` | Update product |
| DELETE | `/api/products/{id}` | Delete product |
| POST | `/api/products/{id}/reserve` | Reduce stock (`{"quantity": 2}`); 409 if not enough |
| GET | `/actuator/health` | Health check (App Runner) |

Stock uses **optimistic locking** (`@Version`) so two buyers cannot oversell the same item during the flash sale.

**order-service**
| Method | Path | Purpose |
|---|---|---|
| POST | `/api/orders` | Place order (`{"productId":1,"quantity":2,"customerEmail":"a@b.com"}`) |
| GET | `/api/orders` | List orders |
| GET | `/api/orders/{id}` | Get one order |
| GET | `/actuator/health` | Health check |

## Run locally

Requires Docker.

```bash
docker compose up --build
```

```bash
# create a product
curl -X POST localhost:8081/api/products -H "Content-Type: application/json" \
  -d '{"name":"Silk Saree","price":49.99,"stock":100}'

# place an order
curl -X POST localhost:8082/api/orders -H "Content-Type: application/json" \
  -d '{"productId":1,"quantity":2,"customerEmail":"buyer@example.com"}'

# check stock went down
curl localhost:8081/api/products/1
```

Without Docker: run PostgreSQL locally, then `mvn spring-boot:run` in each service folder (set `PORT=8082` for order-service).

## Configuration (environment variables)

No credentials are hardcoded. Each service reads:

| Variable | Example |
|---|---|
| `DB_URL` | `jdbc:postgresql://<rds-endpoint>:5432/luxeretail?sslmode=require` |
| `DB_USERNAME` | `postgres` |
| `DB_PASSWORD` | injected by App Runner from **Secrets Manager** |
| `INVENTORY_URL` (order-service only) | `https://<inventory-app-runner-url>` |

## CI/CD setup (GitHub → Settings → Secrets and variables → Actions)

**Secrets:** `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `SONAR_TOKEN`
**Variables:** `AWS_REGION` (e.g. `ap-southeast-1`), `SONAR_ORG` (your SonarCloud organization key)

In SonarCloud, create two projects with keys `<SONAR_ORG>_inventory-service` and `<SONAR_ORG>_order-service`, and turn off "Automatic Analysis" for both.

Pipeline stages (`.github/workflows/devsecops.yml`), run for each service:
1. Maven build + unit tests (Java 17)
2. SonarCloud scan — stops if the Quality Gate fails
3. Docker build (multi-stage, non-root), tagged with the commit SHA
4. Trivy scan — stops on CRITICAL vulnerabilities
5. Push to Amazon ECR (`:sha` and `:latest`)
6. App Runner automatic deployment from `:latest` (zero downtime)

## AWS setup checklist

1. RDS PostgreSQL in private subnets, public access **No**, database `luxeretail`
2. Secrets Manager secret holding the DB password
3. ECR repositories: `inventory-service`, `order-service`
4. Run the pipeline once so both images exist in ECR
5. App Runner service for each image: port 8080, health check `/actuator/health`, automatic deployment on, VPC connector to reach RDS, env vars above
6. S3 bucket + CloudFront distribution for product images
7. AWS Budgets (zero-spend + monthly), tags `Project=LuxeRetail`, `Owner=Group26`, CloudWatch alarms

**Clean-up after the viva:** delete App Runner services, RDS, ECR images, CloudFront, S3.
