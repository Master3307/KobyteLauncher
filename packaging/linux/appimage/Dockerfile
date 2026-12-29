# Puts together one file with the launcher and Java that runs on most distributions without installing anything.
FROM debian:13
ARG VERSION
RUN apt-get update && apt-get install -y --no-install-recommends binutils squashfs-tools zsync && rm -rf /var/lib/apt/lists/*

# "x86_64" or "aarch64", and what Java calls it. Nothing for the other processor runs here, so one computer can build both.
ARG ARCH
ARG JAVA_ARCH

# Mounts the image when it is opened. It has its own FUSE library, so nobody has to install the old libfuse2.
ADD https://github.com/AppImage/type2-runtime/releases/download/20251108/runtime-$ARCH /work/
ADD https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2/OpenJDK21U-jre_${JAVA_ARCH}_linux_hotspot_21.0.13.1_2.tar.gz /work/java-$ARCH.tar.gz
COPY appimage/SHA256SUMS /work/
RUN cd /work && grep -- "-$ARCH" SHA256SUMS | sha256sum -c

# Tells AppImage managers where new versions are. "latest-all" also finds the early versions, which GitHub calls pre-releases.
RUN printf 'gh-releases-zsync|Master3307|KobyteLauncher|latest-all|KobyteLauncher-*-%s.AppImage.zsync' "$ARCH" > /work/update \
    && offset=$(readelf -SW "/work/runtime-$ARCH" | sed 's/^ *\[ *[0-9]*\] *//' | awk '$1 == ".upd_info" {print $4}') && test -n "$offset" \
    && dd if=/work/update of="/work/runtime-$ARCH" bs=1 seek=$((0x$offset)) conv=notrunc status=none

RUN mkdir -p /work/AppDir/usr/lib/java && tar -xzf /work/java-$ARCH.tar.gz -C /work/AppDir/usr/lib/java --strip-components=1

COPY appimage/AppRun /work/AppDir/AppRun
COPY _common/KobyteLauncher.jar /work/AppDir/usr/share/java/kobytelauncher/KobyteLauncher.jar
COPY _common/kobytelauncher.desktop /work/AppDir/kobytelauncher.desktop
COPY _common/kobytelauncher.png /work/AppDir/kobytelauncher.png
COPY _common/kobytelauncher.metainfo.xml /work/AppDir/usr/share/metainfo/kobytelauncher.metainfo.xml
COPY _common/kobytelauncher.svg /work/AppDir/usr/share/icons/hicolor/scalable/apps/kobytelauncher.svg

RUN cd /work/AppDir && chmod 0755 AppRun && ln -s kobytelauncher.png .DirIcon \
    && echo "X-AppImage-Version=$VERSION" >> kobytelauncher.desktop \
    && mksquashfs . /work/files -root-owned -noappend -no-progress -processors 2 -comp zstd -Xcompression-level 19 \
    && name="KobyteLauncher-$VERSION-$ARCH.AppImage" && mkdir /work/out && cd /work/out \
    && cat "/work/runtime-$ARCH" /work/files > "$name" && chmod 0755 "$name" \
    && zsyncmake -u "$name" -o "$name.zsync" "$name"
