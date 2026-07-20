# Deployment & CI/CD

This template ships the *building blocks* for a Kubernetes deployment across `dev` / `uat` /
`prod`, plus provider-agnostic scripts a CI pipeline can call into. `.github/workflows/ci.yml`
wires those scripts into an actual GitHub Actions pipeline (lint → build → test → deploy-dev on
`main`); `uat`/`prod` promotion is intentionally not automated yet — see [§6](#6-promoting-a-change-through-environments-dev--uat--prod).

## 1. How `etc/` is organized

`etc/` deliberately separates three concerns that are easy to tangle together:

| Concern | Lives where | Status in this repo |
|---|---|---|
| **What CI actually triggers on** — the provider-specific file that says "on push, run this" | Repo root, wherever the provider demands it (e.g. GitHub Actions: `.github/workflows/*.yml`) | **Absent.** Nothing under `.github/` exists yet. |
| **The logic those triggers call** — build/test/deploy steps, written provider-agnostically | `etc/ci-cd/scripts/` | Present: `build.sh`, `test.sh`, `deploy.sh` |
| **What gets deployed** — the Kubernetes manifests and per-environment config | `etc/kubernetes-config/base/<service>/` (shared) + `etc/cloud/<env>/<service>/` (overlay) | Present, for the `microservice` demo service |

The key rule from `etc/README.md`: **pipeline trigger files must live wherever your CI provider
expects them, never under `etc/`.** GitHub Actions will only read workflows from
`.github/workflows/` at the repo root — it will not look inside `etc/ci-cd/`. `etc/ci-cd/scripts/`
exists so that once you do add a real workflow file, it can stay a thin list of steps ("run
build.sh, then test.sh, then deploy.sh") instead of embedding Gradle/kubectl logic directly in
YAML that's specific to one CI vendor.

```
etc/
  local/                       # docker-compose based local dev environment
  ci-cd/
    scripts/                   # build.sh / test.sh / deploy.sh — invoked BY pipeline definitions,
                                # not a pipeline definition itself
  kubernetes-config/
    base/<service>/            # shared k8s manifests (Deployment, Service, ...)
  cloud/
    dev/<service>/              # kustomize overlay on top of kubernetes-config/base
    uat/<service>/
    prod/<service>/
```

## 2. CI/CD scripts

Four scripts live in `etc/ci-cd/scripts/`, each a small `set -euo pipefail` wrapper:

**`lint.sh`** — runs static analysis (ktlint + detekt) across every module, as its own step ahead
of compilation so style/quality failures are reported before a build is even attempted:

```bash
#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../code"

./gradlew ktlintCheck detekt
```

**`build.sh`** — compiles without running tests. `-x check` is deliberate: `check` (which pulls in
`ktlintCheck`/`detekt`) is `lint.sh`'s job, not `build.sh`'s — running it here too would just
re-execute the same tasks a second time:

```bash
#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../code"

./gradlew build -x test -x check
```

**`test.sh`** — runs the test suite:

```bash
#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/../../../code"

./gradlew test
```

**`deploy.sh`** — applies the Kustomize overlay for an environment/service:

```bash
#!/usr/bin/env bash
set -euo pipefail

env="${1:?usage: deploy.sh <dev|uat|prod>}"
service="${2:-microservice}"

cd "$(dirname "$0")/../.."
kubectl apply -k "cloud/${env}/${service}"
```

`deploy.sh` enforces its own usage — it errors out immediately if you don't pass an environment
(`dev`, `uat`, or `prod`) as the first argument. The service name is optional and defaults to
`microservice`, so `deploy.sh dev` and `deploy.sh dev microservice` do the same thing; once you add
a second service you'd call `deploy.sh dev payments-service`.

All three assume they're invoked from their own location inside the repo (they `cd` relative to
`$0`), so they work the same whether a human runs them locally or a CI runner checks out the repo
and executes them from the workspace root.

### Wiring these into GitHub Actions

`.github/workflows/ci.yml` (repo root, not under `etc/`) runs on push to `main` and on pull
requests. It's a thin list of steps calling into `etc/ci-cd/scripts/`, per the separation-of-concerns
rule above — no Gradle/kubectl logic embedded directly in the YAML:

```yaml
# .github/workflows/ci.yml
name: CI

on:
  push:
    branches: [main]
  pull_request:

jobs:
  build-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: "21"
          distribution: temurin
          cache: gradle
      - name: Lint (ktlint + detekt)
        run: etc/ci-cd/scripts/lint.sh
      - name: Build
        run: etc/ci-cd/scripts/build.sh
      - name: Test
        run: etc/ci-cd/scripts/test.sh

  deploy-dev:
    needs: build-test
    if: github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    environment: dev
    steps:
      - uses: actions/checkout@v4
      # ... configure kubectl credentials for the dev cluster here (e.g. via a
      # cloud-provider auth action, or by writing a kubeconfig from a secret) ...
      - name: Deploy to dev
        run: etc/ci-cd/scripts/deploy.sh dev microservice
```

A few honest caveats:

- **`deploy-dev`'s kubectl cluster authentication is still a `TODO` stub** — that's cluster/cloud
  specific (OIDC federation, a service-account kubeconfig secret, etc.) and out of scope for a
  template; you must wire it up for wherever your clusters actually live before this job can
  deploy anything for real.
- **`uat`/`prod` promotion is not wired up at all yet** — no additional job, no
  `workflow_dispatch`, no environment-approval gate. Promoting to `uat`/`prod` would call
  `deploy.sh uat microservice` / `deploy.sh prod microservice` from a separate, explicitly
  triggered job — see [§6](#6-promoting-a-change-through-environments-dev--uat--prod) below. This
  is deliberately not automatic: don't wire automatic prod deploys without an explicit decision to
  do so.

## 3. Kubernetes base manifests

`etc/kubernetes-config/base/microservice/` holds the manifests shared by every environment:
`deployment.yaml`, `service.yaml`, and a `kustomization.yaml` that lists them as resources. There
is currently no Ingress, HorizontalPodAutoscaler, or NetworkPolicy — just Deployment + Service.

**`deployment.yaml`**:

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: microservice
  labels:
    app: microservice
spec:
  replicas: 1
  selector:
    matchLabels:
      app: microservice
  template:
    metadata:
      labels:
        app: microservice
    spec:
      containers:
        - name: microservice
          image: microservice:latest
          ports:
            - containerPort: 8080
          envFrom:
            - configMapRef:
                name: microservice-config
            - secretRef:
                name: microservice-secrets
          readinessProbe:
            httpGet:
              path: /actuator/health/readiness
              port: 8080
          livenessProbe:
            httpGet:
              path: /actuator/health/liveness
              port: 8080
```

**`service.yaml`**:

```yaml
apiVersion: v1
kind: Service
metadata:
  name: microservice
spec:
  selector:
    app: microservice
  ports:
    - port: 8080
      targetPort: 8080
```

**`kustomization.yaml`**:

```yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
resources:
  - deployment.yaml
  - service.yaml
```

Notes on what's actually wired here:

- **Image tag is a static placeholder** (`microservice:latest`) in the base. A real pipeline would
  patch this per-build (e.g. with `kustomize edit set image` or an `images:` block in an overlay)
  to pin an actual built/pushed tag — this template doesn't do that patching for you.
- **Probes are live, not decorative.** The readiness/liveness probes hit Spring Boot Actuator's
  Kubernetes-aware health groups, `/actuator/health/readiness` and `/actuator/health/liveness`.
  Those endpoints only exist because
  `code/microservice/src/main/resources/application.yml` sets:

  ```yaml
  management:
    endpoint:
      health:
        probes:
          enabled: true
        show-details: when-authorized
    endpoints:
      web:
        exposure:
          include: health, info, metrics
  ```

  If you ever flip `management.endpoint.health.probes.enabled` to `false` (or exclude `health`
  from `endpoints.web.exposure.include`) in the app config, these probe paths stop resolving and
  the Deployment will fail to ever report Ready.
- **`microservice-secrets` is not generated anywhere in this repo — by design.** The Deployment
  references it via `envFrom.secretRef`, but no `kustomization.yaml`, `secretGenerator`, or sealed
  secret manifest creates it. You must provision it out-of-band, per cluster, however your org
  manages secrets (Vault injector, sealed-secrets/external-secrets operator, or the CI pipeline
  injecting it right before deploy). Never commit real credentials into `etc/`. A minimal manual
  example for a dev cluster:

  ```bash
  kubectl create secret generic microservice-secrets \
    --namespace microservice-dev \
    --from-literal=SPRING_DATASOURCE_PASSWORD=<real-password> \
    --from-literal=SOME_OTHER_CREDENTIAL=<real-value>
  ```

  Run the equivalent (with real, environment-specific values) against `microservice-uat` and
  `microservice-prod` too, before the first deploy to each — the Deployment's pods will not become
  Ready without it, since `secretRef: microservice-secrets` is mandatory `envFrom`.

## 4. Environment overlays (dev / uat / prod)

Each environment overlay under `etc/cloud/<env>/microservice/` references the shared base via
Kustomize and layers exactly two things on top: a namespace + generated ConfigMap, and a
replica-count patch.

**`etc/cloud/dev/microservice/kustomization.yaml`** (uat/prod are identical apart from the
namespace and `SPRING_PROFILES_ACTIVE` value):

```yaml
apiVersion: kustomize.config.k8s.io/v1beta1
kind: Kustomization
namespace: microservice-dev
resources:
  - ../../../kubernetes-config/base/microservice
patches:
  - path: replica-patch.yaml
configMapGenerator:
  - name: microservice-config
    literals:
      - SPRING_PROFILES_ACTIVE=dev
      # Real IdP's JWKS endpoint for this environment - required (common.security.verification-mode
      # defaults to jwks). No default value here since it's genuinely environment-specific.
      # - COMMON_SECURITY_JWK_SET_URI=https://your-idp.example.com/.well-known/jwks.json
# microservice-secrets is created out-of-band (Vault/sealed-secrets/CI), not committed here.
```

**`etc/cloud/dev/microservice/replica-patch.yaml`**:

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: microservice
spec:
  replicas: 1
```

What actually differs per environment, verified against the three overlays:

| | `dev` | `uat` | `prod` |
|---|---|---|---|
| Namespace | `microservice-dev` | `microservice-uat` | `microservice-prod` |
| Replicas (`replica-patch.yaml`) | 1 | 2 | 3 |
| `SPRING_PROFILES_ACTIVE` | `dev` | `uat` | `prod` |
| `COMMON_SECURITY_JWK_SET_URI` | commented placeholder | commented placeholder | commented placeholder |

The `COMMON_SECURITY_JWK_SET_URI` line is commented out in **every** environment's
`kustomization.yaml` on purpose — there's no sensible default, since it's the real identity
provider's JWKS endpoint for that environment (`common.security.verification-mode` defaults to
`jwks` in `application.yml`, so this value is required, not optional, before the service can
verify bearer tokens). Whoever stands up an environment needs to uncomment it and fill in the real
URL — otherwise token verification will fail at runtime even though the pod itself starts and
passes health checks fine (health probes don't exercise the security path).

### Deploying

Two equivalent ways to apply an overlay, both already functional:

```bash
# Directly via kubectl + kustomize
kubectl apply -k etc/cloud/dev/microservice

# Or via the wrapper script (defaults service to "microservice" if omitted)
etc/ci-cd/scripts/deploy.sh dev microservice
```

Swap `dev` for `uat` or `prod` to target those overlays/namespaces. Remember: this only applies
manifests — it assumes `microservice-secrets` already exists in the target namespace (see §3) and
that your `kubectl` context/kubeconfig is already pointed at the right cluster.

## 5. Adding a brand-new service to this topology

The demo `microservice` is a template to copy, not a special case the tooling hardcodes (aside
from `deploy.sh`'s default argument). `etc/README.md` gives a four-step checklist; here's what
each step concretely means, using `microservice`'s files as the pattern to replicate. Suppose
you're adding a new service called `payments-service`.

**Step 1 — `code/payments-service/Dockerfile`**

Every service's Dockerfile lives inside its own module under `code/`, not under `etc/`, because
it's part of that module's build (mirrors `code/microservice/Dockerfile`). Base it on however
`microservice`'s Dockerfile builds/packages the Spring Boot jar; adjust the module path and jar
name for `payments-service`.

**Step 2 — add it to `etc/local/docker-compose.yml`**

`microservice`'s compose entry is:

```yaml
microservice:
  build:
    context: ../../code/microservice
  depends_on:
    - postgres
    - mock-oauth2-server
  ports:
    - "8080:8080"
  environment:
    SPRING_PROFILES_ACTIVE: local
    SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/microservice
    SPRING_DATASOURCE_USERNAME: microservice
    SPRING_DATASOURCE_PASSWORD: microservice
    COMMON_SECURITY_JWK_SET_URI: http://mock-oauth2-server:8090/default/jwks
```

Add an analogous `payments-service:` entry: point `build.context` at
`../../code/payments-service`, pick a host port that doesn't collide with `8080` (e.g.
`"8081:8080"` if the container still listens on 8080 internally), and set its own
`SPRING_DATASOURCE_URL`/credentials (a new database/schema, or share `postgres` if that fits your
design) plus `COMMON_SECURITY_JWK_SET_URI` pointing at the same local mock IdP if it also verifies
JWTs.

**Step 3 — `etc/kubernetes-config/base/payments-service/` manifests**

Copy the three files from `etc/kubernetes-config/base/microservice/` and rename everything from
`microservice` to `payments-service`:

- `deployment.yaml` — same shape, but `metadata.name`, `spec.selector.matchLabels.app`,
  `template.metadata.labels.app`, `containers[0].name`, and `image` all become
  `payments-service`(`:latest`). Keep the `envFrom` pattern
  (`payments-service-config` ConfigMap + `payments-service-secrets` Secret) and the two Actuator
  probe paths — they work the same as long as the new service also has
  `management.endpoint.health.probes.enabled: true` in its `application.yml` (this comes from
  Spring Boot Actuator, so any service built on this template's `common-library` conventions gets
  it for free if configured the same way).
- `service.yaml` — same shape, selector/name become `payments-service`.
- `kustomization.yaml` — unchanged in shape, just lives in the new directory listing the same two
  files.

**Step 4 — a `cloud/<env>/payments-service/` overlay per environment**

For each of `dev`, `uat`, `prod`, create `etc/cloud/<env>/payments-service/` with:

- `kustomization.yaml` — copy from the matching `etc/cloud/<env>/microservice/kustomization.yaml`,
  change `namespace` to `payments-service-<env>`, change the `resources` path to
  `../../../kubernetes-config/base/payments-service`, and change the `configMapGenerator` name to
  `payments-service-config` with whatever env vars this service actually needs (at minimum
  `SPRING_PROFILES_ACTIVE=<env>`, plus its own JWKS URI placeholder if it verifies tokens itself).
- `replica-patch.yaml` — copy from the matching environment's file, change `metadata.name` to
  `payments-service`. Reuse the same replica counts (1/2/3) unless this service has different
  scaling needs.

After that, `payments-service-secrets` still needs to be created out-of-band per cluster/namespace
exactly as described in §3, and:

```bash
kubectl apply -k etc/cloud/dev/payments-service
# or
etc/ci-cd/scripts/deploy.sh dev payments-service
```

`deploy.sh` needs no changes — its second argument already accepts any service name, it only
defaults to `microservice` when omitted.

If you add a CI workflow per §2, remember to extend it too: build/test steps are usually shared
across the whole Gradle multi-module build already, but the deploy job(s) need an explicit call to
`deploy.sh <env> payments-service` alongside the existing `microservice` deploy call (or a matrix
across services), since nothing auto-discovers new services under `cloud/`.

## 6. Promoting a change through environments (dev → uat → prod)

The mental model this layout is built for is **build once, deploy the same artifact everywhere,
vary only configuration**:

1. **Build once.** `build.sh` produces one build output (and, in a real pipeline, you'd build and
   push exactly one container image per commit/tag — this template's base `image:
   microservice:latest` is a placeholder for wherever your pipeline publishes that image).
2. **Test it once**, against that same build (`test.sh`), before anything is deployed anywhere.
3. **Deploy the identical image to `dev`** via `kubectl apply -k etc/cloud/dev/microservice` (or
   `deploy.sh dev microservice`). Only the overlay's `microservice-config` ConfigMap
   (`SPRING_PROFILES_ACTIVE=dev`, dev's JWKS URI) and namespace differ — the code inside the image
   is untouched.
4. **Verify in `dev`**, then promote the *same* image to `uat` by applying
   `etc/cloud/uat/microservice` — again, no rebuild, just a different overlay
   (`SPRING_PROFILES_ACTIVE=uat`, 2 replicas instead of 1, uat's own JWKS URI and secrets).
5. **Promote to `prod`** the same way via `etc/cloud/prod/microservice`
   (`SPRING_PROFILES_ACTIVE=prod`, 3 replicas, prod's own JWKS URI and secrets).

Nothing in the base Deployment/Service changes between environments — the entire "what does dev
vs. uat vs. prod look like" question is answered purely by the three overlay directories, which is
exactly what Kustomize overlays are for. What this template does *not* currently give you is the
mechanism that ties "one built image" to "which tag gets deployed where" (there's no CI-driven
image tagging/promotion gate yet, no approval step between environments, and no rollback tooling
beyond `kubectl` itself) — those are the pieces you'll add on top of `etc/ci-cd/scripts/` once you
write the actual workflow file from §2.
