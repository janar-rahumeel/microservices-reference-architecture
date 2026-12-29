#!/bin/sh

set -eu

. etc/ci/common.sh

MANIFEST_FILE="release.compose.yaml"
PREVIOUS_MANIFEST_FILE="previous.compose.yaml"
PROJECT_URL="${GITLAB_API_URL}/projects/${CI_PROJECT_ID}"
VERSION="${CI_COMMIT_TAG#v}"
PACKAGE_PATH="packages/generic/release/${VERSION}/${MANIFEST_FILE}"

gitlab() {
    curl -fsS -H "JOB-TOKEN: ${CI_JOB_TOKEN}" "$@"
}

download_previous_manifest() {
    if [ -n "${PREVIOUS_VERSION}" ]; then
        gitlab -o "${PREVIOUS_MANIFEST_FILE}" \
            "${PROJECT_URL}/packages/generic/release/${PREVIOUS_VERSION#v}/${MANIFEST_FILE}"
    fi
}

previous_image() {
    if [ -f "${PREVIOUS_MANIFEST_FILE}" ]; then
        sed -n "/^  $1:\$/{n;s/^    image: //p;}" "${PREVIOUS_MANIFEST_FILE}"
    fi
}

module_image() {
    digest=$(image_digest "$1")
    if [ -n "${digest}" ]; then
        echo "${IMAGE_REGISTRY}/mra-release/$1:${VERSION}@${digest}"
    else
        previous_image "$1"
    fi
}

write_manifest() {
    echo "services:" > "${MANIFEST_FILE}"
    for module in ${MANIFEST_MODULES}; do
        image=$(module_image "${module}")
        if [ -z "${image}" ]; then
            echo "No image for ${module}, it is neither part of this release nor of the manifest of ${PREVIOUS_VERSION:-a previous release}"
            exit 1
        fi
        printf '  %s:\n    image: %s\n' "${module}" "${image}" >> "${MANIFEST_FILE}"
    done
    cat "${MANIFEST_FILE}"
}

upload_manifest() {
    gitlab --upload-file "${MANIFEST_FILE}" "${PROJECT_URL}/${PACKAGE_PATH}" >/dev/null
}

create_release() {
    gitlab -X POST "${PROJECT_URL}/releases" \
        --data-urlencode "tag_name=${CI_COMMIT_TAG}" \
        --data-urlencode "name=${VERSION}" \
        --data-urlencode "description=${CI_COMMIT_TAG_MESSAGE:-Release ${VERSION}}" \
        --data-urlencode "assets[links][][name]=${MANIFEST_FILE}" \
        --data-urlencode "assets[links][][url]=${CI_API_V4_URL}/projects/${CI_PROJECT_ID}/${PACKAGE_PATH}" \
        --data-urlencode "assets[links][][link_type]=other" >/dev/null
}

download_previous_manifest
write_manifest
upload_manifest
create_release
echo "Release ${VERSION} published with ${MANIFEST_FILE}"
