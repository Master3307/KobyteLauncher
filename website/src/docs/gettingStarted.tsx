// The documentation's first steps: installing, signing in and playing. The texts are in src/locales, see guide() in types.ts.
import { channels, siteUrl } from '../config';
import { Picture } from './Picture';
import { type Doc, guide } from './types';

const aptCommand = `sudo curl -o /etc/apt/sources.list.d/kobytelauncher.sources ${siteUrl}/files/apt/kobytelauncher.sources
sudo apt update
sudo apt install kobytelauncher`;
const dnfCommand = `sudo curl -o /etc/yum.repos.d/kobytelauncher.repo ${siteUrl}/files/rpm/kobytelauncher.repo
sudo dnf install kobytelauncher`;
const brewCommand = 'brew install --cask master3307/kobyte/kobytelauncher';
const scoopCommand = `scoop bucket add kobyte https://github.com/Master3307/homebrew-kobyte
scoop install kobyte/kobytelauncher`;
const wingetCommand = 'winget install Master3307.KobyteLauncher';
const java = 'https://adoptium.net/temurin/releases/?version=17';

export const gettingStarted: Doc[] = [
  guide('/docs/install', 'start', {
    download: (t) => (
      <>
        <p>{t('all-files-are-on-the-download', { download: '/download' })}</p>
        <p>{t('the-files-are-not-signed-for')}</p>
      </>
    ),
    windows: (t) => (
      <>
        <p>{t('setup-is-the-easy-way-run')}</p>
        <p>{t('portable-is-a-single-file-with', { java })}</p>
        <p>{t('if-windows-says-that-it-protected')}</p>
        {channels.winget && (
          <>
            <h3>{t('winget')}</h3>
            <p>{t('installs-the-setup-and-updates-it')}</p>
            <pre>
              <code>{wingetCommand}</code>
            </pre>
          </>
        )}
        {channels.taps && (
          <>
            <h3>{t('scoop')}</h3>
            <p>{t('installs-the-portable-file-and-keeps')}</p>
            <pre>
              <code>{scoopCommand}</code>
            </pre>
          </>
        )}
      </>
    ),
    macos: (t) => (
      <>
        <ol>
          <li>{t('install-java-17', { java })}</li>
          <li>{t('unpack-the-download-and-move-the')}</li>
          <li>{t('open-the-app-macos-says-that')}</li>
          <li>{t('open-the-system-settings-then')}</li>
        </ol>
        <p>{t('your-instances-are-saved-in-library')}</p>
        {channels.taps && (
          <>
            <h3>{t('homebrew')}</h3>
            <p>{t('installs-java-too-and-updates-the')}</p>
            <pre>
              <code>{brewCommand}</code>
            </pre>
          </>
        )}
      </>
    ),
    linux: (t) => (
      <>
        <h3>{t('any-distribution-appimage')}</h3>
        <p>{t('one-file-with-everything-in-it')}</p>
        <ol>
          <li>{t('download-the-appimage-file-and-put')}</li>
          <li>{t('allow-it-to-run-in-your')}</li>
          <li>{t('double-click-it')}</li>
        </ol>
        <p>{t('your-instances-are-saved-in-local')}</p>
        <h3>{t('debian-and-ubuntu')}</h3>
        <p>{t('download-the-deb-file-open-a')}</p>
        <pre>
          <code>{t.plain('sudo-apt-install-file-deb')}</code>
        </pre>
        {channels.packages && (
          <>
            <p>{t('or-add-our-repository-then-it')}</p>
            <pre>
              <code>{aptCommand}</code>
            </pre>
          </>
        )}
        <h3>{t('fedora-and-rhel')}</h3>
        <p>{t('do-the-same-with-the-rpm')}</p>
        <pre>
          <code>{t.plain('sudo-dnf-install-file-rpm')}</code>
        </pre>
        {channels.packages && (
          <>
            <p>{t('or-with-our-repository')}</p>
            <pre>
              <code>{dnfCommand}</code>
            </pre>
          </>
        )}
        <h3>{t('arch-linux-and-flathub')}</h3>
        <p>{t('there-is-no-package-in-the')}</p>
      </>
    ),
    jar: (t) => (
      <>
        <p>{t('install-java-17-put-the-file', { java })}</p>
        <pre>
          <code>{t.plain('java-jar-file-jar')}</code>
        </pre>
      </>
    ),
  }),
  guide('/docs/sign-in', 'start', {
    add: (t) => (
      <>
        <ol>
          <li>{t('open-the-accounts-tab-and-choose')}</li>
          <li>{t('choose-login-with-browser-or-open')}</li>
          <li>{t('sign-in-there-and-go-back')}</li>
        </ol>
        <p>{t('you-enter-your-password-only-on')}</p>
      </>
    ),
    more: (t) => <p>{t('add-each-account-the-same-way')}</p>,
    private: (t) => <p>{t('your-sign-in-is-saved-in')}</p>,
  }),
  guide('/docs/create-instance', 'start', {
    modpack: (t) => (
      <ol>
        <li>{t('open-the-add-pack-tab-and')}</li>
        <li>{t('choose-install-on-the-pack')}</li>
        <li>{t('pick-a-name-and-version-and')}</li>
      </ol>
    ),
    own: (t) => (
      <>
        <ol>
          <li>{t('open-the-add-pack-tab-choose')}</li>
          <li>{t('pick-a-minecraft-version')}</li>
          <li>{t('pick-a-loader-if-you-want')}</li>
          <li>{t('choose-create-instance')}</li>
        </ol>
        <Picture name="create" alt={t.plain('the-page-create-or-import-with')} />
      </>
    ),
  }),
  guide('/docs/mods', 'start', {
    add: (t) => (
      <>
        <ol>
          <li>{t('choose-add-mods-on-the-instance')}</li>
          <li>{t('pick-what-you-are-looking-for')}</li>
          <li>{t('choose-add-and-pick-a-version')}</li>
        </ol>
        <p>{t('mods-need-a-loader-and-most')}</p>
      </>
    ),
    manage: (t) => (
      <>
        <p>{t('choose-edit-mods-on-the-instance')}</p>
        <Picture name="edit-mods" alt={t.plain('the-window-edit-mods-a-list')} />
        <ul>
          <li>{t('check-for-updates-to-look-for')}</li>
          <li>{t('disable-to-switch-mods-off-without')}</li>
          <li>{t('remove-to-delete-them')}</li>
        </ul>
        <p>{t('make-a-backup-before-you-update')}</p>
      </>
    ),
    file: (t) => <p>{t('open-edit-mods-choose-add-files')}</p>,
  }),
  guide('/docs/play', 'start', {
    start: (t) => (
      <>
        <p>{t('open-the-instances-tab-and-choose')}</p>
        <Picture name="instances" alt={t.plain('the-instances-tab-with-three')} />
        <p>{t('you-cant-sign-in-yet-because')}</p>
      </>
    ),
    offline: (t) => <p>{t('open-the-menu-next-to-play')}</p>,
    'quick-play': (t) => <p>{t('choose-settings-on-the-instance')}</p>,
    crash: (t) => (
      <>
        <p>{t('choose-check-pack-on-the-instance')}</p>
        <p>{t('the-console-window-shows-what')}</p>
      </>
    ),
  }),
  guide('/docs/servers', 'start', {
    create: (t) => (
      <ul>
        <li>{t('with-a-modpack-open-the-add')}</li>
        <li>{t('without-a-modpack-open-the-add')}</li>
      </ul>
    ),
    start: (t) => (
      <>
        <ol>
          <li>{t('open-the-servers-tab-and-choose')}</li>
          <li>{t('the-first-time-the-server-stops', { eula: 'https://www.minecraft.net/en-us/eula' })}</li>
          <li>{t('if-you-agree-change-eula-false')}</li>
        </ol>
        <p>{t('to-stop-it-type-stop-in')}</p>
        <Picture name="servers" alt={t.plain('the-servers-tab-with-one-server')} />
      </>
    ),
    join: (t) => <p>{t('on-the-same-computer-use-the')}</p>,
  }),
];
