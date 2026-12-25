#!/bin/sh

set -eu

PROJECT_URL="${GITLAB_API_URL}/projects/${CI_PROJECT_ID}"

gitlab() {
    curl -fsS -H "PRIVATE-TOKEN: ${RELEASE_TOKEN}" "$@"
}

json_values() {
    grep -o "\"$1\":\"[^\"]*\"" | cut -d '"' -f 4
}

COMMIT_JSON=$(gitlab "${PROJECT_URL}/repository/commits/${RELEASE_COMMIT:-${CI_COMMIT_SHA}}") || {
    echo "Commit ${RELEASE_COMMIT} was not found"
    exit 1
}
COMMIT_SHA=$(echo "${COMMIT_JSON}" | json_values id | head -n 1)

if ! gitlab "${PROJECT_URL}/repository/commits/${COMMIT_SHA}/refs?type=branch&per_page=100" \
        | grep -q "\"name\":\"${CI_DEFAULT_BRANCH}\""; then
    echo "Commit ${COMMIT_SHA} is not on ${CI_DEFAULT_BRANCH}"
    exit 1
fi

LATEST_TAG=$(gitlab "${PROJECT_URL}/repository/tags?order_by=version&sort=desc&per_page=100" \
    | json_values name | grep -E '^v?[0-9]+\.[0-9]+\.[0-9]+$' | head -n 1 || true)
LATEST_VERSION="${LATEST_TAG#v}"

SOURCE_BRANCH=$(gitlab "${PROJECT_URL}/repository/commits/${COMMIT_SHA}/merge_requests" \
    | json_values source_branch | head -n 1)
TICKET=$(echo "${SOURCE_BRANCH}" | sed -nE 's#^[^/]+/(MRA-[0-9]+)(-.*)?$#\1#p')

if [ -z "${TICKET}" ]; then
    if [ "${CI_PIPELINE_SOURCE}" = "push" ]; then
        echo "Nothing to release, ${SOURCE_BRANCH:-a direct push} is not a <type>/MRA-<number> branch"
        exit 0
    fi
    echo "Commit ${COMMIT_SHA} cannot be released, ${SOURCE_BRANCH:-a direct push} is not a <type>/MRA-<number> branch"
    exit 1
fi

if [ -n "${RELEASE_VERSION:-}" ]; then
    VERSION="${RELEASE_VERSION#v}"
else
    BUMP="patch"

    if [ "${CI_PIPELINE_SOURCE}" = "push" ]; then
        case "${SOURCE_BRANCH}" in
            feature/*) BUMP="minor" ;;
            bugfix/* | hotfix/*) BUMP="patch" ;;
            *)
                echo "Nothing to release, ${SOURCE_BRANCH} is not a feature, bugfix or hotfix branch"
                exit 0
                ;;
        esac

        echo "Releasing ${BUMP} version for ${SOURCE_BRANCH}"
    fi

    if [ -z "${LATEST_VERSION}" ]; then
        VERSION="0.1.0"
    else
        MAJOR="${LATEST_VERSION%%.*}"
        MINOR="${LATEST_VERSION#*.}"
        MINOR="${MINOR%%.*}"
        PATCH="${LATEST_VERSION##*.}"

        if [ "${BUMP}" = "minor" ]; then
            VERSION="${MAJOR}.$((MINOR + 1)).0"
        else
            VERSION="${MAJOR}.${MINOR}.$((PATCH + 1))"
        fi
    fi
fi

if ! echo "${VERSION}" | grep -qE '^[0-9]+\.[0-9]+\.[0-9]+$'; then
    echo "Version ${VERSION} is not a MAJOR.MINOR.PATCH version"
    exit 1
fi

if gitlab "${PROJECT_URL}/repository/tags/${VERSION}" >/dev/null 2>&1; then
    echo "Version ${VERSION} is already released"
    exit 1
fi

echo "Releasing ${VERSION} from ${COMMIT_SHA} ..."

gitlab -X POST "${PROJECT_URL}/repository/tags" \
    -d "tag_name=${VERSION}" \
    -d "ref=${COMMIT_SHA}" \
    --data-urlencode "message=Release ${VERSION} (${TICKET})" >/dev/null

echo "Tag ${VERSION} created, its pipeline builds and publishes the release images"
