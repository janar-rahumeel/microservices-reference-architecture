#!/bin/sh

is_tag_pipeline() {
    [ -n "${CI_COMMIT_TAG:-}" ]
}

image_digest_variable() {
    echo "$(echo "$1" | tr '[:lower:]' '[:upper:]')_IMAGE_DIGEST"
}

image_digest() {
    printenv "$(image_digest_variable "$1")" || true
}

use_image_project() {
    if is_tag_pipeline; then
        IMAGE_PROJECT="mra-release"
        ROBOT_USERNAME="${HARBOR_RELEASE_ROBOT_USERNAME}"
        ROBOT_SECRET="${HARBOR_RELEASE_ROBOT_SECRET}"
        IMAGE_TAG="${CI_COMMIT_TAG#v}"
    else
        IMAGE_PROJECT="mra-snapshot"
        ROBOT_USERNAME="${HARBOR_SNAPSHOT_ROBOT_USERNAME}"
        ROBOT_SECRET="${HARBOR_SNAPSHOT_ROBOT_SECRET}"
        IMAGE_TAG=$(echo "${CI_COMMIT_REF_NAME}" | grep -oE 'MRA-[0-9]+' | head -n 1)
    fi
    export IMAGE_PROJECT ROBOT_USERNAME ROBOT_SECRET IMAGE_TAG
}

module_dir() {
    case "$1" in
        common | common-test) echo "libs/$1" ;;
        *) echo "apps/$1" ;;
    esac
}
