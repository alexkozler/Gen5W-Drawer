# Linux build environment for Shortcut Drawer (Ubuntu 24.04, OpenJDK 21, Python with Pillow, the
# shells the scripts are tested with), for building on Windows or macOS through Docker.
#
#   docker build -t drawer-build tools/build-env
FROM ubuntu:24.04
ENV DEBIAN_FRONTEND=noninteractive
RUN apt-get update \
 && apt-get install -y --no-install-recommends \
        openjdk-21-jdk-headless python3 python3-pil \
        zip unzip dash mksh ca-certificates \
 && rm -rf /var/lib/apt/lists/*
WORKDIR /src
