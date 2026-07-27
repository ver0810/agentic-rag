FROM mcr.microsoft.com/devcontainers/java:3-21-trixie

# Use the Tsinghua Debian mirror so apt does not depend on flaky upstream mirrors.
RUN set -eux; \
    printf '%s\n' \
        'Types: deb' \
        'URIs: https://mirrors.tuna.tsinghua.edu.cn/debian/' \
        'Suites: trixie trixie-updates' \
        'Components: main' \
        'Signed-By: /usr/share/keyrings/debian-archive-keyring.pgp' \
        '' \
        'Types: deb' \
        'URIs: https://mirrors.tuna.tsinghua.edu.cn/debian-security/' \
        'Suites: trixie-security' \
        'Components: main' \
        'Signed-By: /usr/share/keyrings/debian-archive-keyring.pgp' \
        > /etc/apt/sources.list.d/debian.sources; \
    apt-get update; \
    apt-get install -y --no-install-recommends \
        curl \
        ca-certificates \
        gnupg \
        python3 \
        python3-venv \
        python3-pip \
        nodejs \
        npm; \
    rm -rf /var/lib/apt/lists/*

# Make sure the workspace directory exists
RUN mkdir -p /workspaces/agentic-rag

ENV JAVA_HOME=/usr/lib/jvm/msopenjdk-current
ENV PATH="${JAVA_HOME}/bin:${PATH}"
