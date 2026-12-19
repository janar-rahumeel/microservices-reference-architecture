# Tooling

## Node

- There is no global Node.js. The UI uses the Node that `frontend-maven-plugin` installs into `ui/target/node` (version from `node.version` in `ui/pom.xml`). `mvn clean` removes it until the next Maven build

## Dependencies

- Every dependency in `package.json` uses a `~` range (patch updates only, never `^`); `.npmrc` has `save-prefix=~`
- Upgrade Angular with `ng update @angular/core@<major.minor> @angular/cli@<major.minor> @angular/cdk@<major.minor> @angular/material@<major.minor>` so migrations run, then set the new versions with `~`

## Skills

- Angular skills come from `angular/skills`, installed with the `skills` CLI (`skills-lock.json`); update with `make skills-update`
- `mra-standard` is maintained in this repo by hand; the `skills` CLI doesn't manage it
