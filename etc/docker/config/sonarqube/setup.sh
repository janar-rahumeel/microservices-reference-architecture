#!/bin/sh

set -eu

SONARQUBE_URL="http://sonarqube:8080"
GITLAB_URL="http://gitlab:8080/api/v4"
GITLAB_EXTERNAL_URL="https://gitlab.mra.local:8443/api/v4"

GITLAB_PROJECT_PATH="demo%2Fgs-microservices-reference-architecture"
PROJECTS="common:Common Library|token:Token Service (experimental)|feature:Feature Server|gateway:API Gateway|core:Core Services|worker:Worker Service|ui:User Interface"
ALM_SETTING="gitlab"
ANALYSIS_TOKEN_NAME="gitlab-ci"
ANALYSIS_SCHEDULE_NAME="SonarQube master analysis"

sonarqube() {
    curl -fsS -u "${SONARQUBE_ADMIN_LOGIN}:${SONARQUBE_ADMIN_PASSWORD}" "$@"
}

gitlab() {
    curl -fsS -H "PRIVATE-TOKEN: ${GITLAB_SETUP_TOKEN}" "$@"
}

json_value() {
    grep -o "\"$1\":\"[^\"]*\"" | head -n 1 | cut -d '"' -f 4
}

echo "Setting admin account ..."

if sonarqube "${SONARQUBE_URL}/api/authentication/validate" | grep -q '"valid":true'; then
    echo "Admin account already set"
else
    if ! curl -fsS -u "admin:${SONARQUBE_ADMIN_PASSWORD}" "${SONARQUBE_URL}/api/authentication/validate" | grep -q '"valid":true'; then
        curl -fsS -u "admin:admin" -X POST "${SONARQUBE_URL}/api/users/change_password" \
            -d "login=admin" \
            -d "previousPassword=admin" \
            --data-urlencode "password=${SONARQUBE_ADMIN_PASSWORD}" >/dev/null
    fi

    ADMIN_ID=$(curl -fsS -u "admin:${SONARQUBE_ADMIN_PASSWORD}" "${SONARQUBE_URL}/api/v2/users-management/users?q=admin" | tr "{" "\n" | grep '"login":"admin"' | json_value id)

    curl -fsS -u "admin:${SONARQUBE_ADMIN_PASSWORD}" -X PATCH "${SONARQUBE_URL}/api/v2/users-management/users/${ADMIN_ID}" \
        -H "Content-Type: application/merge-patch+json" \
        -d "{\"login\":\"${SONARQUBE_ADMIN_LOGIN}\"}" >/dev/null
fi

echo "Setting server base URL ..."

sonarqube -X POST "${SONARQUBE_URL}/api/settings/set" \
    -d "key=sonar.core.serverBaseURL" \
    --data-urlencode "value=${SONARQUBE_BASE_URL}" >/dev/null

GITLAB_PROJECT_ID=$(gitlab "${GITLAB_URL}/projects/${GITLAB_PROJECT_PATH}" | grep -o '"id":[0-9]*' | head -n 1 | cut -d ':' -f 2)

echo "Connecting GitLab for merge request decoration ..."

if sonarqube "${SONARQUBE_URL}/api/alm_settings/list_definitions" | grep -q "\"key\":\"${ALM_SETTING}\""; then
    echo "GitLab already connected"
else
    DECORATION_TOKEN=$(gitlab -X POST "${GITLAB_URL}/projects/${GITLAB_PROJECT_ID}/access_tokens" \
        -d "name=mra-sonarqube" \
        -d "scopes[]=api" \
        -d "access_level=30" \
        -d "expires_at=$(date -d "@$(($(date +%s) + 364 * 24 * 3600))" +%Y-%m-%d)" \
        | json_value token)

    if [ -z "${DECORATION_TOKEN}" ]; then
        echo "GitLab decoration token was not created"
        exit 1
    fi

    sonarqube -X POST "${SONARQUBE_URL}/api/alm_settings/create_gitlab" \
        -d "key=${ALM_SETTING}" \
        -d "url=${GITLAB_EXTERNAL_URL}" \
        --data-urlencode "personalAccessToken=${DECORATION_TOKEN}" >/dev/null
fi

echo "Creating module projects ..."

IFS="|"
for PROJECT in ${PROJECTS}; do
    PROJECT_KEY="mra-${PROJECT%%:*}"

    if sonarqube "${SONARQUBE_URL}/api/projects/search?projects=${PROJECT_KEY}" | grep -q "\"key\":\"${PROJECT_KEY}\""; then
        echo "Project ${PROJECT_KEY} already exists"
    else
        sonarqube -X POST "${SONARQUBE_URL}/api/projects/create" \
            -d "project=${PROJECT_KEY}" \
            --data-urlencode "name=${PROJECT#*:}" \
            -d "mainBranch=master" >/dev/null
    fi

    sonarqube -X POST "${SONARQUBE_URL}/api/alm_settings/set_gitlab_binding" \
        -d "almSetting=${ALM_SETTING}" \
        -d "project=${PROJECT_KEY}" \
        -d "repository=${GITLAB_PROJECT_ID}" \
        -d "monorepo=true" >/dev/null
done
unset IFS

echo "Creating analysis token for GitLab CI ..."

if sonarqube "${SONARQUBE_URL}/api/user_tokens/search" | grep -q "\"name\":\"${ANALYSIS_TOKEN_NAME}\"" \
    && gitlab "${GITLAB_URL}/projects/${GITLAB_PROJECT_ID}/variables/SONAR_TOKEN" >/dev/null 2>&1; then
    echo "Analysis token already exists"
else
    sonarqube -X POST "${SONARQUBE_URL}/api/user_tokens/revoke" -d "name=${ANALYSIS_TOKEN_NAME}" >/dev/null 2>&1 || true

    ANALYSIS_TOKEN=$(sonarqube -X POST "${SONARQUBE_URL}/api/user_tokens/generate" \
        -d "name=${ANALYSIS_TOKEN_NAME}" \
        -d "type=GLOBAL_ANALYSIS_TOKEN" \
        | json_value token)

    if [ -z "${ANALYSIS_TOKEN}" ]; then
        echo "Analysis token was not created"
        exit 1
    fi

    if ! gitlab -X PUT "${GITLAB_URL}/projects/${GITLAB_PROJECT_ID}/variables/SONAR_TOKEN" \
        --data-urlencode "value=${ANALYSIS_TOKEN}" \
        -d "masked=true" \
        -d "protected=false" >/dev/null 2>&1; then
        gitlab -X POST "${GITLAB_URL}/projects/${GITLAB_PROJECT_ID}/variables" \
            -d "key=SONAR_TOKEN" \
            --data-urlencode "value=${ANALYSIS_TOKEN}" \
            -d "masked=true" \
            -d "protected=false" >/dev/null
    fi
fi

echo "Scheduling nightly master analysis ..."

ANALYSIS_SCHEDULE_ID=$(gitlab "${GITLAB_URL}/projects/${GITLAB_PROJECT_ID}/pipeline_schedules" | tr "{" "\n" \
    | grep "\"description\":\"${ANALYSIS_SCHEDULE_NAME}\"" | grep -o '"id":[0-9]*' | cut -d ':' -f 2 || true)

if [ -n "${ANALYSIS_SCHEDULE_ID}" ]; then
    gitlab -X PUT "${GITLAB_URL}/projects/${GITLAB_PROJECT_ID}/pipeline_schedules/${ANALYSIS_SCHEDULE_ID}" \
        --data-urlencode "cron=0 0 * * *" \
        -d "cron_timezone=Europe/Tallinn" >/dev/null
else
    gitlab -X POST "${GITLAB_URL}/projects/${GITLAB_PROJECT_ID}/pipeline_schedules" \
        --data-urlencode "description=${ANALYSIS_SCHEDULE_NAME}" \
        -d "ref=refs/heads/master" \
        --data-urlencode "cron=0 0 * * *" \
        -d "cron_timezone=Europe/Tallinn" >/dev/null
fi

echo "SonarQube setup completed"
