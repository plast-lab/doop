# 24.04: the FlowLog compiler release needs its glibc (2.39).
FROM ubuntu:noble

# The Doop distribution to install (the base name of the zip built by
# "./gradlew distZip", copied next to this file), and the engine versions.
ARG DOOP_VERSION=doop-4.25.0
ARG SOUFFLE_VERSION=2.4.1
ARG FLOWLOG_VERSION=0.9.1
ARG RUST_VERSION=1.97.1

USER root
ENV DEBIAN_FRONTEND=noninteractive

## Locales: Doop may hang for non-UTF8 locales.
RUN apt-get update && apt-get install -y --no-install-recommends \
        locales ca-certificates curl wget git unzip time busybox nano \
    && sed -i -e 's/# en_US.UTF-8 UTF-8/en_US.UTF-8 UTF-8/' /etc/locale.gen \
    && locale-gen
ENV LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8

## Souffle, built from source (no package is published for this Ubuntu release).
## The C++ toolchain stays installed: Souffle compiles every analysis to C++ at
## run time, and cargo needs a linker for FlowLog.
RUN apt-get install -y --no-install-recommends \
        bison build-essential clang cmake flex g++ libffi-dev libncurses-dev \
        libsqlite3-dev make mcpp python3 sqlite3 zlib1g-dev \
    && mkdir /souffle && cd /souffle \
    && wget -q https://github.com/souffle-lang/souffle/archive/refs/tags/${SOUFFLE_VERSION}.zip \
    && unzip -q ${SOUFFLE_VERSION}.zip && cd souffle-${SOUFFLE_VERSION} \
    && cmake -S . -B build && cmake --build build -j --target install \
    && rm -rf /souffle

## Java 21: the distribution's class files are those of the JDK that built it
## (the Gradle build sets no release target), so the image runs the newest JDK
## Doop builds with. radare2 for the native scanner.
RUN apt-get install -y --no-install-recommends openjdk-21-jdk-headless radare2

## FlowLog: the compiler release and the Rust toolchain it drives. Doop looks
## for cargo under CARGO_HOME; the Rust build artifacts of the analyses go to
## DOOP_CACHE/flowlog-analyses, on the data volume.
RUN cd /opt \
    && wget -q https://github.com/flowlog-rs/flowlog/releases/download/flowlog-compiler-v${FLOWLOG_VERSION}/flowlog-compiler-${FLOWLOG_VERSION}-x86_64-unknown-linux-gnu.tar.gz \
    && tar xzf flowlog-compiler-${FLOWLOG_VERSION}-x86_64-unknown-linux-gnu.tar.gz \
    && rm flowlog-compiler-${FLOWLOG_VERSION}-x86_64-unknown-linux-gnu.tar.gz \
    && mv flowlog-compiler-${FLOWLOG_VERSION}-x86_64-unknown-linux-gnu flowlog-compiler-${FLOWLOG_VERSION}
ENV FLOWLOG_HOME=/opt/flowlog-compiler-${FLOWLOG_VERSION}
RUN curl -sSf https://sh.rustup.rs | sh -s -- -y --profile minimal --default-toolchain ${RUST_VERSION}
ENV CARGO_HOME=/root/.cargo
ENV PATH="/root/.cargo/bin:$PATH"

## Platform libraries: the JREs of doop-benchmarks. A sparse checkout, since the
## whole repository holds several GB of benchmark jars.
RUN git clone --depth 1 --filter=blob:none --sparse https://github.com/plast-lab/doop-benchmarks.git /doop-benchmarks \
    && cd /doop-benchmarks && git sparse-checkout set JREs
# Doop looks for <platforms lib>/JREs/jre<version>/...
ENV DOOP_PLATFORMS_LIB=/doop-benchmarks
ENV DOOP_CACHE=/data/cache
ENV DOOP_OUT=/data/out

## Doop
COPY $DOOP_VERSION.zip /doop/$DOOP_VERSION.zip
RUN cd /doop && unzip -q $DOOP_VERSION.zip && rm $DOOP_VERSION.zip
ENV DOOP_HOME=/doop/$DOOP_VERSION
ENV PATH="$PATH:$DOOP_HOME/bin"

RUN rm -rf /var/lib/apt/lists/*
