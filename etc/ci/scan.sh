#!/bin/sh

set -eu

. etc/ci/common.sh

REPORT_TYPE="application/vnd.security.vulnerability.report; version=1.1"
SCAN_ATTEMPTS=60
SCAN_INTERVAL_SECONDS=10

harbor() {
    curl -fsS -u "${ROBOT_USERNAME}:${ROBOT_SECRET}" "${HARBOR_API_URL}$1"
}

allowlisted_cves() {
    harbor "/system/CVEAllowlist" | jq -r 'select((.expires_at // 0) == 0 or .expires_at > now) | .items[].cve_id'
}

scan_status() {
    harbor "$1?with_scan_overview=true" | jq -r --arg type "${REPORT_TYPE}" '.scan_overview[$type].scan_status // "Pending"'
}

wait_for_scan() {
    attempt=0
    while [ "${attempt}" -lt "${SCAN_ATTEMPTS}" ]; do
        status=$(scan_status "$1")
        case "${status}" in
            Success) return 0 ;;
            Error | Stopped)
                echo "Scan of ${MODULE} ended with ${status}"
                exit 1
                ;;
        esac
        attempt=$((attempt + 1))
        sleep "${SCAN_INTERVAL_SECONDS}"
    done
    echo "Scan of ${MODULE} did not finish in time"
    exit 1
}

high_findings() {
    harbor "$1/additions/vulnerabilities" | jq -r --arg type "${REPORT_TYPE}" --arg allowlist "${ALLOWLIST}" '
        .[$type].vulnerabilities[]
        | select(.severity == "High" or .severity == "Critical")
        | select(.id as $id | ($allowlist | split("\n") | index($id)) | not)
        | [.severity, .id, .package, .version, (.fix_version // "")] | @tsv'
}

fixable() {
    awk -F '\t' 'NF && $5 != "" { printf "%s\t%s\t%s %s -> %s\n", $1, $2, $3, $4, $5 }'
}

unfixed() {
    awk -F '\t' 'NF && $5 == "" { printf "%s\t%s\t%s %s\n", $1, $2, $3, $4 }'
}

use_image_project
DIGEST=$(image_digest "${MODULE}")
if [ -z "${DIGEST}" ]; then
    echo "No image digest for ${MODULE}, the package job of this pipeline has not run"
    exit 1
fi
ARTIFACT="/projects/${IMAGE_PROJECT}/repositories/${MODULE}/artifacts/${DIGEST}"
ALLOWLIST=$(allowlisted_cves)

wait_for_scan "${ARTIFACT}"
FINDINGS=$(high_findings "${ARTIFACT}")
FIXABLE=$(echo "${FINDINGS}" | fixable)
UNFIXED=$(echo "${FINDINGS}" | unfixed)

if [ -n "${FIXABLE}" ]; then
    echo "High or Critical vulnerabilities with an available fix, update these dependencies:"
    echo "${FIXABLE}"
fi

if [ -n "${UNFIXED}" ]; then
    echo "High or Critical vulnerabilities without a fix yet, accepted for now:"
    echo "${UNFIXED}"
fi

if [ -n "${FIXABLE}" ]; then
    exit 1
elif [ -n "${UNFIXED}" ]; then
    exit 2
fi

echo "No High or Critical vulnerabilities"
