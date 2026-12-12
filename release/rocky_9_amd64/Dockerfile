# Rocky Linux 9 (RHEL 9-compatible) amd64 RPM builder.
FROM --platform=linux/amd64 rockylinux:9@sha256:03303863808e9cd79f0c58c833db3e5f9cde9f2abe16804a267b05dc54af86e4

ENV LANG=C.UTF-8
RUN dnf install -y \
        rpm-build-4.16.1.3-45.el9_9 \
        java-21-openjdk-headless-1:21.0.13.1.2-1.2.el9 \
    && dnf clean all

WORKDIR /work
