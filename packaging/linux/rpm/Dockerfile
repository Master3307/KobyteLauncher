FROM fedora:43

RUN dnf install -y rpm-build libappstream-glib desktop-file-utils && dnf clean all

COPY rpm/kobytelauncher.spec rpm/kobytelauncher _common/ /work/
