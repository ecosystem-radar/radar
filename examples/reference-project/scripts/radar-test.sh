#!/usr/bin/env bash
set -euo pipefail

# The CI branch is explicit. RADAR_BRANCH overrides the GitLab value.

# Resolve the current GitLab commit and branch explicitly. The script passes
# both values to Radar with --commit and --branch; it does not rely on the CLI
# to read them from the environment.
commit="${RADAR_COMMIT:-${CI_COMMIT_SHA:-$(git rev-parse HEAD)}}"
branch="${RADAR_BRANCH:-${CI_MERGE_REQUEST_SOURCE_BRANCH_NAME:-${CI_COMMIT_BRANCH:-}}}"

stable_tag="${IMAGE_TAG_STABLE_ENV:-prod-latest}"
snapshot_tag="${RADAR_IMAGE_TAG:-prod-latest}"
notifications_image="notifications-service:${snapshot_tag}"
plan="tests/plans/payments/payment-email.yaml"
radar_bin="${RADAR_CLI:-radar}"

# CI jobs remove the per-commit notifications image after using it. The main
# pipeline first promotes the tested image to prod-latest; the trap then removes
# only the per-commit tag. Manual runs keep their image by default.
cleanup_test_image="${RADAR_CLEANUP_TEST_IMAGE:-0}"
promote_image_tag="${RADAR_PROMOTE_IMAGE_TAG:-}"

cleanup() {
  if [ "$cleanup_test_image" = "1" ] && [ "$snapshot_tag" != "prod-latest" ]; then
    docker image rm "$notifications_image" >/dev/null 2>&1 || true
  fi
}
trap cleanup EXIT

if [ -z "$branch" ]; then
  echo "Could not resolve the CI branch." >&2
  echo "Run inside GitLab CI or set RADAR_BRANCH." >&2
  exit 1
fi

if [ -z "$commit" ]; then
  echo "Could not resolve the current commit." >&2
  echo "Run inside GitLab CI, set RADAR_COMMIT, or run from a Git checkout." >&2
  exit 1
fi

if ! command -v "$radar_bin" >/dev/null 2>&1; then
  echo "radar CLI '$radar_bin' was not found on this runner." >&2
  echo "Install it with 'pipx install radar-cli' or set RADAR_CLI to its path." >&2
  exit 1
fi

if ! docker image inspect "billing-service:${stable_tag}" >/dev/null 2>&1; then
  echo "Missing billing-service:${stable_tag}." >&2
  echo "billing-service is a one-time stable dependency; run scripts/build-billing-prod.sh once on this Docker host." >&2
  exit 1
fi

echo "Running Radar plan '$plan'"
echo "Config: radar-config.yaml"
echo "Commit: $commit"
echo "Branch: $branch"
echo "Stable images: billing-service:${stable_tag}"
echo "Test image: ${notifications_image}"

# The CI command refreshes main branches, creates (or reuses) a commit branch
# pinned to the current commit and runs the plan. Commit branches are kept for
# 2 days and cleaned up by central. It exits non-zero when the plan fails or
# polling times out.
"$radar_bin" ci run "$plan" \
  --project-config radar-config.yaml \
  --commit "$commit" \
  --branch "$branch" \
  --var "IMAGE_TAG_STABLE_ENV=${stable_tag}" \
  --var "RADAR_IMAGE_TAG=${snapshot_tag}" | tee radar-plan.log

if [ -n "$promote_image_tag" ]; then
  docker tag "$notifications_image" "notifications-service:${promote_image_tag}"
  echo "Promoted ${notifications_image} to notifications-service:${promote_image_tag}"
fi
