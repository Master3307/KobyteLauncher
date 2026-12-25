Name:           kobytelauncher
Version:        %{launcher_version}
Release:        1%{?dist}
Summary:        Sets up Minecraft modpacks and keeps each one separate

License:        GPL-3.0-or-later
URL:            https://github.com/Master3307/KobyteLauncher

BuildArch:      noarch

BuildRequires:  libappstream-glib
BuildRequires:  desktop-file-utils

Requires:       java >= 1:17
Requires:       xrandr
Provides:       kobytelauncher

%description
Sets up Minecraft modpacks and keeps each one separate.
Kobyte Launcher is a modified fork of ATLauncher.

%prep


%build

%check
appstream-util validate-relax --nonet %{buildroot}%{_metainfodir}/kobytelauncher.metainfo.xml
desktop-file-validate %{buildroot}/%{_datadir}/applications/kobytelauncher.desktop

%install
mkdir -p %{buildroot}/usr/bin
install -m 0755 kobytelauncher %{buildroot}/usr/bin/kobytelauncher

mkdir -p %{buildroot}/usr/share/java/kobytelauncher
install -m 0644 KobyteLauncher.jar %{buildroot}/usr/share/java/kobytelauncher/KobyteLauncher.jar

mkdir -p %{buildroot}/usr/share/pixmaps
install -m 0644 kobytelauncher.png %{buildroot}/usr/share/pixmaps/kobytelauncher.png

mkdir -p %{buildroot}/usr/share/icons/hicolor/scalable/apps
install -m 0644 kobytelauncher.svg %{buildroot}/usr/share/icons/hicolor/scalable/apps/kobytelauncher.svg

mkdir -p %{buildroot}/%{_datadir}/applications
install -m 0644 kobytelauncher.desktop %{buildroot}/%{_datadir}/applications/kobytelauncher.desktop

mkdir -p %{buildroot}/%{_metainfodir}
install -m 0644 kobytelauncher.metainfo.xml %{buildroot}/%{_metainfodir}/kobytelauncher.metainfo.xml

%files
/usr/bin/kobytelauncher
/usr/share/java/kobytelauncher
/usr/share/pixmaps/kobytelauncher.png
/usr/share/icons/hicolor/scalable/apps/kobytelauncher.svg
%{_datadir}/applications/kobytelauncher.desktop
%{_metainfodir}/kobytelauncher.metainfo.xml
