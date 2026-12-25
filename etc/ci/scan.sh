#!/bin/sh

set -eu

MODULES="gateway core feature worker token ui"
REPORT_TYPE="application/vnd.security.vulnerability.report; version=1.1"

if [ -n "${CI_COMMIT_TAG:-}" ]; then
    IMAGE_PROJECT="mra-release"
    ROBOT_USERNAME="${HARBOR_RELEASE_ROBOT_USERNAME}"
    ROBOT_SECRET="${HARBOR_RELEASE_ROBOT_SECRET}"
else
    IMAGE_PROJECT="mra-snapshot"
    ROBOT_USERNAME="${HARBOR_SNAPSHOT_ROBOT_USERNAME}"
    ROBOT_SECRET="${HARBOR_SNAPSHOT_ROBOT_SECRET}"
fi

harbor() {
    curl -fsS -u "${ROBOT_USERNAME}:${ROBOT_SECRET}" "${HARBOR_API_URL}$1"
}

ALLOWLIST_JSON=$(harbor "/system/CVEAllowlist")
ALLOWLIST=$(echo "${ALLOWLIST_JSON}" | jq -r 'select((.expires_at // 0) == 0 or .expires_at > now) | .items[].cve_id')

FIXABLE_FILE=$(mktemp)
UNFIXED_FILE=$(mktemp)

for module in ${MODULES}; do
    digest=$(printenv "$(echo "${module}" | tr '[:lower:]' '[:upper:]')_IMAGE_DIGEST" || true)
    if [ -z "${digest}" ]; then
        echo "No image digest for ${module}, the package job of this pipeline has not run"
        exit 1
    fi
    artifact="/projects/${IMAGE_PROJECT}/repositories/${module}/artifacts/${digest}"

    attempt=0
    while :; do
        status=$(harbor "${artifact}?with_scan_overview=true" | jq -r --arg type "${REPORT_TYPE}" '.scan_overview[$type].scan_status // "Pending"')
        case "${status}" in
            Success) break ;;
            Error | Stopped)
                echo "Scan of ${module} ended with ${status}"
                exit 1
                ;;
        esac
        attempt=$((attempt + 1))
        if [ "${attempt}" -ge 60 ]; then
            echo "Scan of ${module} did not finish in time"
            exit 1
        fi
        sleep 10
    done

    findings=$(harbor "${artifact}/additions/vulnerabilities" | jq -r --arg type "${REPORT_TYPE}" --arg allowlist "${ALLOWLIST}" '
        .[$type].vulnerabilities[]
        | select(.severity == "High" or .severity == "Critical")
        | select(.id as $id | ($allowlist | split("\n") | index($id)) | not)
        | [.severity, .id, .package, .version, (.fix_version // "")] | @tsv')

    echo "${findings}" | awk -F '\t' -v m="${module}" 'NF && $5 != "" { printf "%s\t%s\t%s\t%s %s -> %s\n", m, $1, $2, $3, $4, $5 }' >> "${FIXABLE_FILE}"
    echo "${findings}" | awk -F '\t' -v m="${module}" 'NF && $5 == "" { printf "%s\t%s\t%s\t%s %s\n", m, $1, $2, $3, $4 }' >> "${UNFIXED_FILE}"
done

if [ -s "${FIXABLE_FILE}" ]; then
    echo "High or Critical vulnerabilities with an available fix, update these dependencies:"
    cat "${FIXABLE_FILE}"
fi

if [ -s "${UNFIXED_FILE}" ]; then
    echo "High or Critical vulnerabilities without a fix yet, accepted for now:"
    cat "${UNFIXED_FILE}"
fi

if [ -s "${FIXABLE_FILE}" ]; then
    exit 1
elif [ -s "${UNFIXED_FILE}" ]; then
    exit 2
fi

echo "No High or Critical vulnerabilities"
