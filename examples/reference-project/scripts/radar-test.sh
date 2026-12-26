#!/usr/bin/env bash
set -euo pipefail

# Read the same project name and Radar account email that are used when the
# repository is imported into Radar. A CI/CD variable can override either one.
project="$(awk '/^  name:/ {print $2; exit}' radar-config.yaml)"
email="$(awk '/^  email:/ {print $2; exit}' radar-config.yaml)"
gitlab_branch="$(awk '/^  branch:/ {print $2; exit}' radar-config.yaml)"

project="${RADAR_PROJECT:-$project}"
email="${RADAR_USER_EMAIL:-$email}"
branch="${RADAR_BRANCH:-${CI_MERGE_REQUEST_SOURCE_BRANCH_NAME:-${CI_COMMIT_BRANCH:-${gitlab_branch:-main}}}}"

stable_tag="${IMAGE_TAG_STABLE_ENV:-prod-latest}"
snapshot_tag="${IMAGE_TAG_RADAR_SNAPSHOT_ENV:-prod-latest}"
plan="tests/plans/payments/payment-email.yaml"
radar_bin="${RADAR_CLI:-radar}"

if [ -z "$project" ] || [ -z "$email" ]; then
  echo "project name and account email are required in radar-config.yaml" >&2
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

echo "Running Radar plan '$plan' for project '$project' (branch '$branch')"
echo "Stable images: billing-service:${stable_tag}"
echo "Test image: notifications-service:${snapshot_tag}"

# The CI command refreshes main branches, creates (or reuses) a commit branch
# pinned to the current commit and runs the plan. Commit branches are kept for
# 2 days and cleaned up by central. It exits non-zero when the plan fails or
# polling times out.
"$radar_bin" ci run "$plan" \
  --project "$project" \
  --email "$email" \
  --branch "$branch" \
  --var "IMAGE_TAG_STABLE_ENV=${stable_tag}" \
  --var "IMAGE_TAG_RADAR_SNAPSHOT_ENV=${snapshot_tag}" | tee radar-plan.log
