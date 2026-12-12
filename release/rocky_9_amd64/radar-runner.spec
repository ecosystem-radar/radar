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

%{!?rpm_version:%global rpm_version 0.0.1}
%define _build_id_links none
%global debug_package %{nil}

Name:           radar-runner
Version:        %{rpm_version}
Release:        1%{?dist}
Summary:        Radar standalone test runner
License:        Apache-2.0
URL:            https://github.com/rikard-berg/ecosystem-radar
BuildArch:      x86_64
AutoReqProv:    no
Requires:       glibc >= 2.34
Requires:       libstdc++
Requires:       zlib
Requires:       ca-certificates

%description
Radar standalone runner for features and grounds.
This package bundles a Java 21 runtime and the radar-runner fat jar.

%prep

%build

%install
rm -rf %{buildroot}
install -d %{buildroot}/opt/radar-runner/jre
install -d %{buildroot}/etc/radar-runner
install -d %{buildroot}/usr/bin
install -d %{buildroot}/var/lib/radar-runner/ground
cp -aL %{jre_source}/. %{buildroot}/opt/radar-runner/jre/
install -m 0644 /input/radar-runner.jar %{buildroot}/opt/radar-runner/radar-runner.jar
install -m 0755 /input/radar-runner.launcher %{buildroot}/usr/bin/radar-runner
install -m 0644 /input/radar-runner.env %{buildroot}/etc/radar-runner/radar-runner.env

%post
mkdir -p /var/lib/radar-runner/ground
chmod 0755 /var/lib/radar-runner /var/lib/radar-runner/ground

%files
%dir /opt/radar-runner
%dir /opt/radar-runner/jre
/opt/radar-runner/jre
/opt/radar-runner/radar-runner.jar
/usr/bin/radar-runner
%config(noreplace) /etc/radar-runner/radar-runner.env
%dir /var/lib/radar-runner
%dir /var/lib/radar-runner/ground

%changelog
* Sat Dec 12 2026 Rikard Berg <rikardbergemail@gmail.com> - %{rpm_version}-1
- Standalone radar runner with bundled Java runtime.
