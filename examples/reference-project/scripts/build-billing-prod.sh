#!/usr/bin/env bash
set -euo pipefail

# billing-service is the stable demo dependency for this project. It is not
# built by CI; run this once on the Docker host before the first MR pipeline.
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
tag="${BILLING_IMAGE_TAG:-prod-latest}"

docker build --tag "billing-service:${tag}" "${root}/billing-service"
echo "Built billing-service:${tag}. Radar tests can now use it."
