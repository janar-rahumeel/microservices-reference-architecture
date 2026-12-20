#!/bin/sh

set -eu

HARBOR_URL="http://harbor-core:8080/api/v2.0"

PROJECT_NAME="mra"
ROBOT_NAME="ci"
OIDC_USER_GROUP="harbor-users"
DEVELOPER_ROLE_ID=2
OIDC_GROUP_TYPE=3

PROJECT_METADATA='{
  "auto_scan": "true",
  "auto_sbom_generation": "true",
  "prevent_vul": "true",
  "severity": "high"
}'

echo "Creating MRA project ..."

if curl -fsS \
       -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
       "${HARBOR_URL}/projects/${PROJECT_NAME}" \
       >/dev/null 2>&1; then
    echo "MRA project already exists, updating scan policy ..."

    curl -fsS \
        -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
        -X PUT \
        -H "Content-Type: application/json" \
        "${HARBOR_URL}/projects/${PROJECT_NAME}" \
        -d '{
          "metadata": '"${PROJECT_METADATA}"'
        }'
else
    curl -fsS \
        -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
        -X POST \
        -H "Content-Type: application/json" \
        "${HARBOR_URL}/projects" \
        -d '{
          "project_name": "'"${PROJECT_NAME}"'",
          "public": false,
          "metadata": '"${PROJECT_METADATA}"'
        }'
    echo "MRA project created"
fi

PROJECT_ID="$(curl -fsS \
    -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
    "${HARBOR_URL}/projects/${PROJECT_NAME}" \
    | sed -n 's/.*"project_id":\([0-9]*\).*/\1/p')"

if [ -z "${PROJECT_ID}" ]; then
    echo "ERROR: MRA project id was not returned" >&2
    exit 1
fi

echo
echo "Creating MRA CI robot account ..."

ROBOT_ID="$(curl -fsS \
    -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
    "${HARBOR_URL}/robots?q=Level%3Dproject%2CProjectID%3D${PROJECT_ID}" \
    | sed -n 's/.*"id":\([0-9]*\),"level":"project","name":"[^"]*'"${PROJECT_NAME}+${ROBOT_NAME}"'".*/\1/p')"

if [ -n "${ROBOT_ID}" ]; then
    echo "MRA CI robot account already exists"
else
    ROBOT_ID="$(curl -fsS \
        -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
        -X POST \
        -H "Content-Type: application/json" \
        "${HARBOR_URL}/robots" \
        -d '{
          "name": "'"${ROBOT_NAME}"'",
          "description": "Pushes and pulls MRA application images",
          "level": "project",
          "duration": -1,
          "permissions": [
            {
              "kind": "project",
              "namespace": "'"${PROJECT_NAME}"'",
              "access": [
                { "resource": "repository", "action": "push" },
                { "resource": "repository", "action": "pull" },
                { "resource": "artifact", "action": "read" }
              ]
            }
          ]
        }' \
        | sed -n 's/.*"id":\([0-9]*\).*/\1/p')"

    if [ -z "${ROBOT_ID}" ]; then
        echo "ERROR: MRA CI robot account id was not returned" >&2
        exit 1
    fi

    echo "MRA CI robot account created"
fi

echo
echo "Setting MRA CI robot account secret ..."

curl -fsS \
    -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
    -X PATCH \
    -H "Content-Type: application/json" \
    "${HARBOR_URL}/robots/${ROBOT_ID}" \
    -d '{
      "secret": "'"${HARBOR_ROBOT_SECRET}"'"
    }'

echo
echo "Adding Harbor users group to MRA project ..."

if curl -fsS \
       -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
       "${HARBOR_URL}/projects/${PROJECT_NAME}/members?entityname=${OIDC_USER_GROUP}" \
       | grep -q '"entity_name":"'"${OIDC_USER_GROUP}"'"'; then
    echo "Harbor users group already is a MRA project member"
else
    curl -fsS \
        -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
        -X POST \
        -H "Content-Type: application/json" \
        "${HARBOR_URL}/projects/${PROJECT_NAME}/members" \
        -d '{
          "role_id": '"${DEVELOPER_ROLE_ID}"',
          "member_group": {
            "group_name": "'"${OIDC_USER_GROUP}"'",
            "group_type": '"${OIDC_GROUP_TYPE}"'
          }
        }'
    echo "Harbor users group added"
fi

echo
echo "Scheduling daily vulnerability scan ..."

SCAN_SCHEDULE="$(curl -fsS \
    -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
    "${HARBOR_URL}/system/scanAll/schedule")"

if echo "${SCAN_SCHEDULE}" | grep -q '"type":"Daily"'; then
    echo "Daily vulnerability scan already scheduled"
else
    if echo "${SCAN_SCHEDULE}" | grep -q '"schedule":{'; then
        SCAN_SCHEDULE_METHOD="PUT"
    else
        SCAN_SCHEDULE_METHOD="POST"
    fi

    curl -fsS \
        -u "${HARBOR_USERNAME}:${HARBOR_PASSWORD}" \
        -X "${SCAN_SCHEDULE_METHOD}" \
        -H "Content-Type: application/json" \
        "${HARBOR_URL}/system/scanAll/schedule" \
        -d '{
          "schedule": {
            "type": "Daily",
            "cron": "0 0 0 * * *"
          }
        }'
    echo "Daily vulnerability scan scheduled"
fi

echo
echo "Harbor configuration completed"
