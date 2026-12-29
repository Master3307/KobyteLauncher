// The documentation's first steps: installing, signing in and playing. English and German are next to each other:
// change both together. Bold words are the launcher's own labels.
import { channels, siteName, siteUrl } from '../config';
import { Picture } from './Picture';
import type { Doc } from './types';

// Bold words are the launcher's own labels. German pages use the English ones, so check both when a label changes.
const aptCommand = `sudo curl -o /etc/apt/sources.list.d/kobytelauncher.sources ${siteUrl}/files/apt/kobytelauncher.sources
sudo apt update
sudo apt install kobytelauncher`;
const dnfCommand = `sudo curl -o /etc/yum.repos.d/kobytelauncher.repo ${siteUrl}/files/rpm/kobytelauncher.repo
sudo dnf install kobytelauncher`;
const brewCommand = 'brew install --cask master3307/kobyte/kobytelauncher';
const scoopCommand = `scoop bucket add kobyte https://github.com/Master3307/homebrew-kobyte
scoop install kobyte/kobytelauncher`;
const wingetCommand = 'winget install Master3307.KobyteLauncher';

export const gettingStarted: Doc[] = [
  {
    path: '/docs/install',
    group: 'start',
    en: {
      title: 'Install the launcher',
      description: 'Pick the download for your system and follow the steps below.',
      sections: [
        {
          id: 'download',
          title: 'Download it',
          body: (
            <>
              <p>
                All files are on the <a href="/download">download page</a>. If you are not sure which one you need: take the
                setup on Windows, the .zip on macOS and the AppImage on Linux.
              </p>
              <p>
                The files are not signed for Windows and macOS, because the certificates cost money every year. So both
                systems warn you the first time. How to open them anyway is written below. Only do that with files from our
                download page.
              </p>
            </>
          ),
        },
        {
          id: 'windows',
          title: 'Windows',
          body: (
            <>
              <p>
                <strong>Setup</strong> is the easy way. Run the file and follow the steps. It also downloads Java for
                you.
              </p>
              <p>
                <strong>Portable</strong> is a single file with no installation. Put it in an empty folder of its own
                first, because everything is saved next to it. You have to install <a href="https://adoptium.net/temurin/releases/?version=17">Java 17</a> yourself.
              </p>
              <p>
                If Windows says that it protected your PC, choose “More info” and then “Run anyway”.
              </p>
              {channels.winget && (
                <>
                  <h3>winget</h3>
                  <p>Installs the setup and updates it with your other programs:</p>
                  <pre>
                    <code>{wingetCommand}</code>
                  </pre>
                </>
              )}
              {channels.taps && (
                <>
                  <h3>Scoop</h3>
                  <p>Installs the portable file and keeps your instances when it updates:</p>
                  <pre>
                    <code>{scoopCommand}</code>
                  </pre>
                </>
              )}
            </>
          ),
        },
        {
          id: 'macos',
          title: 'macOS',
          body: (
            <>
              <ol>
                <li>Install <a href="https://adoptium.net/temurin/releases/?version=17">Java 17</a>.</li>
                <li>Unpack the download and move the app to your Applications folder.</li>
                <li>Open the app. macOS says that it can’t check it and doesn’t open it.</li>
                <li>
                  Open the System Settings, then “Privacy &amp; Security”, scroll down and choose “Open Anyway”. This is only
                  needed once.
                </li>
              </ol>
              <p>
                Your instances are saved in <code>~/Library/Application Support/.kobytelauncher</code>, not in the app. They
                stay when you replace it with a new version.
              </p>
              {channels.taps && (
                <>
                  <h3>Homebrew</h3>
                  <p>Installs Java too, and updates the app with your other ones:</p>
                  <pre>
                    <code>{brewCommand}</code>
                  </pre>
                </>
              )}
            </>
          ),
        },
        {
          id: 'linux',
          title: 'Linux',
          body: (
            <>
              <h3>Any distribution: AppImage</h3>
              <p>
                One file with everything in it, Java too. Nothing gets installed. There is one for computers with a 64-bit
                Intel or AMD processor and one for ARM64, like the Raspberry Pi 5.
              </p>
              <ol>
                <li>Download the .AppImage file and put it where you want to keep it.</li>
                <li>
                  Allow it to run: in your file manager under “Properties”, or with <code>chmod +x FILE.AppImage</code>.
                </li>
                <li>Double-click it.</li>
              </ol>
              <p>
                Your instances are saved in <code>~/.local/share/kobytelauncher</code>, the same folder the other Linux
                packages use. The launcher tells you when there is a new version. Then download the new file and delete the
                old one. AppImage managers like Gear Lever can do that for you, and with AppMan you can install it with{' '}
                <code>appman -e Master3307/KobyteLauncher kobytelauncher</code>. If nothing opens, start it in a terminal with <code>--appimage-extract-and-run</code> behind its
                name.
              </p>
              <h3>Debian and Ubuntu</h3>
              <p>
                Download the .deb file, open a terminal in that folder and run this with the name of your file. It
                installs Java too.
              </p>
              <pre>
                <code>sudo apt install ./FILE.deb</code>
              </pre>
              {channels.packages && (
                <>
                  <p>Or add our repository, then it updates with the rest of your system:</p>
                  <pre>
                    <code>{aptCommand}</code>
                  </pre>
                </>
              )}
              <h3>Fedora and RHEL</h3>
              <p>Do the same with the .rpm file:</p>
              <pre>
                <code>sudo dnf install ./FILE.rpm</code>
              </pre>
              {channels.packages && (
                <>
                  <p>Or with our repository:</p>
                  <pre>
                    <code>{dnfCommand}</code>
                  </pre>
                </>
              )}
              <h3>Arch Linux and Flathub</h3>
              <p>There is no package in the AUR or on Flathub yet. Use the AppImage until then.</p>
            </>
          ),
        },
        {
          id: 'jar',
          title: 'Jar file, for any system',
          body: (
            <>
              <p>
                Install <a href="https://adoptium.net/temurin/releases/?version=17">Java 17</a>, put the
                file in an empty folder of its own and start it there:
              </p>
              <pre>
                <code>java -jar FILE.jar</code>
              </pre>
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Launcher installieren',
      description: 'Wähle den Download für dein System und folge den Schritten.',
      sections: [
        {
          id: 'download',
          title: 'Herunterladen',
          body: (
            <>
              <p>
                Alle Dateien findest du auf der <a href="/de/download">Download-Seite</a>. Wenn du nicht weißt, welche du
                brauchst: Nimm das Setup für Windows, die .zip-Datei für macOS und das AppImage für Linux.
              </p>
              <p>
                Die Dateien sind für Windows und macOS nicht signiert, weil die Zertifikate jedes Jahr Geld kosten. Beide
                Systeme warnen dich deshalb beim ersten Mal. Unten steht, wie du sie trotzdem öffnest. Mach das nur bei
                Dateien von unserer Download-Seite.
              </p>
            </>
          ),
        },
        {
          id: 'windows',
          title: 'Windows',
          body: (
            <>
              <p>
                <strong>Setup</strong> ist der einfache Weg. Starte die Datei und folge den Schritten. Java wird dabei
                gleich mit heruntergeladen.
              </p>
              <p>
                <strong>Portable</strong> ist eine einzelne Datei ohne Installation. Leg sie zuerst in einen eigenen
                leeren Ordner, denn alles wird daneben gespeichert. <a href="https://adoptium.net/temurin/releases/?version=17">Java 17</a> musst
                du selbst installieren.
              </p>
              <p>
                Wenn Windows meldet, dass es deinen PC geschützt hat, wähle „Weitere Informationen“ und dann „Trotzdem
                ausführen“.
              </p>
              {channels.winget && (
                <>
                  <h3>winget</h3>
                  <p>Installiert das Setup und aktualisiert es zusammen mit deinen anderen Programmen:</p>
                  <pre>
                    <code>{wingetCommand}</code>
                  </pre>
                </>
              )}
              {channels.taps && (
                <>
                  <h3>Scoop</h3>
                  <p>Installiert die portable Datei und behält deine Instanzen bei Updates:</p>
                  <pre>
                    <code>{scoopCommand}</code>
                  </pre>
                </>
              )}
            </>
          ),
        },
        {
          id: 'macos',
          title: 'macOS',
          body: (
            <>
              <ol>
                <li>Installiere <a href="https://adoptium.net/temurin/releases/?version=17">Java 17</a>.</li>
                <li>Entpacke den Download und zieh die App in den Ordner „Programme“.</li>
                <li>Öffne die App. macOS meldet, dass es sie nicht prüfen kann, und öffnet sie nicht.</li>
                <li>
                  Öffne die Systemeinstellungen, dann „Datenschutz &amp; Sicherheit“, scrolle nach unten und wähle „Dennoch
                  öffnen“. Das ist nur einmal nötig.
                </li>
              </ol>
              <p>
                Deine Instanzen liegen in <code>~/Library/Application Support/.kobytelauncher</code>, nicht in der App. Sie
                bleiben also da, wenn du sie durch eine neue Version ersetzt.
              </p>
              {channels.taps && (
                <>
                  <h3>Homebrew</h3>
                  <p>Installiert auch Java und aktualisiert die App zusammen mit deinen anderen:</p>
                  <pre>
                    <code>{brewCommand}</code>
                  </pre>
                </>
              )}
            </>
          ),
        },
        {
          id: 'linux',
          title: 'Linux',
          body: (
            <>
              <h3>Jede Distribution: AppImage</h3>
              <p>
                Eine Datei, in der alles steckt, auch Java. Installiert wird nichts. Es gibt eine für Computer mit einem
                64-Bit-Prozessor von Intel oder AMD und eine für ARM64, zum Beispiel für den Raspberry Pi 5.
              </p>
              <ol>
                <li>Lade die .AppImage-Datei herunter und lege sie dorthin, wo sie bleiben soll.</li>
                <li>
                  Erlaube, sie auszuführen: im Dateimanager unter „Eigenschaften“ oder mit{' '}
                  <code>chmod +x DATEI.AppImage</code>.
                </li>
                <li>Öffne sie mit einem Doppelklick.</li>
              </ol>
              <p>
                Deine Instanzen liegen in <code>~/.local/share/kobytelauncher</code>, im selben Ordner wie bei den anderen
                Linux-Paketen. Der Launcher sagt dir, wenn es eine neue Version gibt. Lade dann die neue Datei herunter und
                lösche die alte. Programme wie Gear Lever nehmen dir das ab, und mit AppMan installierst du ihn mit{' '}
                <code>appman -e Master3307/KobyteLauncher kobytelauncher</code>. Wenn sich nichts öffnet, starte sie im Terminal mit{' '}
                <code>--appimage-extract-and-run</code> hinter ihrem Namen.
              </p>
              <h3>Debian und Ubuntu</h3>
              <p>
                Lade die .deb-Datei herunter, öffne in dem Ordner ein Terminal und führe das mit dem Namen deiner Datei
                aus. Java wird mitinstalliert.
              </p>
              <pre>
                <code>sudo apt install ./DATEI.deb</code>
              </pre>
              {channels.packages && (
                <>
                  <p>Oder füge unsere Paketquelle hinzu, dann wird er mit dem Rest deines Systems aktualisiert:</p>
                  <pre>
                    <code>{aptCommand}</code>
                  </pre>
                </>
              )}
              <h3>Fedora und RHEL</h3>
              <p>Genauso mit der .rpm-Datei:</p>
              <pre>
                <code>sudo dnf install ./DATEI.rpm</code>
              </pre>
              {channels.packages && (
                <>
                  <p>Oder mit unserer Paketquelle:</p>
                  <pre>
                    <code>{dnfCommand}</code>
                  </pre>
                </>
              )}
              <h3>Arch Linux und Flathub</h3>
              <p>Im AUR und auf Flathub gibt es noch kein Paket. Nimm bis dahin das AppImage.</p>
            </>
          ),
        },
        {
          id: 'jar',
          title: 'Jar-Datei, für jedes System',
          body: (
            <>
              <p>
                Installiere <a href="https://adoptium.net/temurin/releases/?version=17">Java 17</a>, leg die
                Datei in einen eigenen leeren Ordner und starte sie dort:
              </p>
              <pre>
                <code>java -jar DATEI.jar</code>
              </pre>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/sign-in',
    group: 'start',
    en: {
      title: 'Sign in',
      description: 'You need a Microsoft account that owns Minecraft: Java Edition.',
      sections: [
        {
          id: 'add',
          title: 'Add your account',
          body: (
            <>
              <ol>
                <li>
                  Open the <strong>Accounts</strong> tab and choose <strong>Sign In with Microsoft</strong>.
                </li>
                <li>
                  Choose <strong>Login with Browser</strong>, or <strong>Open Link &amp; Copy Code</strong> to enter a
                  code on Microsoft’s website.
                </li>
                <li>Sign in there and go back to the launcher.</li>
              </ol>
              <p>You enter your password only on Microsoft’s website. {siteName} never sees it.</p>
            </>
          ),
        },
        {
          id: 'more',
          title: 'Use several accounts',
          body: (
            <p>
              Add each account the same way. To switch, pick one from the list at the bottom of the window. It is the
              one you play with next.
            </p>
          ),
        },
        {
          id: 'private',
          title: 'Keep your account safe',
          body: (
            <p>
              Your sign-in is saved in <code>configs/accounts.json</code>. Never send this file to anyone, because it
              gives access to your Minecraft account.
            </p>
          ),
        },
      ],
    },
    de: {
      title: 'Anmelden',
      description: 'Du brauchst ein Microsoft-Konto, dem Minecraft: Java Edition gehört.',
      sections: [
        {
          id: 'add',
          title: 'Konto hinzufügen',
          body: (
            <>
              <ol>
                <li>
                  Öffne den Tab <strong>Accounts</strong> und wähle <strong>Sign In with Microsoft</strong>.
                </li>
                <li>
                  Wähle <strong>Login with Browser</strong>, oder <strong>Open Link &amp; Copy Code</strong>, um einen
                  Code auf der Website von Microsoft einzugeben.
                </li>
                <li>Melde dich dort an und geh zurück zum Launcher.</li>
              </ol>
              <p>Dein Passwort gibst du nur auf der Website von Microsoft ein. {siteName} sieht es nie.</p>
            </>
          ),
        },
        {
          id: 'more',
          title: 'Mehrere Konten nutzen',
          body: (
            <p>
              Füge jedes Konto auf dieselbe Weise hinzu. Zum Wechseln wählst du eins aus der Liste unten im Fenster. Mit
              diesem spielst du als Nächstes.
            </p>
          ),
        },
        {
          id: 'private',
          title: 'Konto schützen',
          body: (
            <p>
              Deine Anmeldung liegt in <code>configs/accounts.json</code>. Schick diese Datei nie an andere, denn sie
              gibt Zugriff auf dein Minecraft-Konto.
            </p>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/create-instance',
    group: 'start',
    en: {
      title: 'Create an instance',
      description: 'An instance is one separate copy of Minecraft with its own mods, worlds and settings.',
      sections: [
        {
          id: 'modpack',
          title: 'Install a modpack',
          body: (
            <ol>
              <li>
                Open the <strong>Add Pack</strong> tab and choose <strong>Search All</strong> or one service.
              </li>
              <li>
                Choose <strong>Install</strong> on the pack.
              </li>
              <li>
                Pick a name and version and choose <strong>Install</strong>.
              </li>
            </ol>
          ),
        },
        {
          id: 'own',
          title: 'Make your own',
          body: (
            <>
              <ol>
                <li>
                  Open the <strong>Add Pack</strong> tab, choose <strong>Create Or Import</strong> and enter a name.
                </li>
                <li>Pick a Minecraft version.</li>
                <li>
                  Pick a loader if you want mods, for example Fabric or NeoForge. Choose <strong>None</strong> to play
                  without mods.
                </li>
                <li>
                  Choose <strong>Create Instance</strong>.
                </li>
              </ol>
              <Picture name="create" alt="The page Create Or Import with the list of Minecraft versions, the loader and the button Create Instance." />
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Instanz erstellen',
      description: 'Eine Instanz ist ein eigenes Minecraft mit eigenen Mods, Welten und Einstellungen.',
      sections: [
        {
          id: 'modpack',
          title: 'Ein Modpack installieren',
          body: (
            <ol>
              <li>
                Öffne den Tab <strong>Add Pack</strong> und wähle <strong>Search All</strong> oder einen Dienst.
              </li>
              <li>
                Wähle beim Modpack <strong>Install</strong>.
              </li>
              <li>
                Wähle Name und Version und dann <strong>Install</strong>.
              </li>
            </ol>
          ),
        },
        {
          id: 'own',
          title: 'Selbst zusammenstellen',
          body: (
            <>
              <ol>
                <li>
                  Öffne den Tab <strong>Add Pack</strong>, wähle <strong>Create Or Import</strong> und gib einen Namen ein.
                </li>
                <li>Wähle eine Minecraft-Version.</li>
                <li>
                  Wähle einen Loader, wenn du Mods willst, zum Beispiel Fabric oder NeoForge. Mit <strong>None</strong>{' '}
                  spielst du ohne Mods.
                </li>
                <li>
                  Wähle <strong>Create Instance</strong>.
                </li>
              </ol>
              <Picture name="create" alt="Die Seite „Create Or Import“ mit der Liste der Minecraft-Versionen, dem Loader und dem Knopf „Create Instance“." />
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/mods',
    group: 'start',
    en: {
      title: 'Mods, resource packs and shaders',
      description: 'Add things to an instance, update them, or switch them off.',
      sections: [
        {
          id: 'add',
          title: 'Add something',
          body: (
            <>
              <ol>
                <li>
                  Choose <strong>Add Mods</strong> on the instance.
                </li>
                <li>Pick what you are looking for, such as mods, resource packs or shaders, and search.</li>
                <li>
                  Choose <strong>Add</strong> and pick a version.
                </li>
              </ol>
              <p>Mods need a loader, and most shaders need a shader mod such as Iris.</p>
            </>
          ),
        },
        {
          id: 'manage',
          title: 'Update, switch off or remove',
          body: (
            <>
              <p>
                Choose <strong>Edit Mods</strong> on the instance. The check mark in the column <strong>Enabled</strong> switches a
                mod on or off. To change several at once, tick the boxes on the left and choose:
              </p>
              <Picture name="edit-mods" alt="The window Edit Mods: a list of six mods with their versions, and one of them is switched off." />
              <ul>
                <li>
                  <strong>Check For Updates</strong> to look for newer versions. The launcher only picks versions that
                  work together, and says why it leaves one out
                </li>
                <li>
                  <strong>Disable</strong> to switch mods off without deleting them
                </li>
                <li>
                  <strong>Remove</strong> to delete them
                </li>
              </ul>
              <p>Make a backup before you update or remove mods. A world can break when a mod it uses is missing.</p>
            </>
          ),
        },
        {
          id: 'file',
          title: 'Add a file you already have',
          body: (
            <p>
              Open <strong>Edit Mods</strong>, choose <strong>Add Files</strong> and pick the files, or drop them on the
              window. <strong>Share Mods</strong> saves the mods as one file for others, and <strong>Add From Pack</strong>{' '}
              adds the mods of such a file. Only use files from people you trust, because a mod can do anything on your
              computer that you can.
            </p>
          ),
        },
      ],
    },
    de: {
      title: 'Mods, Ressourcenpakete und Shader',
      description: 'Erweitere eine Instanz, aktualisiere Mods oder schalte sie aus.',
      sections: [
        {
          id: 'add',
          title: 'Etwas hinzufügen',
          body: (
            <>
              <ol>
                <li>
                  Wähle bei der Instanz <strong>Add Mods</strong>.
                </li>
                <li>Wähle, was du suchst, zum Beispiel Mods, Ressourcenpakete oder Shader, und such danach.</li>
                <li>
                  Wähle <strong>Add</strong> und dann eine Version.
                </li>
              </ol>
              <p>Mods brauchen einen Loader, und die meisten Shader brauchen eine Shader-Mod wie Iris.</p>
            </>
          ),
        },
        {
          id: 'manage',
          title: 'Aktualisieren, ausschalten oder entfernen',
          body: (
            <>
              <p>
                Wähle bei der Instanz <strong>Edit Mods</strong>. Das Häkchen in der Spalte <strong>Enabled</strong> schaltet eine
                Mod an oder aus. Für mehrere auf einmal hakst du links die Kästchen an und wählst:
              </p>
              <Picture name="edit-mods" alt="Das Fenster „Edit Mods“: eine Liste von sechs Mods mit ihren Versionen, eine davon ist ausgeschaltet." />
              <ul>
                <li>
                  <strong>Check For Updates</strong>, um nach neueren Versionen zu suchen. Der Launcher nimmt nur
                  Versionen, die zusammenpassen, und sagt, warum er eine auslässt
                </li>
                <li>
                  <strong>Disable</strong>, um Mods auszuschalten, ohne sie zu löschen
                </li>
                <li>
                  <strong>Remove</strong>, um sie zu löschen
                </li>
              </ul>
              <p>
                Mach vorher eine Sicherung. Eine Welt kann kaputtgehen, wenn eine Mod fehlt, die sie benutzt.
              </p>
            </>
          ),
        },
        {
          id: 'file',
          title: 'Eine vorhandene Datei hinzufügen',
          body: (
            <p>
              Öffne <strong>Edit Mods</strong>, wähle <strong>Add Files</strong> und such die Dateien aus, oder zieh sie auf
              das Fenster. <strong>Share Mods</strong> speichert die Mods als eine Datei für andere, und{' '}
              <strong>Add From Pack</strong> fügt die Mods aus so einer Datei hinzu. Nimm nur Dateien von Leuten, denen du
              vertraust, denn eine Mod kann auf deinem Computer alles tun, was du auch kannst.
            </p>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/play',
    group: 'start',
    en: {
      title: 'Play',
      description: 'Start an instance, with or without an internet connection.',
      sections: [
        {
          id: 'start',
          title: 'Start Minecraft',
          body: (
            <>
              <p>
                Open the <strong>Instances</strong> tab and choose <strong>Play</strong>. The first start can take a
                while, because Minecraft’s own files are downloaded.
              </p>
              <Picture name="instances" alt="The Instances tab with three instances. Each has the buttons Play, Edit Mods, Add Mods, Edit Instance, Backup and Export." />
              <p>
                You can’t sign in yet, because Mojang has to approve it first. Until then, instances you already have in
                ATLauncher are shown below under <strong>From ATLauncher</strong>. <strong>Play</strong> lets ATLauncher start
                them, with the account you use there.
              </p>
            </>
          ),
        },
        {
          id: 'offline',
          title: 'Play offline',
          body: (
            <p>
              Open the menu next to <strong>Play</strong> and choose <strong>Play Offline</strong>. Start the instance
              online once before, so all files are there. Most online servers won’t let you join like this.
            </p>
          ),
        },
        {
          id: 'quick-play',
          title: 'Go straight into a world or server',
          body: (
            <p>
              Choose <strong>Settings</strong> on the instance. Under <strong>Quick Play Type</strong> you can set a
              world, a server or a Realm that opens right after the start. This needs a Minecraft version that supports
              it.
            </p>
          ),
        },
        {
          id: 'crash',
          title: 'If the game crashes',
          body: (
            <>
              <p>
                Choose <strong>Check Pack</strong> on the instance. It looks for missing and doubled mods, broken settings
                and damaged files, and <strong>Fix All</strong> repairs what it can. <strong>Change Keys</strong> finds keys that
                several mods use.
              </p>
              <p>
                The console window shows what happened. <strong>Copy Log</strong> copies the text.{' '}
                <strong>Upload Log</strong> puts it on a public website, so read it first and don’t upload anything
                private.
              </p>
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Spielen',
      description: 'Starte eine Instanz, mit oder ohne Internet.',
      sections: [
        {
          id: 'start',
          title: 'Minecraft starten',
          body: (
            <>
              <p>
                Öffne den Tab <strong>Instances</strong> und wähle <strong>Play</strong>. Der erste Start kann etwas
                dauern, weil die Dateien von Minecraft geladen werden.
              </p>
              <Picture name="instances" alt="Der Tab „Instances“ mit drei Instanzen. Jede hat die Knöpfe Play, Edit Mods, Add Mods, Edit Instance, Backup und Export." />
              <p>
                Anmelden kannst du dich noch nicht, weil Mojang das erst genehmigen muss. Bis dahin stehen Instanzen, die du
                schon in ATLauncher hast, darunter bei <strong>From ATLauncher</strong>. Mit <strong>Play</strong> startet
                ATLauncher sie, mit dem Konto, das du dort benutzt.
              </p>
            </>
          ),
        },
        {
          id: 'offline',
          title: 'Ohne Internet spielen',
          body: (
            <p>
              Öffne das Menü neben <strong>Play</strong> und wähle <strong>Play Offline</strong>. Starte die Instanz
              vorher einmal mit Internet, damit alle Dateien da sind. Auf die meisten Online-Server kommst du so nicht.
            </p>
          ),
        },
        {
          id: 'quick-play',
          title: 'Direkt in eine Welt oder auf einen Server',
          body: (
            <p>
              Wähle bei der Instanz <strong>Settings</strong>. Unter <strong>Quick Play Type</strong> kannst du eine
              Welt, einen Server oder ein Realm festlegen, das nach dem Start gleich aufgeht. Das geht nur mit
              Minecraft-Versionen, die es unterstützen.
            </p>
          ),
        },
        {
          id: 'crash',
          title: 'Wenn das Spiel abstürzt',
          body: (
            <>
              <p>
                Wähle bei der Instanz <strong>Check Pack</strong>. Das sucht fehlende und doppelte Mods, kaputte Einstellungen
                und beschädigte Dateien, und <strong>Fix All</strong> repariert, was geht. <strong>Change Keys</strong> findet
                Tasten, die mehrere Mods benutzen.
              </p>
              <p>
                Das Konsolenfenster zeigt, was passiert ist. <strong>Copy Log</strong> kopiert den Text.{' '}
                <strong>Upload Log</strong> stellt ihn auf eine öffentliche Website. Lies ihn also vorher und lade nichts
                Privates hoch.
              </p>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/servers',
    group: 'start',
    en: {
      title: 'Run a server',
      description: 'Set up a Minecraft server on your own computer and play with friends.',
      sections: [
        {
          id: 'create',
          title: 'Create the server',
          body: (
            <ul>
              <li>
                <strong>With a modpack:</strong> open the <strong>Add Pack</strong> tab and choose{' '}
                <strong>Create Server</strong> on the pack. Not every pack has this.
              </li>
              <li>
                <strong>Without a modpack:</strong> open the <strong>Add Pack</strong> tab, choose{' '}
                <strong>Create Or Import</strong>, pick the version and loader, and choose <strong>Create Server</strong>. Paper and Purpur are for plugins and only work for
                servers.
              </li>
            </ul>
          ),
        },
        {
          id: 'start',
          title: 'Start it',
          body: (
            <>
              <ol>
                <li>
                  Open the <strong>Servers</strong> tab and choose <strong>Launch</strong>.
                </li>
                <li>
                  The first time, the server stops by itself. Choose <strong>Open Folder</strong>, open{' '}
                  <code>eula.txt</code> and read <a href="https://www.minecraft.net/en-us/eula">Mojang’s rules</a>.
                </li>
                <li>
                  If you agree, change <code>eula=false</code> to <code>eula=true</code>, save the file and launch the
                  server again.
                </li>
              </ol>
              <p>
                To stop it, type <code>stop</code> in the server window. Closing the window can damage the world.
              </p>
              <Picture name="servers" alt="The Servers tab with one server and its button Launch." />
            </>
          ),
        },
        {
          id: 'join',
          title: 'Join it',
          body: (
            <p>
              On the same computer, use the address <code>localhost</code>. In your home network, use the local address
              of the computer the server runs on. Friends outside your network can only join if you open port 25565 in
              your router. Turn on the whitelist first, so only people you know get in.
            </p>
          ),
        },
      ],
    },
    de: {
      title: 'Einen Server betreiben',
      description: 'Richte auf deinem eigenen Computer einen Minecraft-Server ein und spiel mit Freunden.',
      sections: [
        {
          id: 'create',
          title: 'Server erstellen',
          body: (
            <ul>
              <li>
                <strong>Mit Modpack:</strong> Öffne den Tab <strong>Add Pack</strong> und wähle beim Modpack{' '}
                <strong>Create Server</strong>. Das gibt es nicht bei jedem.
              </li>
              <li>
                <strong>Ohne Modpack:</strong> Öffne den Tab <strong>Add Pack</strong>, wähle <strong>Create Or Import</strong>,
                Version und Loader und dann <strong>Create Server</strong>. Paper und Purpur sind für Plugins und gehen nur bei Servern.
              </li>
            </ul>
          ),
        },
        {
          id: 'start',
          title: 'Server starten',
          body: (
            <>
              <ol>
                <li>
                  Öffne den Tab <strong>Servers</strong> und wähle <strong>Launch</strong>.
                </li>
                <li>
                  Beim ersten Mal hört der Server von selbst wieder auf. Wähle <strong>Open Folder</strong>, öffne{' '}
                  <code>eula.txt</code> und lies die <a href="https://www.minecraft.net/en-us/eula">Regeln von Mojang</a>.
                </li>
                <li>
                  Wenn du einverstanden bist, ändere <code>eula=false</code> in <code>eula=true</code>, speichere die
                  Datei und starte den Server noch einmal.
                </li>
              </ol>
              <p>
                Zum Beenden tippst du <code>stop</code> in das Serverfenster. Wenn du das Fenster einfach schließt, kann
                die Welt beschädigt werden.
              </p>
              <Picture name="servers" alt="Der Tab „Servers“ mit einem Server und seinem Knopf „Launch“." />
            </>
          ),
        },
        {
          id: 'join',
          title: 'Dem Server beitreten',
          body: (
            <p>
              Am selben Computer nimmst du die Adresse <code>localhost</code>. Im Heimnetz nimmst du die lokale Adresse
              des Computers, auf dem der Server läuft. Freunde außerhalb kommen nur darauf, wenn du im Router den Port
              25565 öffnest. Schalte vorher die Whitelist ein, damit nur Leute hereinkommen, die du kennst.
            </p>
          ),
        },
      ],
    },
  },
];
