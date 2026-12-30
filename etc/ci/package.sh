#!/bin/sh

set -eu

. etc/ci/common.sh

DIGEST_FILE="image-digest.env"

use_image_project
IMAGE="${IMAGE_REGISTRY}/${IMAGE_PROJECT}/${MODULE}"
IMAGE_TAGS="${IMAGE_TAG}${CI_COMMIT_TAG:+ latest}"

build_context() {
    if [ "${MODULE}" = "ui" ]; then
        echo "-f etc/docker/nginx.Dockerfile ."
    else
        echo "-f etc/docker/java.Dockerfile --build-arg MODULE=${MODULE} ${MODULE_DIR}"
    fi
}

tag_options() {
    for tag in ${IMAGE_TAGS}; do
        echo "-t ${IMAGE}:${tag}"
    done
}

build_image() {
    docker build \
        --build-arg IMAGE_VERSION="${CI_COMMIT_TAG:-${CI_COMMIT_SHORT_SHA}}" \
        --build-arg IMAGE_REVISION="${CI_COMMIT_SHA}" \
        $(tag_options) \
        $(build_context)
}

push_image() {
    for tag in ${IMAGE_TAGS}; do
        docker push "${IMAGE}:${tag}"
    done
}

pushed_digest() {
    docker image inspect --format '{{range .RepoDigests}}{{println .}}{{end}}' "${IMAGE}:${IMAGE_TAG}" \
        | grep "^${IMAGE}@" | cut -d '@' -f 2
}

build_image
push_image
echo "$(image_digest_variable "${MODULE}")=$(pushed_digest)" > "${DIGEST_FILE}"
cat "${DIGEST_FILE}"
