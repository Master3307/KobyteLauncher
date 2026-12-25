FROM debian:13
ARG VERSION

COPY deb/control /work/kobytelauncher/DEBIAN/
COPY deb/kobytelauncher /work/kobytelauncher/usr/bin/kobytelauncher
COPY _common/KobyteLauncher.jar /work/kobytelauncher/usr/share/java/kobytelauncher/KobyteLauncher.jar
COPY _common/kobytelauncher.desktop /work/kobytelauncher/usr/share/applications/kobytelauncher.desktop
COPY _common/kobytelauncher.metainfo.xml /work/kobytelauncher/usr/share/metainfo/kobytelauncher.metainfo.xml
COPY _common/kobytelauncher.png /work/kobytelauncher/usr/share/pixmaps/kobytelauncher.png
COPY _common/kobytelauncher.svg /work/kobytelauncher/usr/share/icons/hicolor/scalable/apps/kobytelauncher.svg

RUN sed -i "s/@VERSION@/$VERSION/" /work/kobytelauncher/DEBIAN/control \
    && find /work -type f -exec chmod 0644 {} + \
    && chmod 0755 /work/kobytelauncher/usr/bin/kobytelauncher
