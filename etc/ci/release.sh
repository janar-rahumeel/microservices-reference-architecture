#!/bin/sh

set -eu

PROJECT_URL="${GITLAB_API_URL}/projects/${CI_PROJECT_ID}"
REQUESTED_COMMIT="${RELEASE_COMMIT:-${CI_COMMIT_SHA}}"

gitlab() {
    curl -fsS -H "PRIVATE-TOKEN: ${RELEASE_TOKEN}" "$@"
}

json_values() {
    grep -o "\"$1\":\"[^\"]*\"" | cut -d '"' -f 4
}

fail() {
    echo "$1"
    exit 1
}

stop_release() {
    if [ "${CI_PIPELINE_SOURCE}" = "push" ]; then
        echo "Nothing to release, $1"
        exit 0
    fi
    fail "Commit ${COMMIT_SHA} cannot be released, $1"
}

commit_sha() {
    commit_json=$(gitlab "${PROJECT_URL}/repository/commits/$1") || return 1
    echo "${commit_json}" | json_values id | head -n 1
}

is_on_default_branch() {
    gitlab "${PROJECT_URL}/repository/commits/$1/refs?type=branch&per_page=100" \
        | grep -q "\"name\":\"${CI_DEFAULT_BRANCH}\""
}

latest_version_tag() {
    gitlab "${PROJECT_URL}/repository/tags?order_by=version&sort=desc&per_page=100" \
        | json_values name | grep -E '^v?[0-9]+\.[0-9]+\.[0-9]+$' | head -n 1 || true
}

merge_request_source_branch() {
    gitlab "${PROJECT_URL}/repository/commits/$1/merge_requests" | json_values source_branch | head -n 1
}

ticket_of() {
    echo "$1" | sed -nE 's#^[^/]+/(MRA-[0-9]+)(-.*)?$#\1#p'
}

version_bump() {
    if [ "${CI_PIPELINE_SOURCE}" != "push" ]; then
        echo "patch"
        return
    fi
    case "$1" in
        feature/*) echo "minor" ;;
        bugfix/* | hotfix/*) echo "patch" ;;
    esac
}

next_version() {
    version="$1"
    if [ -z "${version}" ]; then
        echo "1.0.0"
        return
    fi
    major="${version%%.*}"
    minor="${version#*.}"
    minor="${minor%%.*}"
    patch="${version##*.}"
    if [ "$2" = "minor" ]; then
        echo "${major}.$((minor + 1)).0"
    else
        echo "${major}.${minor}.$((patch + 1))"
    fi
}

is_semantic_version() {
    echo "$1" | grep -qE '^[0-9]+\.[0-9]+\.[0-9]+$'
}

is_released() {
    gitlab "${PROJECT_URL}/repository/tags/$1" >/dev/null 2>&1
}

create_release_tag() {
    gitlab -X POST "${PROJECT_URL}/repository/tags" \
        -d "tag_name=${VERSION}" \
        -d "ref=${COMMIT_SHA}" \
        --data-urlencode "message=Release ${VERSION} (${TICKET}): ${RELEASE_MODULES}" >/dev/null
}

COMMIT_SHA=$(commit_sha "${REQUESTED_COMMIT}") || fail "Commit ${REQUESTED_COMMIT} was not found"
is_on_default_branch "${COMMIT_SHA}" || fail "Commit ${COMMIT_SHA} is not on ${CI_DEFAULT_BRANCH}"

LATEST_TAG=$(latest_version_tag)
SOURCE_BRANCH=$(merge_request_source_branch "${COMMIT_SHA}")
TICKET=$(ticket_of "${SOURCE_BRANCH}")
[ -n "${TICKET}" ] || stop_release "${SOURCE_BRANCH:-a direct push} is not a <type>/MRA-<number> branch"

if [ -n "${RELEASE_VERSION:-}" ]; then
    VERSION="${RELEASE_VERSION#v}"
else
    BUMP=$(version_bump "${SOURCE_BRANCH}")
    [ -n "${BUMP}" ] || stop_release "${SOURCE_BRANCH} is not a feature, bugfix or hotfix branch"
    echo "Releasing ${BUMP} version for ${SOURCE_BRANCH}"
    VERSION=$(next_version "${LATEST_TAG#v}" "${BUMP}")
fi

is_semantic_version "${VERSION}" || fail "Version ${VERSION} is not a MAJOR.MINOR.PATCH version"
[ -n "${RELEASE_MODULES:-}" ] || stop_release "no module changed since ${LATEST_TAG}"
if is_released "${VERSION}"; then
    fail "Version ${VERSION} is already released"
fi

echo "Releasing ${VERSION} of ${RELEASE_MODULES} from ${COMMIT_SHA} ..."
create_release_tag
echo "Tag ${VERSION} created, its pipeline builds and publishes the release images"
