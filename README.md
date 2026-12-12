# Spring Boot on AWS ECS Fargate — with Terraform and zero-key CI/CD

![CI/CD](https://github.com/ChampOP008/ecs-fargate-springboot-cicd/actions/workflows/ci-cd.yml/badge.svg)

A production-style delivery pipeline for a Java 17 / Spring Boot 3 REST API. Every push to `main` is tested, built into a container, pushed to Amazon ECR and rolled out to ECS Fargate behind an Application Load Balancer. If the new version fails its health checks, ECS rolls back by itself.

GitHub Actions signs in to AWS through **OIDC**, so no AWS access keys are stored anywhere.

## Architecture

```mermaid
flowchart LR
    dev[git push main] --> gha[GitHub Actions<br/>test · build · scan]
    gha -- OIDC AssumeRole --> iam[IAM deploy role<br/>least privilege]
    gha -- docker push :sha --> ecr[(Amazon ECR<br/>immutable tags · scan on push)]
    gha -- new task definition --> ecs

    user((User)) --> alb[Application Load Balancer<br/>:80]
    subgraph vpc[VPC 10.20.0.0/16 · 2 Availability Zones]
        alb --> t1[Fargate task<br/>AZ-a]
        alb --> t2[Fargate task<br/>AZ-b]
    end
    ecs[ECS service<br/>circuit breaker + rollback<br/>CPU target tracking 2→6] --- t1 & t2
    t1 & t2 --> cw[CloudWatch Logs<br/>+ 5xx alarm]
    ecr --> t1 & t2
```

## Screenshots

**CI/CD pipeline on GitHub Actions.** Tests, Terraform checks and the Docker build run in parallel. The deploy job runs once AWS is connected through OIDC.

![GitHub Actions pipeline](docs/screenshots/ci-pipeline.png)

**API running locally.** Health probe, version endpoint, create and update, plus validation and not-found errors as RFC 7807 problem JSON.

![API responses](docs/screenshots/api-local.png)

**Test suite.**

![mvn verify](docs/screenshots/tests.png)

**On my portfolio:** [abhay-naik-portfolio.netlify.app](https://abhay-naik-portfolio.netlify.app/#projects)

![Portfolio card](docs/screenshots/portfolio-card.png)

## What this project shows

| Area | What I built |
|---|---|
| **Backend** | Spring Boot 3 REST API: validation, RFC 7807 error bodies, Actuator liveness/readiness probes, graceful shutdown |
| **Containers** | Multi-stage Dockerfile, non-root user, JVM heap sized from container memory, image health check |
| **Infrastructure as Code** | Terraform for VPC, subnets in 2 AZs, ALB, target group, ECR, ECS cluster/service, IAM, autoscaling, alarms |
| **CI/CD** | GitHub Actions: `mvn verify` → `terraform validate` → Docker build → push → rolling deploy that waits for a stable service |
| **Security** | OIDC instead of stored keys; deploy role limited to one repo's `main` branch; tasks only reachable from the ALB; immutable, scanned images |
| **Reliability** | 2+ tasks across AZs, deployment circuit breaker with automatic rollback, CPU target-tracking autoscaling, 5xx alarm |
| **Cost awareness** | No NAT Gateway in the demo setup (saves ~$40/month), ECR lifecycle policy, 14-day log retention |

## API

| Method | Path | Description |
|---|---|---|
| `GET` | `/api/info` | Service name and running version (the git SHA) |
| `GET` | `/api/tasks` | List tasks |
| `POST` | `/api/tasks` | Create `{ "title": "...", "description": "..." }` |
| `GET` | `/api/tasks/{id}` | Get one task |
| `PATCH` | `/api/tasks/{id}?status=DONE` | Change status (`TODO`, `IN_PROGRESS`, `DONE`) |
| `DELETE` | `/api/tasks/{id}` | Delete |
| `GET` | `/actuator/health` | Health (used by the ALB) |

## Run locally

```bash
cd app
mvn spring-boot:run          # or: docker build -t task-api . && docker run -p 8080:8080 task-api
curl -X POST localhost:8080/api/tasks -H 'Content-Type: application/json' -d '{"title":"hello"}'
```

## Deploy to AWS

Needs Terraform ≥ 1.6, the AWS CLI and Docker.

```bash
cd infra
terraform init

# 1. Create the registry first so there is somewhere to push the first image
terraform apply -target=aws_ecr_repository.app

# 2. Push a bootstrap image
REPO=$(terraform output -raw ecr_repository_url)
aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin "${REPO%/*}"
docker build -t "$REPO:bootstrap" ../app && docker push "$REPO:bootstrap"

# 3. Create everything else
terraform apply
terraform output app_url
```

Then in GitHub → **Settings → Secrets and variables → Actions → Variables**, add `AWS_ROLE_ARN` with the value of `terraform output github_deploy_role_arn`. From then on, each push to `main` deploys itself.

**Tear down** when you are done so you are not billed: `terraform destroy`.

### Rough cost (ap-south-1, 24×7)

| Resource | ≈ per month |
|---|---|
| ALB | $18 |
| 2 × Fargate tasks (0.5 vCPU, 1 GB) | $36 |
| Public IPv4 addresses, CloudWatch, ECR | $15 |

Run it for a demo, then `terraform destroy`; a few hours costs under $1.

## Design decisions

- **Why Fargate and not EC2 or EKS?** One stateless service doesn't need cluster nodes to patch or a Kubernetes control plane to pay for. Fargate gives per-task isolation and pay-per-second billing.
- **Why public subnets for tasks?** To avoid NAT Gateway cost in a demo. Tasks get a public IP but their security group accepts traffic only from the ALB. In production I'd put tasks in private subnets with a NAT Gateway or VPC endpoints for ECR, S3 and CloudWatch Logs.
- **Why `ignore_changes` on the task definition?** Terraform owns the infrastructure and CI owns which image is running. Without it, the next `terraform apply` would roll the service back to the bootstrap image.
- **Why immutable tags?** A tag such as `3f9c2a1` should always mean the same bytes, so rollbacks and audits are reliable.

## Next steps

- HTTPS listener with an ACM certificate and Route 53 record
- Postgres on RDS through Spring Data JPA, password in Secrets Manager
- Blue/green deploys with CodeDeploy
