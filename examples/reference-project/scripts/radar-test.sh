#!/usr/bin/env bash
set -euo pipefail

# Read the same project name and Radar account email that are used when the
# repository is imported into Radar. A CI/CD variable can override either one.
project="$(awk '/^  name:/ {print $2; exit}' radar-config.yaml)"
email="$(awk '/^  email:/ {print $2; exit}' radar-config.yaml)"
branch="$(awk '/^  branch:/ {print $2; exit}' radar-config.yaml)"

project="${RADAR_PROJECT:-$project}"
email="${RADAR_USER_EMAIL:-$email}"
branch="${RADAR_BRANCH:-${branch:-main}}"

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

echo "Running Radar plan '$plan' for project '$project' (branch '$branch')"

# The CLI exits with a non-zero status for transport/CLI errors. A finished plan
# can still be FAILED while the CLI exits with zero, so inspect the status line
# as well. This makes the GitLab job fail when any Radar check fails.
set +e
"$radar_bin" plan run "$plan" \
  --project "$project" \
  --email "$email" \
  --branch "$branch" | tee radar-plan.log
status=${PIPESTATUS[0]}
set -e

if [ "$status" -ne 0 ]; then
  exit "$status"
fi

if ! grep -Eq '^Status:[[:space:]]+PASSED' radar-plan.log; then
  echo "Radar plan did not pass. See radar-plan.log above." >&2
  exit 1
fi
