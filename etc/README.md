# etc

Non-code configuration and operational scripts for the services in `code/`. Each service's
`Dockerfile` stays inside its own module (`code/<service>/Dockerfile`) since it's part of that
module's build; everything here is orchestration/deployment concerns that sit outside the build.

```
etc/
  local/                       # spin up all services + infra for local development
    docker-compose.yml
    .env.local.example
    start.sh
  ci-cd/
    scripts/                   # build.sh / test.sh / deploy.sh, invoked by pipeline definitions
  kubernetes-config/
    base/<service>/            # shared k8s manifests (Deployment, Service, ...)
  cloud/
    dev/<service>/             # kustomize overlay on top of kubernetes-config/base
    uat/<service>/
    prod/<service>/
```

## local

`etc/local/start.sh` copies `.env.local.example` to `.env` on first run, then runs
`docker compose up -d --build`. Flyway migrations run automatically on Spring Boot startup, so
there's no separate migrate step.

## ci-cd

Pipeline *trigger* files must live wherever your CI provider expects them (e.g. GitHub Actions
requires `.github/workflows/*.yml` at the repo root — it will not read anything under `etc/`).
`etc/ci-cd/scripts/` holds the actual build/test/deploy logic so the workflow file itself stays a
thin list of steps that call into these scripts.

## kubernetes-config + cloud

`kubernetes-config/base/<service>` holds the manifests shared by every environment. Each
`cloud/<env>/<service>/kustomization.yaml` references that base and layers a `replica-patch.yaml`
plus a generated `microservice-config` ConfigMap for env-specific values (e.g.
`SPRING_PROFILES_ACTIVE`). Deploy with:

```
kubectl apply -k etc/cloud/dev/microservice
```

or via `etc/ci-cd/scripts/deploy.sh dev microservice`.

`microservice-secrets` (referenced by the base Deployment) is intentionally **not** generated
here — create it out-of-band per cluster/environment (Vault, sealed-secrets, CI secret injection,
etc.) rather than committing real credentials.

## Adding a new service

1. Add `code/<service>/Dockerfile`.
2. Add its build + env vars to `etc/local/docker-compose.yml`.
3. Add `etc/kubernetes-config/base/<service>/` manifests.
4. Add a `cloud/<env>/<service>/` overlay per environment.
