// The documentation's first steps: installing, signing in and playing. English and German are next to each other:
// change both together. Bold words are the launcher's own labels.
import { siteName } from '../config';
import type { Doc } from './types';

// Bold words are the launcher's own labels. German pages use the English ones, so check both when a label changes.
export const gettingStarted: Doc[] = [
  {
    path: '/docs/install',
    group: 'start',
    en: {
      title: 'Install the launcher',
      description: 'Pick the download for your system and follow the steps below.',
      sections: [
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
                first, because everything is saved next to it. You have to install Java 17 yourself.
              </p>
            </>
          ),
        },
        {
          id: 'macos',
          title: 'macOS',
          body: (
            <>
              <ol>
                <li>Install Java 17.</li>
                <li>Unpack the download and move the app to your Applications folder.</li>
                <li>Open the app.</li>
              </ol>
              <p>
                Your instances are saved in <code>~/Library/Application Support/.kobytelauncher</code>, not in the app. They
                stay when you replace it with a new version.
              </p>
            </>
          ),
        },
        {
          id: 'linux',
          title: 'Linux',
          body: (
            <>
              <h3>Debian and Ubuntu</h3>
              <p>
                Download the .deb file, open a terminal in that folder and run this with the name of your file. It
                installs Java too.
              </p>
              <pre>
                <code>sudo apt install ./FILE.deb</code>
              </pre>
              <h3>Fedora and RHEL</h3>
              <p>Do the same with the .rpm file:</p>
              <pre>
                <code>sudo dnf install ./FILE.rpm</code>
              </pre>
              <h3>Arch Linux</h3>
              <p>
                There will be two AUR packages. One builds the launcher on your computer, the other uses the finished
                file and installs faster.
              </p>
              <h3>Flathub</h3>
              <p>Works on most distributions. You can install it from your software centre.</p>
            </>
          ),
        },
        {
          id: 'jar',
          title: 'Jar file, for any system',
          body: (
            <>
              <p>Install Java 17, put the file in an empty folder of its own and start it there:</p>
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
                leeren Ordner, denn alles wird daneben gespeichert. Java 17 musst du selbst installieren.
              </p>
            </>
          ),
        },
        {
          id: 'macos',
          title: 'macOS',
          body: (
            <>
              <ol>
                <li>Installiere Java 17.</li>
                <li>Entpacke den Download und zieh die App in den Ordner „Programme“.</li>
                <li>Öffne die App.</li>
              </ol>
              <p>
                Deine Instanzen liegen in <code>~/Library/Application Support/.kobytelauncher</code>, nicht in der App. Sie
                bleiben also da, wenn du sie durch eine neue Version ersetzt.
              </p>
            </>
          ),
        },
        {
          id: 'linux',
          title: 'Linux',
          body: (
            <>
              <h3>Debian und Ubuntu</h3>
              <p>
                Lade die .deb-Datei herunter, öffne in dem Ordner ein Terminal und führe das mit dem Namen deiner Datei
                aus. Java wird mitinstalliert.
              </p>
              <pre>
                <code>sudo apt install ./DATEI.deb</code>
              </pre>
              <h3>Fedora und RHEL</h3>
              <p>Genauso mit der .rpm-Datei:</p>
              <pre>
                <code>sudo dnf install ./DATEI.rpm</code>
              </pre>
              <h3>Arch Linux</h3>
              <p>
                Es wird zwei AUR-Pakete geben. Eines baut den Launcher auf deinem Computer, das andere nimmt die fertige
                Datei und ist schneller installiert.
              </p>
              <h3>Flathub</h3>
              <p>Läuft auf den meisten Distributionen. Du kannst es über deine Softwareverwaltung installieren.</p>
            </>
          ),
        },
        {
          id: 'jar',
          title: 'Jar-Datei, für jedes System',
          body: (
            <>
              <p>Installiere Java 17, leg die Datei in einen eigenen leeren Ordner und starte sie dort:</p>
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
                Open the <strong>Add Pack</strong> tab and search for a pack.
              </li>
              <li>
                Choose <strong>New Instance</strong> on the pack. On some packs the button is called{' '}
                <strong>Install</strong>.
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
                Öffne den Tab <strong>Add Pack</strong> und such nach einem Modpack.
              </li>
              <li>
                Wähle beim Modpack <strong>New Instance</strong>. Bei manchen heißt der Knopf <strong>Install</strong>.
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
            <p>
              Open the <strong>Instances</strong> tab and choose <strong>Play</strong>. The first start can take a
              while, because Minecraft’s own files are downloaded.
            </p>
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
            <p>
              Öffne den Tab <strong>Instances</strong> und wähle <strong>Play</strong>. Der erste Start kann etwas
              dauern, weil die Dateien von Minecraft geladen werden.
            </p>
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
