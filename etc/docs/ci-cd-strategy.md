# CI/CD Strategy for a Monorepo Microservice Architecture

## 1. Purpose

This document describes how the Microservices Reference Architecture (MRA) takes a change from a ticket to a running release, when all services, the shared libraries and the UI live in one repository.

A monorepo makes cross-cutting changes atomic and keeps dependencies consistent. The price is that a naive pipeline rebuilds, retests and redeploys everything on every change. The strategy keeps the monorepo benefits while every microservice still gets its own build, quality gate, image and release cadence.

The implementation lives in `etc/ci` and `.gitlab-ci.yml`; this document covers the process and the decisions behind it.

## 2. Principles

- **Build only what a change affects.** The impact of a change is derived from the module dependency graph, not from hand-maintained path rules.
- **Every module is a unit of delivery.** Each module has its own jobs, reports, quality gate, image and version history.
- **Only production changes are released.** A change to tests or tooling is verified, but never produces a new image.
- **Quality gates are enforced centrally.** SonarQube and Harbor decide whether code and images are acceptable, not pipeline scripts that a change could bypass.
- **Releases are reproducible.** Every deployed image is pinned by its digest, never by a moving tag.
- **Releases only move forward.** A faulty release is fixed by a new release, not rolled back.

## 3. Delivery Process

```
ticket ──> branch ──> merge request ──> merge to master ──> release ──> deploy
           feature/MRA-42  build, test,      new version      tag, images,   environment
           bugfix/MRA-43   analyse, package, for changed      manifest
           hotfix/MRA-44   scan, review      modules
```

1. **Branch.** Work starts from a ticket on a branch named `<type>/MRA-<number>`, where the type is `feature`, `bugfix` or `hotfix`.
2. **Merge request.** The pipeline builds, tests, analyses, packages and scans every module the change affects. The images are snapshots tagged with the ticket number and can be deployed to the local environment for manual testing.
3. **Review and merge.** The merge request can only be merged when the pipeline and every module's quality gate pass.
4. **Release.** Merging to master creates a new version if any deployable module changed. The release builds release images for the changed modules only, and records the complete system as a release manifest.
5. **Deploy.** A release is deployed from its manifest.

A nightly pipeline additionally builds and analyses every module on master, so that problems that do not come from a single change, such as newly published vulnerabilities, are found too.

## 4. Change Impact

The repository separates the two kinds of modules: the services and the UI under `apps` are released and deployed, the shared libraries under `libs` are never released on their own and reach production only inside the apps that use them.

### 4.1. Production and Verification Changes

Every module distinguishes two kinds of files:

| Kind | Examples | Effect of a change |
|---|---|---|
| **Production** | Source code, build descriptor, dependency lock files, the Dockerfile of the image | The module **and every module that depends on it** are rebuilt, verified and, on merge, released |
| **Verification** | Tests, test and formatting configuration | **Only that module** is rebuilt and verified, nothing is released |

Some changes reach further by design:

- A change to the shared build configuration affects **every module**
- A change to the shared Java Dockerfile affects **every Java service**, but not the shared libraries
- Documentation and local infrastructure configuration affect **nothing**

Nx's own affected command works per project, so any changed file of a module, a test included, would rebuild the module and everything that depends on it. The pipeline instead selects modules by their Nx inputs, the same ones Nx uses for caching.

### 4.2. Comparison Base

The impact is computed from the files changed since a base that depends on the situation:

| Situation | Compared with |
|---|---|
| Merge request | The point where the branch left master |
| First push of a new branch, manual run on a branch | The point where the branch left master |
| Later push to a branch | The previous push |
| Merge to master, release planning | The latest release |
| Release build | The previous release |
| Nightly run, first release | Nothing, every module is affected |

### 4.3. Pipeline Shape

The pipeline first plans and then runs a generated set of jobs, so an unaffected module has no jobs at all. A module job builds the module together with what it depends on, and reuses unchanged results from a build cache.

| Pipeline | Build and test | Code analysis | Package and scan | Deploy | Release |
|---|---|---|---|---|---|
| Merge request from a `feature`, `bugfix` or `hotfix` branch | affected | affected | affected | manual | – |
| Push to such a branch without a merge request | affected | affected | manual | manual | – |
| Other branches | affected | affected | – | – | – |
| Merge to master | affected | – | – | – | automatic |
| Nightly on master | every module | every module | – | – | – |
| Release | released modules | – | released modules | manual | manifest |

Master is not analysed on merge because the merge request analysis already covered the change; the nightly run keeps the master analysis current.

## 5. Quality Gates

| Gate | Where | Blocks |
|---|---|---|
| Tests and coverage | Module build | The pipeline, and so the merge |
| Code quality | SonarQube, one project per module, results posted on the merge request | The merge |
| Image vulnerabilities | Harbor scans every image on push | The pipeline when a High or Critical finding has a fix; pulls of such images from Harbor |

A vulnerability without an available fix is reported as a warning, so the team sees it without being blocked by something it cannot fix yet. A risk can be accepted for a limited time through the central allowlist in Harbor.

## 6. Versioning and Releases

### 6.1. One Version Line

The system has a single version line (`1.0.0`, `1.1.0`, `1.1.1`, ...). A release contains only the modules that changed since the previous release; the others keep their image. Each module therefore skips the versions in which it did not change.

This gives one system version to communicate and test, while the version of each module image still shows when that module really changed.

### 6.2. When a Release Happens

A merge to master is released when it comes from a `feature`, `bugfix` or `hotfix` branch and changed at least one module that is delivered as an image. Anything else ends with "nothing to release" and does not fail the pipeline.

| Branch type | Version change |
|---|---|
| `feature` | Minor, `1.1.0` → `1.2.0` |
| `bugfix`, `hotfix` | Patch, `1.1.0` → `1.1.1` |

The first release is `1.0.0`. A release can also be started manually for a chosen commit or version. The release records the ticket and the released modules, for example `Release 1.2.0 (MRA-42): core worker`.

### 6.3. Release Manifest

Every release publishes a manifest that lists the digest-pinned image of every deployable module, both the ones built in this release and the ones carried over from earlier releases:

| Module | Image in release 1.2.0 |
|---|---|
| core | `core:1.1.0@sha256:...` (unchanged since 1.1.0) |
| worker | `worker:1.2.0@sha256:...` (changed) |

The manifest describes the complete system on its own, so deploying a release never depends on knowing which earlier releases contained which module. It is attached to the release in GitLab.

### 6.4. Forward-Only Releases

Releases are never rolled back. Going back to an older version can be too expensive or impossible, for example after a database migration has changed the schema or the data. A fault in a release is fixed forward: a `hotfix` branch is merged and released as the next patch version, like a `bugfix`, only with the urgency of a production fault.

The manifests of older releases remain as a record of what was deployed, not as rollback targets.

## 7. Images and Environments

| | Snapshot | Release |
|---|---|---|
| Purpose | Testing a change before merge | Deployment |
| Built from | `feature`, `bugfix`, `hotfix` branches | Release tags |
| Tagged with | Ticket number, `MRA-42` | Version |
| Registry project and credentials | Snapshot project | Separate release project, credentials only available to release pipelines |

Deployment to the local environment uses Docker Compose and is for demonstration purposes only. A real environment would run on Kubernetes or another cluster platform, deployed through Helm or a GitOps tool such as Argo CD. The release manifest would be the input for that tool, with the same digest-pinned images and the same forward-only process.

## 8. Trade-offs and Limitations

| Decision or limitation | Consequence |
|---|---|
| Change impact is decided per file | A dependency lock file change rebuilds and releases the module even when only a development tool was updated |
| Single version line with skipped versions | Module image versions have gaps, the manifest is needed to know what a release contains |
| Master is analysed nightly, not on every merge | The master analysis can be up to a day behind |
| The Nx Maven integration is still experimental | Some Maven features need workarounds in the pipeline, for example the release version is written into the build descriptor before the release build |
| The local CI runner runs one job at a time | Module jobs run sequentially; the per-module split pays off with more runner capacity |

## 9. Alternatives Considered

- **Build everything on every change.** Simple and always consistent, but build time grows with every module and every service is redeployed for unrelated changes.
- **Path-based rules per job.** No extra tooling, but dependencies between modules have to be maintained by hand and break silently when a module gains a dependency.
- **Independent version per module.** Maximum autonomy, but there is no single system version to communicate or test, and a compatibility matrix would replace the release manifest.
- **New version for every module on every release.** Every module would have every version and no manifest would be needed, but the image versions would no longer show where a module changed.
- **Rollback to the previous release.** Fast for stateless changes, but unsafe once a release has migrated data; the forward-only process with hotfix releases works for every change.
- **Shared remote build cache.** Would share build results between runners and developers; not needed while a single local runner is used.
