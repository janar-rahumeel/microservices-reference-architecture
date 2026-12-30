#!/bin/sh

set -eu

. etc/ci/common.sh

PIPELINE_FILE="modules-pipeline.yml"
RELEASE_FILE="release.env"
ANALYZED_MODULES="common token feature gateway core worker ui"
LIBRARY_MODULES="common-test common"
DEPLOYABLE_MODULES="gateway core feature worker ui"
PACKAGED_MODULES="gateway core feature worker token ui"
ZERO_SHA="0000000000000000000000000000000000000000"

export NODE_PATH="${CI_PROJECT_DIR}/.nx/installation/node_modules"

contains() {
    case " $1 " in
        *" $2 "*) return 0 ;;
        *) return 1 ;;
    esac
}

is_merge_request_pipeline() {
    [ "${CI_PIPELINE_SOURCE}" = "merge_request_event" ]
}

is_release_pipeline() {
    [ "${CI_COMMIT_BRANCH:-}" = "${CI_DEFAULT_BRANCH}" ] && [ "${CI_PIPELINE_SOURCE}" != "schedule" ]
}

is_ticket_branch() {
    echo "${CI_COMMIT_REF_NAME}" | grep -qE '^(feature|bugfix|hotfix)/MRA-[0-9]+(-|$)'
}

should_analyze() {
    ! is_tag_pipeline && ! is_release_pipeline
}

should_package() {
    is_tag_pipeline || is_ticket_branch
}

is_package_manual() {
    ! is_tag_pipeline && ! is_merge_request_pipeline
}

version_tags() {
    git tag --list | grep -E '^v?[0-9]+\.[0-9]+\.[0-9]+$' | sort -V || true
}

previous_version_tag() {
    { version_tags; echo "${CI_COMMIT_TAG}"; } | sort -uV | grep -B 1 -xF "${CI_COMMIT_TAG}" | grep -vxF "${CI_COMMIT_TAG}" || true
}

diff_base() {
    if [ -n "${CI_MERGE_REQUEST_DIFF_BASE_SHA:-}" ]; then
        echo "${CI_MERGE_REQUEST_DIFF_BASE_SHA}"
    elif [ "${CI_PIPELINE_SOURCE}" = "push" ] && [ "${CI_COMMIT_BEFORE_SHA}" != "${ZERO_SHA}" ]; then
        echo "${CI_COMMIT_BEFORE_SHA}"
    elif [ "${CI_PIPELINE_SOURCE}" != "schedule" ] && [ "${CI_COMMIT_BRANCH:-}" != "${CI_DEFAULT_BRANCH}" ]; then
        default_branch_fork_point
    fi
}

# a branch pipeline fetches only its own branch
default_branch_fork_point() {
    git fetch -q origin "+refs/heads/${CI_DEFAULT_BRANCH}:refs/remotes/origin/${CI_DEFAULT_BRANCH}" >&2
    git merge-base "origin/${CI_DEFAULT_BRANCH}" "${CI_COMMIT_SHA}" || true
}

affected_modules() {
    if [ -n "$1" ] && git cat-file -e "$1^{commit}" 2>/dev/null; then
        echo "Changes since $1:" >&2
        git diff --name-only "$1" "$2" | tee changed-files.txt >&2
        node etc/ci/affected.js verify < changed-files.txt
    else
        echo "No base to compare with, every module is affected" >&2
        node etc/ci/affected.js verify --all
    fi
}

packaged_modules() {
    for module in "$@"; do
        if contains "${PACKAGED_MODULES}" "${module}"; then
            echo "${module}"
        fi
    done | xargs
}

release_modules() {
    latest_tag=$(version_tags | tail -n 1)
    if release_sha=$(git rev-parse --verify -q "${RELEASE_COMMIT:-${CI_COMMIT_SHA}}^{commit}"); then
        affected=$(affected_modules "${latest_tag}" "${release_sha}")
        packaged_modules ${affected}
    fi
}

# a trigger passes an unset variable as its literal name, which SonarQube takes for a merge request
merge_request_variables() {
    if is_merge_request_pipeline; then
        echo
        echo "variables:"
        echo "  CI_MERGE_REQUEST_IID: \"${CI_MERGE_REQUEST_IID}\""
        echo "  CI_MERGE_REQUEST_SOURCE_BRANCH_NAME: \"${CI_MERGE_REQUEST_SOURCE_BRANCH_NAME}\""
        echo "  CI_MERGE_REQUEST_TARGET_BRANCH_NAME: \"${CI_MERGE_REQUEST_TARGET_BRANCH_NAME}\""
    fi
}

no_changes_job() {
    echo
    echo "no-changes:"
    echo "  stage: build"
    echo "  image: alpine:3.22@sha256:49340b346798875b5592e5d420241f2f9cfba5f47e62ebb1446a1b34734e898f"
    echo "  rules:"
    echo "    - when: on_success"
    echo "  script:"
    echo "    - echo \"No module has production changes\""
}

# libraries are listed in build order, each depends only on those before it
library_builds() {
    if [ "$1" = "ui" ]; then
        return
    fi
    for library in ${LIBRARY_MODULES}; do
        if [ "${library}" = "$1" ]; then
            break
        fi
        if contains "${MODULES}" "${library}"; then
            echo "build:${library}"
        fi
    done | xargs
}

module_job() {
    stage="$1"
    module="$2"
    needed_jobs="${3:-}"
    echo
    echo "${stage}:${module}:"
    echo "  extends: .${stage}"
    if [ -n "${needed_jobs}" ]; then
        echo "  needs:"
        for needed_job in ${needed_jobs}; do
            echo "    - ${needed_job}"
        done
    fi
    echo "  variables:"
    echo "    MODULE: ${module}"
    echo "    MODULE_DIR: $(module_dir "${module}")"
}

manual_rule() {
    echo "  rules:"
    echo "    - when: manual"
    echo "  allow_failure: true"
}

package_needs() {
    if [ -z "$1" ]; then
        echo "  needs: []"
        return
    fi
    echo "  needs:"
    for module in $1; do
        echo "    - package:${module}"
    done
}

deploy_job() {
    echo
    echo "deploy:"
    echo "  extends: .deploy"
    package_needs "$1"
    echo "  variables:"
    echo "    DEPLOY_MODULES: $1"
}

release_manifest_job() {
    echo
    echo "release-manifest:"
    echo "  extends: .release-manifest"
    package_needs "$1"
    echo "  variables:"
    echo "    MANIFEST_MODULES: ${DEPLOYABLE_MODULES}"
    echo "    PREVIOUS_VERSION: \"${PREVIOUS_VERSION}\""
}

modules_pipeline() {
    echo "include:"
    echo "  - local: etc/ci/modules.gitlab-ci.yml"
    merge_request_variables

    if [ -z "${MODULES}" ]; then
        no_changes_job
    fi

    deploy_modules=""
    for module in ${MODULES}; do
        module_job build "${module}" "$(library_builds "${module}")"

        if should_analyze && contains "${ANALYZED_MODULES}" "${module}"; then
            module_job sonar "${module}" "build:${module}"
        fi

        if should_package && contains "${PACKAGED_MODULES}" "${module}"; then
            module_job package "${module}" "build:${module}"
            if is_package_manual; then
                manual_rule
            fi
            module_job scan "${module}" "package:${module}"

            if contains "${DEPLOYABLE_MODULES}" "${module}"; then
                deploy_modules="${deploy_modules:+${deploy_modules} }${module}"
            fi
        fi
    done

    if [ -n "${deploy_modules}" ]; then
        deploy_job "${deploy_modules}"
    fi

    if is_tag_pipeline; then
        release_manifest_job "${deploy_modules}"
    fi
}

PREVIOUS_VERSION=""
if is_tag_pipeline; then
    PREVIOUS_VERSION=$(previous_version_tag)
    AFFECTED_MODULES=$(affected_modules "${PREVIOUS_VERSION}" "${CI_COMMIT_SHA}")
    MODULES=$(packaged_modules ${AFFECTED_MODULES})
else
    MODULES=$(affected_modules "$(diff_base)" "${CI_COMMIT_SHA}")
fi
echo "Modules: ${MODULES:-none}"

RELEASE_MODULES=""
if is_release_pipeline; then
    RELEASE_MODULES=$(release_modules)
    echo "Release modules: ${RELEASE_MODULES:-none}"
fi
echo "RELEASE_MODULES=${RELEASE_MODULES}" > "${RELEASE_FILE}"

modules_pipeline > "${PIPELINE_FILE}"
cat "${PIPELINE_FILE}"
