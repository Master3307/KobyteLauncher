# The tools that make the lists of the apt and dnf repositories. build.sh runs them.
FROM debian:13
RUN apt-get update && apt-get install -y --no-install-recommends apt-utils createrepo-c rpm-common && rm -rf /var/lib/apt/lists/*
