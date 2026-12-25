#!/bin/sh

set -eu

if [ ! -f /etc/gitlab-runner/config.toml ]; then
    gitlab-runner register \
        --non-interactive \
        --url http://gitlab:8080 \
        --clone-url http://gitlab:8080 \
        --token "$(cat "${GITLAB_RUNNER_TOKEN_PATH}")" \
        --executor docker \
        --docker-image "${RUNNER_DEFAULT_IMAGE}" \
        --docker-network-mode mra-ci \
        --docker-volumes /var/run/docker.sock:/var/run/docker.sock \
        --docker-volumes mra-deploy:/var/lib/docker/volumes/mra-deploy/_data \
        --docker-extra-hosts host.docker.internal:host-gateway \
        --env TESTCONTAINERS_HOST_OVERRIDE=host.docker.internal
fi

exec gitlab-runner run --user=gitlab-runner --working-directory=/home/gitlab-runner
