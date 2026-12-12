#!/usr/bin/env bash
# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

# Build the radar-runner RPM inside Rocky Linux 9 amd64.
set -euo pipefail

VERSION="${RADAR_RPM_VERSION:-0.0.1}"
ARTIFACT_VERSION="${VERSION//./_}"
JAR="/input/radar-runner.jar"
OUT="/artifacts/radar-runner-${ARTIFACT_VERSION}_rocky_9_amd64.rpm"
SPEC="/specs/radar-runner.spec"
TOP="/tmp/rpmbuild"
JRE_SOURCE="$(dirname "$(dirname "$(readlink -f "$(command -v java)")")")"

if [ "$(uname -m)" != "x86_64" ]; then
  echo "ERROR: expected x86_64, got $(uname -m)" >&2
  exit 1
fi
if [ ! -f "$JAR" ]; then
  echo "ERROR: fat jar not mounted at $JAR" >&2
  exit 1
fi
if [ ! -x "$JRE_SOURCE/bin/java" ]; then
  echo "ERROR: Java 21 runtime not found at $JRE_SOURCE" >&2
  exit 1
fi

rm -rf "$TOP"
mkdir -p "$TOP"/{BUILD,BUILDROOT,RPMS,SOURCES,SPECS,SRPMS}
rpmbuild -bb "$SPEC" \
  --define "_topdir $TOP" \
  --define "_builddir $TOP/BUILD" \
  --define "_buildrootdir $TOP/BUILDROOT" \
  --define "_rpmdir $TOP/RPMS" \
  --define "_sourcedir $TOP/SOURCES" \
  --define "_specdir $TOP/SPECS" \
  --define "_srcrpmdir $TOP/SRPMS" \
  --define "jre_source $JRE_SOURCE" \
  --define "rpm_version $VERSION" \
  --define "_binary_payload w9.gzdio"

RPM=$(find "$TOP/RPMS" -name '*.rpm' -type f | head -1)
if [ -z "$RPM" ]; then
  echo "ERROR: rpmbuild produced no RPM" >&2
  exit 1
fi
cp "$RPM" "$OUT"
echo
echo "Built: $OUT"
ls -lh "$OUT"
rpm -qip "$OUT" | sed -n '1,18p'
echo
rpm -qlp "$OUT" | head -20
