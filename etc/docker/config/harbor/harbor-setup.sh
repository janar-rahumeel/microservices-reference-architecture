#!/bin/sh

set -eu

HARBOR_URL="http://harbor-core:8080/api/v2.0"

SNAPSHOT_PROJECT="mra-snapshot"
RELEASE_PROJECT="mra-release"
ROBOT_NAME="ci"
OIDC_USER_GROUP="harbor-users"
DEVELOPER_ROLE_ID=2
OIDC_GROUP_TYPE=3

harbor() {
    curl -fsS -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" -H "Content-Type: application/json" "$@"
}

ensure_project() {
    project_name=$1
    project_metadata=$2

    if harbor "${HARBOR_URL}/projects/${project_name}" >/dev/null 2>&1; then
        harbor -X PUT "${HARBOR_URL}/projects/${project_name}" -d '{ "metadata": '"${project_metadata}"' }'
        echo "${project_name} project already exists, scan policy updated"
    else
        harbor -X POST "${HARBOR_URL}/projects" -d '{
          "project_name": "'"${project_name}"'",
          "public": false,
          "metadata": '"${project_metadata}"'
        }'
        echo "${project_name} project created"
    fi
}

ensure_member() {
    project_name=$1

    if harbor "${HARBOR_URL}/projects/${project_name}/members?entityname=${OIDC_USER_GROUP}" \
            | grep -q '"entity_name":"'"${OIDC_USER_GROUP}"'"'; then
        echo "Harbor users group already is a ${project_name} member"
    else
        harbor -X POST "${HARBOR_URL}/projects/${project_name}/members" -d '{
          "role_id": '"${DEVELOPER_ROLE_ID}"',
          "member_group": {
            "group_name": "'"${OIDC_USER_GROUP}"'",
            "group_type": '"${OIDC_GROUP_TYPE}"'
          }
        }'
        echo "Harbor users group added to ${project_name}"
    fi
}

ensure_project_robot() {
    project_name=$1
    robot_secret=$2

    # the scan job reads the vulnerability reports of the pushed images
    robot_permissions='[
      {
        "kind": "project",
        "namespace": "'"${project_name}"'",
        "access": [
          { "resource": "repository", "action": "push" },
          { "resource": "repository", "action": "pull" },
          { "resource": "artifact", "action": "read" },
          { "resource": "artifact-addition", "action": "read" },
          { "resource": "scan", "action": "read" }
        ]
      }
    ]'

    project_id="$(harbor "${HARBOR_URL}/projects/${project_name}" | sed -n 's/.*"project_id":\([0-9]*\).*/\1/p')"
    robot_id="$(harbor "${HARBOR_URL}/robots?q=Level%3Dproject%2CProjectID%3D${project_id}&page_size=100" \
        | sed -n 's/.*"id":\([0-9]*\),"level":"project","name":"robot_'"${project_name}+${ROBOT_NAME}"'".*/\1/p')"

    if [ -n "${robot_id}" ]; then
        harbor -X PUT "${HARBOR_URL}/robots/${robot_id}" -d '{
          "id": '"${robot_id}"',
          "name": "robot_'"${project_name}+${ROBOT_NAME}"'",
          "description": "Pushes and pulls MRA application images",
          "level": "project",
          "duration": -1,
          "disable": false,
          "permissions": '"${robot_permissions}"'
        }'
        echo "robot_${project_name}+${ROBOT_NAME} already exists, permissions updated"
    else
        robot_id="$(harbor -X POST "${HARBOR_URL}/robots" -d '{
              "name": "'"${ROBOT_NAME}"'",
              "description": "Pushes and pulls MRA application images",
              "level": "project",
              "duration": -1,
              "permissions": '"${robot_permissions}"'
            }' \
            | sed -n 's/.*"id":\([0-9]*\).*/\1/p')"

        if [ -z "${robot_id}" ]; then
            echo "ERROR: robot_${project_name}+${ROBOT_NAME} id was not returned" >&2
            exit 1
        fi

        echo "robot_${project_name}+${ROBOT_NAME} created"
    fi

    harbor -X PATCH "${HARBOR_URL}/robots/${robot_id}" -d '{ "secret": "'"${robot_secret}"'" }' >/dev/null
}

retention_rule() {
    echo '{
      "disabled": false,
      "action": "retain",
      "template": "'"$1"'",
      "params": '"$2"',
      "scope_selectors": {
        "repository": [{ "kind": "doublestar", "decoration": "repoMatches", "pattern": "**" }]
      },
      "tag_selectors": [{ "kind": "doublestar", "decoration": "matches", "pattern": "'"$3"'" }]
    }'
}

ensure_retention() {
    project_name=$1
    retention_rules=$2

    project_id="$(harbor "${HARBOR_URL}/projects/${project_name}" | sed -n 's/.*"project_id":\([0-9]*\).*/\1/p')"
    retention_policy='{
      "algorithm": "or",
      "rules": ['"${retention_rules}"'],
      "trigger": { "kind": "Schedule", "settings": { "cron": "0 0 1 * * *" } },
      "scope": { "level": "project", "ref": '"${project_id}"' }
    }'
    retention_id="$(harbor "${HARBOR_URL}/projects/${project_name}/metadatas/retention_id" \
        | sed -n 's/.*"retention_id":"\([0-9]*\)".*/\1/p')"

    if [ -n "${retention_id}" ]; then
        harbor -X PUT "${HARBOR_URL}/retentions/${retention_id}" -d "${retention_policy}"
        echo "${project_name} retention policy updated"
    else
        harbor -X POST "${HARBOR_URL}/retentions" -d "${retention_policy}"
        echo "${project_name} retention policy created"
    fi
}

echo "Creating snapshot and release projects ..."

ensure_project "${SNAPSHOT_PROJECT}" '{ "auto_scan": "true", "auto_sbom_generation": "true", "prevent_vul": "false" }'
ensure_project "${RELEASE_PROJECT}" '{ "auto_scan": "true", "auto_sbom_generation": "true", "prevent_vul": "true", "severity": "high" }'

echo
echo "Creating CI robot accounts ..."

ensure_project_robot "${SNAPSHOT_PROJECT}" "${HARBOR_SNAPSHOT_ROBOT_SECRET}"
ensure_project_robot "${RELEASE_PROJECT}" "${HARBOR_RELEASE_ROBOT_SECRET}"

echo
echo "Adding Harbor users group to the projects ..."

ensure_member "${SNAPSHOT_PROJECT}"
ensure_member "${RELEASE_PROJECT}"

echo
echo "Setting image retention policies ..."

ensure_retention "${SNAPSHOT_PROJECT}" "$(retention_rule nDaysSinceLastPush '{ "nDaysSinceLastPush": 30 }' '**')"

ensure_retention "${RELEASE_PROJECT}" "$(retention_rule latestPushedK '{ "latestPushedK": 10 }' '*.*.*'),$(retention_rule always '{}' 'latest')"

echo
echo "Scheduling daily vulnerability scan ..."

SCAN_SCHEDULE="$(harbor "${HARBOR_URL}/system/scanAll/schedule")"

if echo "${SCAN_SCHEDULE}" | grep -q '"type":"Daily"'; then
    echo "Daily vulnerability scan already scheduled"
else
    if echo "${SCAN_SCHEDULE}" | grep -q '"schedule":{'; then
        SCAN_SCHEDULE_METHOD="PUT"
    else
        SCAN_SCHEDULE_METHOD="POST"
    fi

    harbor -X "${SCAN_SCHEDULE_METHOD}" "${HARBOR_URL}/system/scanAll/schedule" -d '{
      "schedule": { "type": "Daily", "cron": "0 0 0 * * *" }
    }'
    echo "Daily vulnerability scan scheduled"
fi

echo
echo "Scheduling weekly garbage collection ..."

GC_SCHEDULE="$(harbor "${HARBOR_URL}/system/gc/schedule")"

if echo "${GC_SCHEDULE}" | grep -q '"type":"Weekly"'; then
    echo "Weekly garbage collection already scheduled"
else
    if echo "${GC_SCHEDULE}" | grep -q '"schedule":{'; then
        GC_SCHEDULE_METHOD="PUT"
    else
        GC_SCHEDULE_METHOD="POST"
    fi

    harbor -X "${GC_SCHEDULE_METHOD}" "${HARBOR_URL}/system/gc/schedule" -d '{
      "schedule": { "type": "Weekly", "cron": "0 0 2 * * 0" },
      "parameters": { "delete_untagged": true, "workers": 1 }
    }'
    echo "Weekly garbage collection scheduled"
fi

echo
echo "Harbor configuration completed"
