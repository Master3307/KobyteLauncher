// The documentation's guides, for people who have the launcher already. English and German are next to each other:
// change both together. Bold words are the launcher's own labels.
import type { Doc } from './types';

const primeRun = (
  <pre>
    <code>prime-run %command%</code>
  </pre>
);

export const guides: Doc[] = [
  {
    path: '/docs/skins',
    group: 'guides',
    en: {
      title: 'Change your skin',
      description: 'Upload a new skin for your Minecraft account from inside the launcher.',
      sections: [
        {
          id: 'steps',
          title: 'Upload a skin',
          body: (
            <>
              <ol>
                <li>
                  Open the <strong>Accounts</strong> tab and choose your account.
                </li>
                <li>
                  Right-click the picture of your character and choose <strong>Change Skin</strong>.
                </li>
                <li>
                  Pick a .png file, choose <strong>Classic</strong> for wide arms or <strong>Slim</strong> for thin arms,
                  and choose <strong>Upload</strong>.
                </li>
              </ol>
              <p>
                The new skin is used everywhere you play with this account. If the launcher still shows the old one,
                right-click again and choose <strong>Reload Skin</strong>.
              </p>
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Skin ändern',
      description: 'Lade direkt im Launcher einen neuen Skin für dein Minecraft-Konto hoch.',
      sections: [
        {
          id: 'steps',
          title: 'Einen Skin hochladen',
          body: (
            <>
              <ol>
                <li>
                  Öffne den Tab <strong>Accounts</strong> und wähle dein Konto.
                </li>
                <li>
                  Klick mit der rechten Maustaste auf das Bild deiner Figur und wähle <strong>Change Skin</strong>.
                </li>
                <li>
                  Such eine .png-Datei aus, wähle <strong>Classic</strong> für breite oder <strong>Slim</strong> für
                  schmale Arme und dann <strong>Upload</strong>.
                </li>
              </ol>
              <p>
                Der neue Skin gilt überall, wo du mit diesem Konto spielst. Zeigt der Launcher noch den alten, klick
                noch einmal mit rechts und wähle <strong>Reload Skin</strong>.
              </p>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/import-export',
    group: 'guides',
    en: {
      title: 'Import and export instances',
      description: 'Bring an instance over from another launcher, or share one of yours.',
      sections: [
        {
          id: 'import',
          title: 'Import',
          body: (
            <>
              <ol>
                <li>Export the instance in the other launcher as a Modrinth pack (.mrpack) or MultiMC zip.</li>
                <li>
                  Open the <strong>Instances</strong> tab here and choose <strong>Import</strong>.
                </li>
                <li>
                  Pick the file, or paste a link to it, and choose <strong>Import</strong>.
                </li>
              </ol>
              <p>CurseForge packs need access to CurseForge, which this launcher does not have yet.</p>
            </>
          ),
        },
        {
          id: 'export',
          title: 'Export',
          body: (
            <>
              <ol>
                <li>
                  Choose <strong>Export</strong> on the instance.
                </li>
                <li>Pick a format. Modrinth is a good choice for sharing with other launchers.</li>
                <li>
                  Tick the folders to include and choose <strong>Export</strong>.
                </li>
              </ol>
              <p>
                If you share the file, leave out folders with private things, such as your worlds or screenshots.
                Instances without a mod loader can’t be exported.
              </p>
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Instanzen importieren und exportieren',
      description: 'Hol eine Instanz aus einem anderen Launcher oder gib eine von deinen weiter.',
      sections: [
        {
          id: 'import',
          title: 'Importieren',
          body: (
            <>
              <ol>
                <li>Exportiere die Instanz im anderen Launcher als Modrinth-Pack (.mrpack) oder MultiMC-Zip.</li>
                <li>
                  Öffne hier den Tab <strong>Instances</strong> und wähle <strong>Import</strong>.
                </li>
                <li>
                  Such die Datei aus oder füge einen Link dazu ein und wähle <strong>Import</strong>.
                </li>
              </ol>
              <p>Für CurseForge-Packs braucht der Launcher Zugang zu CurseForge. Den hat er noch nicht.</p>
            </>
          ),
        },
        {
          id: 'export',
          title: 'Exportieren',
          body: (
            <>
              <ol>
                <li>
                  Wähle bei der Instanz <strong>Export</strong>.
                </li>
                <li>Wähle ein Format. Modrinth eignet sich gut für andere Launcher.</li>
                <li>
                  Hake die Ordner an, die mit sollen, und wähle <strong>Export</strong>.
                </li>
              </ol>
              <p>
                Wenn du die Datei weitergibst, lass Ordner mit Privatem weg, zum Beispiel Welten oder Screenshots.
                Instanzen ohne Mod-Loader lassen sich nicht exportieren.
              </p>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/mod-loaders',
    group: 'guides',
    en: {
      title: 'Change the mod loader',
      description: 'The mod loader is what lets Minecraft run mods. You can add, update or remove it later.',
      sections: [
        {
          id: 'steps',
          title: 'Add, update or remove it',
          body: (
            <>
              <ol>
                <li>Make a backup of the instance.</li>
                <li>
                  Choose <strong>Edit Instance</strong> on the instance.
                </li>
                <li>
                  Choose what you want to do, for example <strong>Add Fabric</strong>,{' '}
                  <strong>Change Fabric Version</strong> or <strong>Remove Fabric</strong>.
                </li>
              </ol>
              <p>
                Mods are made for one loader. If you change from Forge to Fabric, for example, you need the Fabric
                version of every mod.
              </p>
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Mod-Loader ändern',
      description: 'Der Mod-Loader sorgt dafür, dass Minecraft Mods laden kann. Du kannst ihn auch später ändern.',
      sections: [
        {
          id: 'steps',
          title: 'Hinzufügen, aktualisieren oder entfernen',
          body: (
            <>
              <ol>
                <li>Mach eine Sicherung der Instanz.</li>
                <li>
                  Wähle bei der Instanz <strong>Edit Instance</strong>.
                </li>
                <li>
                  Wähle, was du tun willst, zum Beispiel <strong>Add Fabric</strong>,{' '}
                  <strong>Change Fabric Version</strong> oder <strong>Remove Fabric</strong>.
                </li>
              </ol>
              <p>
                Mods sind für einen bestimmten Loader gemacht. Wechselst du zum Beispiel von Forge zu Fabric, brauchst
                du von jeder Mod die Fabric-Version.
              </p>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/backups',
    group: 'guides',
    en: {
      title: 'Make a backup',
      description: 'Save a copy of an instance, so you can go back if something breaks.',
      sections: [
        {
          id: 'make',
          title: 'Back up an instance',
          body: (
            <>
              <p>
                Choose <strong>Backup</strong> on the instance and pick how much to save:
              </p>
              <ul>
                <li>
                  <strong>Normal Backup</strong>: worlds, mod settings and game options
                </li>
                <li>
                  <strong>Normal + Mods Backup</strong>: the same, and the mods
                </li>
                <li>
                  <strong>Full Backup</strong>: the whole instance folder
                </li>
              </ul>
              <p>
                The zip file is saved in the <code>backups</code> folder, unless you picked another one in the settings.
              </p>
            </>
          ),
        },
        {
          id: 'auto',
          title: 'Back up automatically',
          body: (
            <p>
              Open <strong>Settings</strong>, then <strong>Backups</strong>, and turn on{' '}
              <strong>Enable Automatic Backup After Launch</strong>.
            </p>
          ),
        },
        {
          id: 'restore',
          title: 'Bring a backup back',
          body: (
            <p>
              There is no button for this yet. Close Minecraft, choose <strong>Open Folder</strong> on the instance and
              unpack the zip file there. This replaces the newer files with the same name.
            </p>
          ),
        },
      ],
    },
    de: {
      title: 'Sicherung erstellen',
      description: 'Speichere eine Kopie einer Instanz, damit du zurückkannst, wenn etwas kaputtgeht.',
      sections: [
        {
          id: 'make',
          title: 'Eine Instanz sichern',
          body: (
            <>
              <p>
                Wähle bei der Instanz <strong>Backup</strong> und dann, wie viel gesichert wird:
              </p>
              <ul>
                <li>
                  <strong>Normal Backup</strong>: Welten, Mod-Einstellungen und Spieloptionen
                </li>
                <li>
                  <strong>Normal + Mods Backup</strong>: dasselbe und dazu die Mods
                </li>
                <li>
                  <strong>Full Backup</strong>: der ganze Ordner der Instanz
                </li>
              </ul>
              <p>
                Die Zip-Datei liegt im Ordner <code>backups</code>, wenn du in den Einstellungen keinen anderen gewählt
                hast.
              </p>
            </>
          ),
        },
        {
          id: 'auto',
          title: 'Automatisch sichern',
          body: (
            <p>
              Öffne <strong>Settings</strong>, dann <strong>Backups</strong>, und schalte{' '}
              <strong>Enable Automatic Backup After Launch</strong> ein.
            </p>
          ),
        },
        {
          id: 'restore',
          title: 'Eine Sicherung zurückholen',
          body: (
            <p>
              Dafür gibt es noch keinen Knopf. Schließ Minecraft, wähle bei der Instanz <strong>Open Folder</strong> und
              entpacke die Zip-Datei dort. Neuere Dateien mit demselben Namen werden dabei ersetzt.
            </p>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/sync',
    group: 'guides',
    en: {
      title: 'Sync your computers',
      description: 'Keep settings, pack lists and worlds the same on all your computers. Sync is not open yet.',
      sections: [
        {
          id: 'start',
          title: 'Turn it on',
          body: (
            <>
              <ol>
                <li>
                  Open <strong>Settings</strong>, then <strong>Sync</strong>, and choose <strong>Sign In With The Browser</strong>.
                </li>
                <li>
                  Sign in on the page that opens. If you don’t have an account yet, choose “Create an account” and pick a
                  name and a password with at least 10 characters.
                </li>
                <li>
                  Write down the recovery key. You need it if you forget your password. It is only shown once, and nobody
                  can give it to you again.
                </li>
                <li>Choose “Allow”, and the launcher is connected.</li>
                <li>
                  Pick what to sync and choose <strong>Sync Now</strong>.
                </li>
              </ol>
              <p>
                You don’t need an email address. 3 GB are free. This account has nothing to do with your Minecraft account.
                You can also do all of this in the launcher, without the browser.
              </p>
            </>
          ),
        },
        {
          id: 'connect',
          title: 'Add another computer',
          body: (
            <p>
              Open the same page there and choose <strong>Sign In With The Browser</strong> or <strong>Sign In</strong>. If you don’t want to type your password, choose{' '}
              <strong>Connect Another Computer</strong> on the first one to get a code, and{' '}
              <strong>Use A Code From Another Computer</strong> on the other. The code works once, for 10 minutes.
            </p>
          ),
        },
        {
          id: 'web',
          title: 'See it in the browser or on your phone',
          body: (
            <p>
              <a href="/app">My Kobyte</a> on this website shows your packs, worlds and used space. You can download or
              delete them there, change your name, password and picture, and remove devices. The Android app does the same.
            </p>
          ),
        },
        {
          id: 'password',
          title: 'If you forgot your password',
          body: (
            <p>
              Choose <strong>I Forgot My Password</strong> and enter your recovery key and a new password. All devices are
              signed out, and you get a new recovery key. Without the key and without a connected device, nobody can get
              back in.
            </p>
          ),
        },
        {
          id: 'packs',
          title: 'Get your packs',
          body: (
            <p>
              Only the list of mods is synced, not the mods themselves. Choose the pack under{' '}
              <strong>On the server</strong> and then <strong>Get</strong>, and the launcher downloads it again. Mods
              that aren’t on Modrinth have to be added by hand.
            </p>
          ),
        },
        {
          id: 'both',
          title: 'If you played on both',
          body: (
            <p>
              Nothing is overwritten. If a world changed on two computers, you get both, and the second one is called
              “World (2)”. Close Minecraft before you sync.
            </p>
          ),
        },
        {
          id: 'delete',
          title: 'Stop and delete',
          body: (
            <p>
              <strong>Disconnect This Computer</strong> stops sync on this one. <strong>Delete Everything</strong>{' '}
              removes all files from the server at once. Files on your computers always stay. There is no backup on the
              server, so keep <a href="/docs/backups">your own</a>.
            </p>
          ),
        },
      ],
    },
    de: {
      title: 'Computer synchronisieren',
      description:
        'Halte Einstellungen, Modpack-Listen und Welten auf allen Computern gleich. Sync ist noch nicht offen.',
      sections: [
        {
          id: 'start',
          title: 'Einschalten',
          body: (
            <>
              <ol>
                <li>
                  Öffne <strong>Settings</strong>, dann <strong>Sync</strong>, und wähle <strong>Sign In With The Browser</strong>.
                </li>
                <li>
                  Melde dich auf der Seite an, die sich öffnet. Hast du noch kein Konto, wähle „Konto erstellen“ und such dir
                  einen Namen und ein Passwort mit mindestens 10 Zeichen aus.
                </li>
                <li>
                  Schreib den Wiederherstellungsschlüssel auf. Du brauchst ihn, wenn du dein Passwort vergisst. Er wird nur
                  einmal gezeigt, und niemand kann ihn dir noch einmal geben.
                </li>
                <li>Wähle „Erlauben“, und der Launcher ist verbunden.</li>
                <li>
                  Wähle, was synchronisiert wird, und dann <strong>Sync Now</strong>.
                </li>
              </ol>
              <p>
                Eine E-Mail-Adresse brauchst du nicht. 3 GB sind kostenlos. Mit deinem Minecraft-Konto hat dieses Konto
                nichts zu tun. Das alles geht auch direkt im Launcher, ohne Browser.
              </p>
            </>
          ),
        },
        {
          id: 'connect',
          title: 'Einen weiteren Computer verbinden',
          body: (
            <p>
              Öffne dort dieselbe Seite und wähle <strong>Sign In With The Browser</strong> oder <strong>Sign In</strong>. Wenn du dein Passwort nicht eintippen willst,
              holst du dir auf dem ersten Computer mit <strong>Connect Another Computer</strong> einen Code und wählst auf
              dem anderen <strong>Use A Code From Another Computer</strong>. Der Code gilt einmal und 10 Minuten lang.
            </p>
          ),
        },
        {
          id: 'web',
          title: 'Im Browser oder auf dem Handy ansehen',
          body: (
            <p>
              <a href="/de/app">Mein Kobyte</a> auf dieser Website zeigt deine Modpacks, Welten und den belegten Platz. Dort
              kannst du sie herunterladen oder löschen, Name, Passwort und Bild ändern und Geräte abmelden. Die Android-App
              kann dasselbe.
            </p>
          ),
        },
        {
          id: 'password',
          title: 'Wenn du dein Passwort vergessen hast',
          body: (
            <p>
              Wähle <strong>I Forgot My Password</strong> und gib deinen Wiederherstellungsschlüssel und ein neues Passwort
              ein. Alle Geräte werden abgemeldet, und du bekommst einen neuen Schlüssel. Ohne Schlüssel und ohne
              verbundenes Gerät kommt niemand mehr hinein.
            </p>
          ),
        },
        {
          id: 'packs',
          title: 'Deine Modpacks holen',
          body: (
            <p>
              Nur die Liste der Mods wird synchronisiert, nicht die Mods selbst. Wähle das Modpack unter{' '}
              <strong>On the server</strong> und dann <strong>Get</strong>, und der Launcher lädt es neu herunter. Mods,
              die es nicht auf Modrinth gibt, musst du selbst hinzufügen.
            </p>
          ),
        },
        {
          id: 'both',
          title: 'Wenn du auf beiden gespielt hast',
          body: (
            <p>
              Nichts wird überschrieben. Hat sich eine Welt auf zwei Computern geändert, bekommst du beide, und die
              zweite heißt „World (2)“. Schließ Minecraft, bevor du synchronisierst.
            </p>
          ),
        },
        {
          id: 'delete',
          title: 'Beenden und löschen',
          body: (
            <p>
              <strong>Disconnect This Computer</strong> beendet Sync auf diesem Computer.{' '}
              <strong>Delete Everything</strong> löscht alle Dateien sofort vom Server. Die Dateien auf deinen Computern
              bleiben immer. Auf dem Server gibt es kein Backup, also mach <a href="/de/docs/backups">dein eigenes</a>.
            </p>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/java',
    group: 'guides',
    en: {
      title: 'Memory and Java',
      description: 'Give Minecraft more memory, or change the Java it runs on.',
      sections: [
        {
          id: 'where',
          title: 'Where to change it',
          body: (
            <ul>
              <li>
                <strong>For all instances:</strong> <strong>Settings</strong> tab, then <strong>Java/Minecraft</strong>.
              </li>
              <li>
                <strong>For one instance:</strong> <strong>Settings</strong> on the instance, then{' '}
                <strong>Java/Minecraft</strong>. This replaces the general setting for that instance.
              </li>
            </ul>
          ),
        },
        {
          id: 'memory',
          title: 'Memory',
          body: (
            <p>
              Change <strong>Maximum Memory/Ram</strong>. The number is in MB, so 4096 is 4 GB. Large modpacks often need
              6 to 8 GB. Leave enough for the rest of your computer, because too much can make the game slower.
            </p>
          ),
        },
        {
          id: 'version',
          title: 'Java version',
          body: (
            <p>
              Leave <strong>Use Java Provided By Minecraft</strong> on. The launcher then downloads the right Java for
              every Minecraft version. If you need your own, turn it off and set the <strong>Java Path</strong>.
            </p>
          ),
        },
        {
          id: 'arguments',
          title: 'Java arguments',
          body: (
            <p>
              Extra options go into <strong>Java Parameters</strong>. Only add ones you understand. If Minecraft no
              longer starts, choose <strong>Reset</strong> next to the field.
            </p>
          ),
        },
      ],
    },
    de: {
      title: 'Arbeitsspeicher und Java',
      description: 'Gib Minecraft mehr Arbeitsspeicher oder ändere das Java, mit dem es läuft.',
      sections: [
        {
          id: 'where',
          title: 'Wo du es änderst',
          body: (
            <ul>
              <li>
                <strong>Für alle Instanzen:</strong> Tab <strong>Settings</strong>, dann <strong>Java/Minecraft</strong>.
              </li>
              <li>
                <strong>Für eine Instanz:</strong> bei der Instanz <strong>Settings</strong>, dann{' '}
                <strong>Java/Minecraft</strong>. Das ersetzt für diese Instanz die allgemeine Einstellung.
              </li>
            </ul>
          ),
        },
        {
          id: 'memory',
          title: 'Arbeitsspeicher',
          body: (
            <p>
              Ändere <strong>Maximum Memory/Ram</strong>. Die Zahl ist in MB, 4096 sind also 4 GB. Große Modpacks
              brauchen oft 6 bis 8 GB. Lass genug für den Rest deines Computers übrig, denn zu viel kann das Spiel
              langsamer machen.
            </p>
          ),
        },
        {
          id: 'version',
          title: 'Java-Version',
          body: (
            <p>
              Lass <strong>Use Java Provided By Minecraft</strong> eingeschaltet. Der Launcher lädt dann für jede
              Minecraft-Version das passende Java. Wenn du dein eigenes brauchst, schalte es aus und trag den{' '}
              <strong>Java Path</strong> ein.
            </p>
          ),
        },
        {
          id: 'arguments',
          title: 'Java-Argumente',
          body: (
            <p>
              Weitere Optionen kommen in <strong>Java Parameters</strong>. Trag nur ein, was du verstehst. Wenn
              Minecraft nicht mehr startet, wähle <strong>Reset</strong> neben dem Feld.
            </p>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/server-settings',
    group: 'guides',
    en: {
      title: 'Server memory and Java',
      description: 'A server has its own settings for memory and Java, in its start file.',
      sections: [
        {
          id: 'open',
          title: 'Open the start file',
          body: (
            <p>
              Stop the server and choose <strong>Open Folder</strong> on it. Open <code>LaunchServer.bat</code> on
              Windows, or <code>LaunchServer.sh</code> on Linux and macOS, in a text editor. Some modpacks bring their
              own start file instead, so look at the pack’s help page for those.
            </p>
          ),
        },
        {
          id: 'values',
          title: 'What to change',
          body: (
            <>
              <dl className="rows">
                <div>
                  <dt>Memory</dt>
                  <dd>
                    <code>maxmemory</code> on Windows, <code>MEMORY</code> on Linux and macOS. The default is{' '}
                    <code>2G</code>. Write <code>4G</code> for 4 GB, not <code>4GB</code>.
                  </dd>
                </div>
                <div>
                  <dt>Java version</dt>
                  <dd>
                    <code>javapath</code> or <code>JAVAPATH</code>: the path to the Java program. When you start the
                    server from the launcher, it may use the Java that Minecraft provides instead.
                  </dd>
                </div>
                <div>
                  <dt>Java arguments</dt>
                  <dd>
                    <code>jvmargs</code> or <code>JVMARGS</code>: extra options, inside the quotation marks.
                  </dd>
                </div>
              </dl>
              <p>Save the file and start the server again.</p>
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Arbeitsspeicher und Java für Server',
      description: 'Ein Server hat eigene Einstellungen für Arbeitsspeicher und Java. Sie stehen in seiner Startdatei.',
      sections: [
        {
          id: 'open',
          title: 'Startdatei öffnen',
          body: (
            <p>
              Beende den Server und wähle bei ihm <strong>Open Folder</strong>. Öffne unter Windows{' '}
              <code>LaunchServer.bat</code>, unter Linux und macOS <code>LaunchServer.sh</code> in einem Texteditor.
              Manche Modpacks bringen eine eigene Startdatei mit. Sieh dann auf der Hilfeseite des Modpacks nach.
            </p>
          ),
        },
        {
          id: 'values',
          title: 'Was du ändern kannst',
          body: (
            <>
              <dl className="rows">
                <div>
                  <dt>Arbeitsspeicher</dt>
                  <dd>
                    <code>maxmemory</code> unter Windows, <code>MEMORY</code> unter Linux und macOS. Vorgegeben ist{' '}
                    <code>2G</code>. Schreib <code>4G</code> für 4 GB, nicht <code>4GB</code>.
                  </dd>
                </div>
                <div>
                  <dt>Java-Version</dt>
                  <dd>
                    <code>javapath</code> oder <code>JAVAPATH</code>: der Pfad zum Java-Programm. Wenn du den Server aus
                    dem Launcher startest, nimmt er vielleicht stattdessen das Java von Minecraft.
                  </dd>
                </div>
                <div>
                  <dt>Java-Argumente</dt>
                  <dd>
                    <code>jvmargs</code> oder <code>JVMARGS</code>: weitere Optionen, innerhalb der Anführungszeichen.
                  </dd>
                </div>
              </dl>
              <p>Speichere die Datei und starte den Server neu.</p>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/graphics-card',
    group: 'guides',
    en: {
      title: 'Choose the graphics card',
      description: 'Many laptops have two graphics cards. Make sure Minecraft uses the fast one.',
      sections: [
        {
          id: 'check',
          title: 'See which one is used',
          body: (
            <p>
              Press F3 in the game. The name of the graphics card is on the right. On some laptops you have to press Fn
              and F3.
            </p>
          ),
        },
        {
          id: 'windows',
          title: 'Windows',
          body: (
            <p>
              Open the Windows settings and go to System, Display, Graphics. Add the <code>javaw.exe</code> that
              Minecraft runs with and set it to high performance. If the launcher downloaded Java, it is in the
              launcher’s <code>runtimes</code> folder.
            </p>
          ),
        },
        {
          id: 'linux',
          title: 'Linux',
          body: (
            <>
              <p>
                Choose <strong>Settings</strong> on the instance, then <strong>Commands</strong>. Set{' '}
                <strong>Enable commands</strong> to <strong>Yes</strong> and enter this as{' '}
                <strong>Wrapper command</strong> for an NVIDIA card:
              </p>
              {primeRun}
              <p>
                <code>prime-run</code> has to be installed. On Arch Linux it is in the package <code>nvidia-prime</code>.
                For AMD and Intel, use <code>env DRI_PRIME=1 %command%</code>.
              </p>
            </>
          ),
        },
      ],
    },
    de: {
      title: 'Grafikkarte auswählen',
      description: 'Viele Laptops haben zwei Grafikkarten. So nimmt Minecraft die schnelle.',
      sections: [
        {
          id: 'check',
          title: 'Nachsehen, welche benutzt wird',
          body: (
            <p>
              Drück im Spiel F3. Rechts steht der Name der Grafikkarte. Bei manchen Laptops musst du Fn und F3 drücken.
            </p>
          ),
        },
        {
          id: 'windows',
          title: 'Windows',
          body: (
            <p>
              Öffne die Windows-Einstellungen und geh zu System, Bildschirm, Grafik. Füge die <code>javaw.exe</code>{' '}
              hinzu, mit der Minecraft läuft, und stell sie auf hohe Leistung. Hat der Launcher Java geladen, liegt sie
              in seinem Ordner <code>runtimes</code>.
            </p>
          ),
        },
        {
          id: 'linux',
          title: 'Linux',
          body: (
            <>
              <p>
                Wähle bei der Instanz <strong>Settings</strong>, dann <strong>Commands</strong>. Stell{' '}
                <strong>Enable commands</strong> auf <strong>Yes</strong> und trag für eine NVIDIA-Karte das als{' '}
                <strong>Wrapper command</strong> ein:
              </p>
              {primeRun}
              <p>
                <code>prime-run</code> muss installiert sein. Unter Arch Linux steckt es im Paket{' '}
                <code>nvidia-prime</code>. Bei AMD und Intel nimmst du <code>env DRI_PRIME=1 %command%</code>.
              </p>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/start-options',
    group: 'guides',
    en: {
      title: 'Start options',
      description: 'Options for shortcuts and the terminal, for example to start an instance directly.',
      sections: [
        {
          id: 'use',
          title: 'How to use them',
          body: (
            <>
              <p>Add them to the end of the command that starts the launcher:</p>
              <pre>
                <code>java -jar FILE.jar --launch="My instance" --close-launcher</code>
              </pre>
            </>
          ),
        },
        {
          id: 'list',
          title: 'The most useful ones',
          body: (
            <dl className="rows">
              <div>
                <dt>--launch</dt>
                <dd>Starts the instance with this name.</dd>
              </div>
              <div>
                <dt>--launch-server</dt>
                <dd>Starts the server with this name.</dd>
              </div>
              <div>
                <dt>--close-launcher</dt>
                <dd>Closes the launcher after the instance has started.</dd>
              </div>
              <div>
                <dt>--no-console</dt>
                <dd>Hides the console window.</dd>
              </div>
              <div>
                <dt>--working-dir</dt>
                <dd>Uses this folder for instances, settings and everything else.</dd>
              </div>
              <div>
                <dt>--debug</dt>
                <dd>Writes more details to the log.</dd>
              </div>
            </dl>
          ),
        },
      ],
    },
    de: {
      title: 'Startoptionen',
      description: 'Optionen für Verknüpfungen und das Terminal, zum Beispiel um eine Instanz direkt zu starten.',
      sections: [
        {
          id: 'use',
          title: 'So benutzt du sie',
          body: (
            <>
              <p>Häng sie hinten an den Befehl, der den Launcher startet:</p>
              <pre>
                <code>java -jar DATEI.jar --launch="Meine Instanz" --close-launcher</code>
              </pre>
            </>
          ),
        },
        {
          id: 'list',
          title: 'Die nützlichsten',
          body: (
            <dl className="rows">
              <div>
                <dt>--launch</dt>
                <dd>Startet die Instanz mit diesem Namen.</dd>
              </div>
              <div>
                <dt>--launch-server</dt>
                <dd>Startet den Server mit diesem Namen.</dd>
              </div>
              <div>
                <dt>--close-launcher</dt>
                <dd>Schließt den Launcher, nachdem die Instanz gestartet ist.</dd>
              </div>
              <div>
                <dt>--no-console</dt>
                <dd>Blendet das Konsolenfenster aus.</dd>
              </div>
              <div>
                <dt>--working-dir</dt>
                <dd>Nimmt diesen Ordner für Instanzen, Einstellungen und alles andere.</dd>
              </div>
              <div>
                <dt>--debug</dt>
                <dd>Schreibt mehr Einzelheiten ins Log.</dd>
              </div>
            </dl>
          ),
        },
      ],
    },
  },
];
