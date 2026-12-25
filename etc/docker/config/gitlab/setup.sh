#!/bin/sh

set -eu

GITLAB_URL="http://gitlab:8080/api/v4"

GROUP_PATH="demo"
PROJECT_PATH="gs-microservices-reference-architecture"

gitlab() {
    curl -fsS -H "PRIVATE-TOKEN: ${GITLAB_SETUP_TOKEN}" "$@"
}

json_id() {
    grep -o '"id":[0-9]*' | head -n 1 | cut -d ':' -f 2
}

echo "Waiting for GitLab API ..."

attempt=0
until gitlab "${GITLAB_URL}/user" >/dev/null 2>&1; do
    attempt=$((attempt + 1))
    if [ "${attempt}" -ge 60 ]; then
        echo "GitLab API did not accept the setup token"
        exit 1
    fi
    sleep 5
done

echo "Disabling sign-up and Auto DevOps ..."

gitlab -X PUT "${GITLAB_URL}/application/settings" \
    -d "signup_enabled=false" \
    -d "auto_devops_enabled=false" \
    -d "max_artifacts_size=1024" >/dev/null

echo "Renaming root user to mra ..."

ROOT_USER_ID=$(gitlab "${GITLAB_URL}/users?username=root" | json_id)

if [ -n "${ROOT_USER_ID}" ]; then
    gitlab -X PUT "${GITLAB_URL}/users/${ROOT_USER_ID}" -d "username=mra" >/dev/null
else
    echo "Root user already renamed"
fi

echo "Creating Demo group ..."

if GROUP_JSON=$(gitlab "${GITLAB_URL}/groups/${GROUP_PATH}" 2>/dev/null); then
    GROUP_ID=$(echo "${GROUP_JSON}" | json_id)
else
    GROUP_ID=$(gitlab -X POST "${GITLAB_URL}/groups" \
        -d "name=Demo" \
        -d "path=${GROUP_PATH}" \
        -d "visibility=private" | json_id)
fi

echo "Creating MRA project ..."

if PROJECT_JSON=$(gitlab "${GITLAB_URL}/projects/${GROUP_PATH}%2F${PROJECT_PATH}" 2>/dev/null); then
    PROJECT_ID=$(echo "${PROJECT_JSON}" | json_id)
else
    PROJECT_ID=$(gitlab -X POST "${GITLAB_URL}/projects" \
        -d "name=${PROJECT_PATH}" \
        -d "path=${PROJECT_PATH}" \
        -d "namespace_id=${GROUP_ID}" \
        -d "visibility=private" | json_id)
fi

echo "Requiring a successful pipeline to merge ..."

gitlab -X PUT "${GITLAB_URL}/projects/${PROJECT_ID}" \
    -d "only_allow_merge_if_pipeline_succeeds=true" \
    -d "allow_merge_on_skipped_pipeline=false" >/dev/null

echo "Setting Harbor robot CI variables ..."

project_variable() {
    if ! gitlab -X PUT "${GITLAB_URL}/projects/${PROJECT_ID}/variables/$1" --data-urlencode "value=$2" -d "masked=$3" -d "protected=${4:-false}" >/dev/null 2>&1; then
        gitlab -X POST "${GITLAB_URL}/projects/${PROJECT_ID}/variables" -d "key=$1" --data-urlencode "value=$2" -d "masked=$3" -d "protected=${4:-false}" >/dev/null
    fi
}

project_variable HARBOR_SNAPSHOT_ROBOT_USERNAME "${HARBOR_SNAPSHOT_ROBOT_USERNAME}" false
project_variable HARBOR_SNAPSHOT_ROBOT_SECRET "${HARBOR_SNAPSHOT_ROBOT_SECRET}" true
project_variable HARBOR_RELEASE_ROBOT_USERNAME "${HARBOR_RELEASE_ROBOT_USERNAME}" false true
project_variable HARBOR_RELEASE_ROBOT_SECRET "${HARBOR_RELEASE_ROBOT_SECRET}" true true

echo "Protecting release tags ..."

if gitlab "${GITLAB_URL}/projects/${PROJECT_ID}/protected_tags/%2A.%2A.%2A" >/dev/null 2>&1; then
    echo "Release tags already protected"
else
    gitlab -X POST "${GITLAB_URL}/projects/${PROJECT_ID}/protected_tags" \
        -d "name=*.*.*" \
        -d "create_access_level=30" >/dev/null
fi

echo "Creating release token ..."

if gitlab "${GITLAB_URL}/projects/${PROJECT_ID}/variables/RELEASE_TOKEN" >/dev/null 2>&1; then
    echo "Release token already exists"
else
    RELEASE_TOKEN=$(gitlab -X POST "${GITLAB_URL}/projects/${PROJECT_ID}/access_tokens" \
        -d "name=mra-release" \
        -d "scopes[]=api" \
        -d "access_level=30" \
        -d "expires_at=$(date -d "@$(($(date +%s) + 364 * 24 * 3600))" +%Y-%m-%d)" \
        | grep -o '"token":"[^"]*"' | cut -d '"' -f 4)

    if [ -z "${RELEASE_TOKEN}" ]; then
        echo "Release token was not created"
        exit 1
    fi

    project_variable RELEASE_TOKEN "${RELEASE_TOKEN}" true true
fi

echo "Creating MRA runner ..."

if [ -s "${GITLAB_RUNNER_TOKEN_PATH}" ]; then
    echo "MRA runner already exists"
else
    gitlab -X POST "${GITLAB_URL}/user/runners" \
        -d "runner_type=project_type" \
        -d "project_id=${PROJECT_ID}" \
        -d "description=MRA Runner 1" \
        -d "run_untagged=true" \
        | grep -o '"token":"[^"]*"' | cut -d '"' -f 4 > "${GITLAB_RUNNER_TOKEN_PATH}"

    if [ ! -s "${GITLAB_RUNNER_TOKEN_PATH}" ]; then
        echo "MRA runner token was not created"
        exit 1
    fi

    chmod 600 "${GITLAB_RUNNER_TOKEN_PATH}"
fi

echo "GitLab setup completed"
