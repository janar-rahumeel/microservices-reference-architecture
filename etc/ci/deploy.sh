#!/bin/sh

set -eu

. etc/ci/common.sh

DIGESTS_FILE="image-digests.compose.yaml"

use_image_project

copy_compose_files() {
    rm -rf "${DEPLOY_DIR:?}"/*
    cp -R etc/docker/. "${DEPLOY_DIR}/"
}

write_image_digests() {
    echo "services:" > "${DIGESTS_FILE}"
    for module in ${DEPLOY_MODULES}; do
        digest=$(image_digest "${module}")
        if [ -z "${digest}" ]; then
            echo "No image digest for ${module}, run the package job of this pipeline first"
            exit 1
        fi
        printf '  %s:\n    image: %s\n' "${module}" "${IMAGE_REGISTRY}/${IMAGE_PROJECT}/${module}:${IMAGE_TAG}@${digest}" >> "${DIGESTS_FILE}"
    done
    cat "${DIGESTS_FILE}"
}

start_modules() {
    docker compose \
        --project-name docker \
        --file "${DEPLOY_DIR}/docker-compose.yaml" \
        --file "${DIGESTS_FILE}" \
        up ${DEPLOY_MODULES} --no-deps --pull always --detach
}

copy_compose_files
write_image_digests
start_modules
