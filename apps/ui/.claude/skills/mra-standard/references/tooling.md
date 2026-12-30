# Tooling

## Node

- There is no global Node.js. The UI uses the Node that `frontend-maven-plugin` installs into `apps/ui/target/node` (version from `node.version` in `apps/ui/pom.xml`). `mvn clean` removes it until the next Maven build

## Dependencies

- Every dependency in `package.json` uses a `~` range (patch updates only, never `^`); `.npmrc` has `save-prefix=~`
- Upgrade Angular with `ng update @angular/core@<major.minor> @angular/cli@<major.minor> @angular/cdk@<major.minor> @angular/material@<major.minor>` so migrations run, then set the new versions with `~`

## Testing

- Unit tests run on Vitest through the Angular `@angular/build:unit-test` builder (`ng test`, `make test`); `vitest.config.mts` only adds what `angular.json` can't express (coverage output under `target/vitest/coverage`)
- Test only behaviour that can break unnoticed (auth, error handling, form logic, HTTP contracts); skip glue code. Coverage counts every file under `src/app` and must stay at least 80% of lines (`coverageThresholds` in `angular.json`)
- Prefer component tests: they cover shared base classes, dialogs, directives and services through real use. Add a unit test only for code component tests can't reach: app-wide wiring from `app.config.ts` (interceptors, auth, guards) and branch-heavy logic (e.g. `ErrorService` error mapping)
- Structure every test body with `// given`, `// when`, `// then`, as the Java tests do: all three markers always present, an empty section stacked directly on the next marker, no assertions in `// given`
- Mock at the HTTP boundary with `HttpTestingController` and drive components through Angular Material harnesses or DOM events; don't widen member visibility for tests
- Maven runs the tests in the `test` phase; `-DskipTests` skips them

## Formatting

- Prettier (`.prettierrc.json`) formats everything under `apps/ui/`; run `make format` before committing
- Maven checks formatting after `npm install`; `-Dplugin.prettier.skip` skips the check

## Skills

- Angular skills come from `angular/skills`, installed with the `skills` CLI (`skills-lock.json`); update with `make skills-update`
- `mra-standard` is maintained in this repo by hand; the `skills` CLI doesn't manage it
