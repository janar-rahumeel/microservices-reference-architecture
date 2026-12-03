# Feature Flag Strategy: Third-Party Platforms vs. a Tailored Solution

## 1. Context

Feature flags are commonly provided by third-party platforms, usually integrated through
[OpenFeature](https://openfeature.dev/), a CNCF vendor-neutral API with providers such as flagd, Unleash, Flagsmith,
GrowthBook, LaunchDarkly, ConfigCat, Split and AWS AppConfig. OpenFeature reduces lock-in in code, but the management
UI, user and permission model, audit trail, storage, pricing and roadmap still belong to the chosen backend.

MRA instead extends the open source [Togglz](https://www.togglz.org/) library into a client–server ecosystem built on
the platform's existing Spring Boot foundation:

* **Feature service**: the single source of truth, storing flags in PostgreSQL and providing the Togglz console and an
  internal API
* **Togglz clients**: every service registers its flag enum at startup and keeps a local, read-only copy of the
  states in sync, falling back to the last known states or the defaults when the server is unavailable. Flags are
  evaluated locally, with no network call

In the AI era, building and maintaining such a well-bounded, tailored solution costs less than ever, while a
subscription's costs and constraints remain outside the organization's control.

## 2. What You Get When Building on the Existing Ecosystem

* **No subscriptions or limits**: fully open source, with no per-seat, per-service or per-evaluation fees
* **Existing security model**: login through any OAuth2 / OpenID Connect provider (Keycloak locally), with roles and
  permissions pulled from the core service, so the organization's own authorization model is reused
* **Existing auditing**: changes record who made them and when, and a full history can be added with `@Audited`
* **Same observability as every service**: ECS logging, standard health endpoints, Prometheus metrics and
  OpenTelemetry tracing (see [Enterprise Observability Standard](enterprise-observability-standard.md))
* **Same security and deployment**: the same TLS, internal API security, image build and pipeline
* **Implementation freedom**: run it as a dedicated service, merge it into the gateway or any other service, or extend
  it with approvals, scheduled rollouts or anything else the organization needs
* **Known maintenance and CVE handling**: built on the actively maintained Spring ecosystem, with a predictable
  release cadence and fast security fixes, patched together with every other service through the
  [framework upgrade strategy](framework-upgrade-strategy.md)
* **Minimal lock-in**: only widely used open source libraries; Togglz is small and could be forked or replaced, and an
  OpenFeature provider can be added on top later if needed

## 3. What You Lose With Third-Party Software

* **Cost control**: recurring fees that grow with seats, services, environments or users
* **One authorization model**: a separate user and role model that must be kept in sync with the organization's own
* **Consistent operations**: logs, metrics, traces, health checks and deployment follow the vendor's conventions
* **Data and availability control**: flag data may leave the organization, and the vendor becomes a runtime
  dependency
* **Flexibility**: customization only within the vendor's configuration, webhooks or plugins
* **Certainty about the future**: products get acquired, repriced or discontinued, and open source projects lose
  maintainers or change licence; migrating flag checks out of a codebase is expensive
* **Control over maintenance and CVEs**: update pace, version support and security fixes follow the vendor's
  schedule, and a self-hosted product is one more thing to track and patch

## 4. When Third-Party Still Makes Sense

A dedicated platform may be worth it for advanced A/B testing and analytics, self-service for many non-technical
users, flags across many languages and client types, or an organization with no capacity to own any infrastructure.
In those cases, use OpenFeature so the provider can be replaced later.

## 5. Summary

| Aspect                    | Third-party platform                     | MRA tailored solution                         |
|---------------------------|------------------------------------------|-----------------------------------------------|
| Cost                      | Recurring, usage-based                   | None, fully open source                       |
| Identity and RBAC         | Vendor's own model                       | Existing OAuth2 provider and core-service roles |
| Observability             | Vendor's conventions                     | ECS, health, Prometheus, OTel like every service |
| Extensibility and topology | Within vendor's limits                  | Unlimited, can be merged into any service     |
| Longevity                 | Depends on vendor's future               | Depends on Spring and the team's own code     |
| CVE patching              | Vendor's schedule, separate product      | Spring ecosystem, patched with every service  |
| Lock-in                   | Platform-level, even with OpenFeature    | Minimal                                       |
