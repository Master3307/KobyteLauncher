// The documentation's guides, for people who have the launcher already. English and German are next to each other:
// change both together. Bold words are the launcher's own labels.
import { Picture } from './Picture';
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
      title: 'Collect, edit and wear skins',
      description: 'Keep all your skins in one place, look at them from every side, paint new ones and share them.',
      sections: [
        {
          id: 'add',
          title: 'Collect skins',
          body: (
            <>
              <p>
                Open the <strong>Skins</strong> tab and choose <strong>Add Skins</strong>. You can add
                files, a whole folder, links, or the skin of a player by name. You can also drop files on
                the page. The skin you wear is saved by itself. For skins from Essential, right-click the skin in its wardrobe, choose “Copy
                Link” and paste it here.
              </p>
              <Picture name="skins" alt="The Skins tab: a player in 3D on the left, and the collected skins on the right." />
            </>
          ),
        },
        {
          id: 'met',
          title: 'Skins of players you met',
          body: (
            <p>
              <strong>Players You Met</strong> shows the skins Minecraft kept from servers you played
              on. Someone made them, so ask before you share one.
            </p>
          ),
        },
        {
          id: 'wear',
          title: 'Wear a skin or cape',
          body: (
            <p>
              Choose a skin and then <strong>Wear</strong>. Under <strong>Cape</strong> you see your own
              capes and can change them. Capes from OptiFine, MinecraftCapes and LabyMod can be looked
              at, but only their mods can change them. Wearing needs your Minecraft account to be signed
              in.
            </p>
          ),
        },
        {
          id: 'edit',
          title: 'Paint and edit',
          body: (
            <p>
              <strong>Edit</strong> and <strong>Paint A New One</strong> open the editor. You can paint
              on the player or on the flat skin, and give every skin a name, author, tags and notes.{' '}
              <strong>Duplicate</strong> opens a copy, which is saved once you painted something on it.{' '}
              <strong>Glow</strong> and <strong>Blinking Eyes</strong> are seen by players with the mod
              Entity Texture Features.
            </p>
          ),
        },
        {
          id: 'share',
          title: 'Share',
          body: (
            <p>
              Choose one or more skins and then <strong>Share</strong>. You pick what others may see,
              such as the name but not your notes. They get one .kobyteskins file, which <strong>Add
              Skins</strong> opens. For other programs, use <strong>Save As PNG</strong>.
            </p>
          ),
        },
        {
          id: 'web',
          title: 'In the browser',
          body: (
            <p>
              <a href="/app">My Kobyte</a> has the same collection when you sync it. You can add, paint,
              share and delete skins there, too. Only wearing them needs the launcher.
            </p>
          ),
        },
      ],
    },
    de: {
      title: 'Skins sammeln, bearbeiten und anziehen',
      description: 'Alle Skins an einem Ort: von jeder Seite ansehen, neue malen und mit anderen teilen.',
      sections: [
        {
          id: 'add',
          title: 'Skins sammeln',
          body: (
            <>
              <p>
                Öffne den Tab <strong>Skins</strong> und wähle <strong>Add Skins</strong>. Du kannst
                Dateien, einen ganzen Ordner, Links oder den Skin eines Spielers über seinen Namen
                hinzufügen, oder Dateien auf die Seite ziehen. Den Skin, den du trägst, speichert der Launcher von selbst. Bei Skins aus Essential klickst du den Skin
                dort mit rechts an, wählst „Copy Link“ und fügst den Link hier ein.
              </p>
              <Picture name="skins" alt="Der Tab „Skins“: links ein Spieler in 3D, rechts die gesammelten Skins." />
            </>
          ),
        },
        {
          id: 'met',
          title: 'Skins von Spielern, die du getroffen hast',
          body: (
            <p>
              <strong>Players You Met</strong> zeigt die Skins, die Minecraft von deinen Servern
              behalten hat. Jemand hat sie gemacht, also frag, bevor du einen weitergibst.
            </p>
          ),
        },
        {
          id: 'wear',
          title: 'Skin oder Umhang anziehen',
          body: (
            <p>
              Wähle einen Skin und dann <strong>Wear</strong>. Unter <strong>Cape</strong> siehst du
              deine eigenen Umhänge und kannst sie wechseln. Umhänge von OptiFine, MinecraftCapes und
              LabyMod kannst du ansehen, ändern kann sie nur die jeweilige Mod. Zum Anziehen musst du
              mit deinem Minecraft-Konto angemeldet sein.
            </p>
          ),
        },
        {
          id: 'edit',
          title: 'Malen und bearbeiten',
          body: (
            <p>
              <strong>Edit</strong> und <strong>Paint A New One</strong> öffnen den Editor. Du malst auf
              dem Spieler oder auf dem flachen Skin und gibst jedem Skin Name, Autor, Stichwörter und
              Notizen. <strong>Duplicate</strong> öffnet eine Kopie, die gespeichert wird, sobald du
              etwas darauf gemalt hast. <strong>Glow</strong> und <strong>Blinking Eyes</strong> sehen Spieler mit der
              Mod Entity Texture Features.
            </p>
          ),
        },
        {
          id: 'share',
          title: 'Teilen',
          body: (
            <p>
              Wähle einen oder mehrere Skins und dann <strong>Share</strong>. Du entscheidest, was
              andere sehen, zum Beispiel den Namen, aber nicht deine Notizen. Heraus kommt eine
              .kobyteskins-Datei, die <strong>Add Skins</strong> öffnet. Für andere Programme gibt es{' '}
              <strong>Save As PNG</strong>.
            </p>
          ),
        },
        {
          id: 'web',
          title: 'Im Browser',
          body: (
            <p>
              <a href="/de/app">Mein Kobyte</a> hat dieselbe Sammlung, wenn du sie synchronisierst. Auch
              dort kannst du Skins hinzufügen, malen, teilen und löschen. Nur zum Anziehen brauchst du
              den Launcher.
            </p>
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
              <p>
                To copy instances from a launcher on this computer, open the <strong>Add Pack</strong> tab and choose{' '}
                <strong>Other Launchers</strong>. Tick the ones you want and import them. The originals stay where they are.
              </p>
              <Picture name="other-launchers" alt="The page Other Launchers with the instances it found in Prism Launcher and MultiMC." />
              <p>
                <strong>Import from ATLauncher...</strong> on the same page also brings over your settings, servers and
                backups. You choose each part, and nothing is selected at first. ATLauncher’s own files stay as they are, and
                its accounts are never copied.
              </p>
              <p>
                For everything else, choose <strong>Create Or Import</strong> there. Then choose:
              </p>
              <ul>
                <li>
                  <strong>Choose Files</strong> or <strong>Choose Folder</strong> for a Kobyte or Modrinth pack (.mrpack), a MultiMC or Prism
                  zip, or the folder of an instance. You can also drop them on the page
                </li>
                <li>
                  <strong>Import</strong> after pasting a link to a pack on Modrinth or a file on another website
                </li>
              </ul>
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
                <li>
                  Pick a format. The Kobyte pack is an .mrpack that other launchers open, too. In this one it also brings
                  the picture, the memory and the mods you switched off.
                </li>
                <li>
                  Tick the folders to include and choose <strong>Export</strong>.
                </li>
              </ol>
              <p>
                If you share the file, leave out folders with private things, such as your worlds or screenshots.
                The formats of CurseForge and MultiMC need a mod loader.
              </p>
              <Picture name="export" alt="The window for exporting with name, version, format and the folders to include." />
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
              <p>
                Um Instanzen aus einem Launcher auf diesem Computer zu kopieren, öffne den Tab <strong>Add Pack</strong> und
                wähle <strong>Other Launchers</strong>. Hake die gewünschten an und importiere sie. Die Originale bleiben, wo
                sie sind.
              </p>
              <Picture name="other-launchers" alt="Die Seite „Other Launchers“ mit den Instanzen, die sie in Prism Launcher und MultiMC gefunden hat." />
              <p>
                <strong>Import from ATLauncher...</strong> auf derselben Seite holt auch deine Einstellungen, Server und
                Backups. Du wählst jeden Teil selbst aus, am Anfang ist nichts angehakt. Die Dateien von ATLauncher bleiben,
                wie sie sind, und seine Konten werden nie kopiert.
              </p>
              <p>
                Für alles andere wähle dort <strong>Create Or Import</strong>. Dann wähle:
              </p>
              <ul>
                <li>
                  <strong>Choose Files</strong> oder <strong>Choose Folder</strong> für ein Kobyte- oder Modrinth-Pack (.mrpack), ein Zip von
                  MultiMC oder Prism oder den Ordner einer Instanz. Du kannst sie auch auf die Seite ziehen
                </li>
                <li>
                  <strong>Import</strong>, nachdem du einen Link zu einem Modpack auf Modrinth oder zu einer Datei eingefügt hast
                </li>
              </ul>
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
                <li>
                  Wähle ein Format. Das Kobyte-Pack ist eine .mrpack-Datei, die auch andere Launcher öffnen. In diesem
                  bringt sie dazu Bild, Arbeitsspeicher und ausgeschaltete Mods mit.
                </li>
                <li>
                  Hake die Ordner an, die mit sollen, und wähle <strong>Export</strong>.
                </li>
              </ol>
              <p>
                Wenn du die Datei weitergibst, lass Ordner mit Privatem weg, zum Beispiel Welten oder Screenshots.
                Die Formate von CurseForge und MultiMC brauchen einen Mod-Loader.
              </p>
              <Picture name="export" alt="Das Fenster zum Exportieren mit Name, Version, Format und den Ordnern, die mitkommen." />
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
        {
          id: 'minecraft',
          title: 'Change the Minecraft version',
          body: (
            <>
              <ol>
                <li>
                  Choose <strong>Edit Instance</strong>, then <strong>Change Minecraft Version</strong>.
                </li>
                <li>
                  Pick a version and choose <strong>Check</strong>. The launcher shows which mods work there, which
                  might still work and which don’t.
                </li>
                <li>
                  Choose <strong>Create Copy</strong>. Your instance and its worlds stay as they are. If you don’t want
                  a copy, tick <strong>Change this instance, without a copy</strong> first. The launcher then saves a
                  full backup before it changes anything.
                </li>
              </ol>
              <p>
                Worlds can only go to a newer Minecraft, never back. If you pick an older one, newer worlds stay behind
                in the old instance.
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
        {
          id: 'minecraft',
          title: 'Minecraft-Version ändern',
          body: (
            <>
              <ol>
                <li>
                  Wähle <strong>Edit Instance</strong> und dann <strong>Change Minecraft Version</strong>.
                </li>
                <li>
                  Such dir eine Version aus und wähle <strong>Check</strong>. Der Launcher zeigt, welche Mods dort
                  laufen, welche vielleicht laufen und welche nicht.
                </li>
                <li>
                  Wähle <strong>Create Copy</strong>. Deine Instanz und ihre Welten bleiben, wie sie sind. Wenn du
                  keine Kopie willst, setz vorher das Häkchen bei{' '}
                  <strong>Change this instance, without a copy</strong>. Der Launcher speichert dann ein volles
                  Backup, bevor er etwas ändert.
                </li>
              </ol>
              <p>
                Welten können nur in ein neueres Minecraft, nie zurück. Nimmst du ein älteres, bleiben neuere Welten in
                der alten Instanz.
              </p>
            </>
          ),
        },
      ],
    },
  },
  {
    path: '/docs/mod-safety',
    group: 'guides',
    en: {
      title: 'Stay safe from malicious mods',
      description: 'A mod can do everything a program can. The launcher looks for signs of malware before it starts one.',
      sections: [
        {
          id: 'scan',
          title: 'What the launcher checks',
          body: (
            <>
              <p>
                Before a game starts, the launcher scans new and changed mods. If something looks dangerous, a red window
                says what it found, and you can only trust the mod after ten seconds.
              </p>
              <p>
                To check something yourself, open <strong>Tools</strong> and use <strong>Scan Mods</strong>. It scans your
                library or one instance, files and folders on your computer, or a link, such as the page of a mod or pack
                on Modrinth. A pack is scanned with all mods it would install. Files from a link are only read, never
                started, and deleted afterwards. Links to CurseForge don’t work yet.
              </p>
              <p>
                Mods that are malware beyond doubt are blocked, and the game doesn’t start with them. You can change that
                with <strong>Block Malware?</strong> in the settings under <strong>Mods</strong>, but there is hardly
                ever a good reason to.
              </p>
              <p>No scan finds everything, and a warning can be a false alarm. This doesn’t replace an antivirus.</p>
              <Picture name="tools" alt="The Tools tab. Scan Mods is the second entry." />
            </>
          ),
        },
        {
          id: 'habits',
          title: 'How to avoid them',
          body: (
            <ul>
              <li>Get mods from Modrinth or CurseForge, or from the page of the people who make them.</li>
              <li>Don’t open mods or packs that somebody sends you in a chat, even if you know them.</li>
              <li>Be careful if a mod wants you to turn off your antivirus.</li>
            </ul>
          ),
        },
        {
          id: 'infected',
          title: 'If you started one',
          body: (
            <ol>
              <li>Disconnect the computer from the internet.</li>
              <li>
                Change your passwords on another device, starting with your email and Microsoft account, and sign out
                everywhere.
              </li>
              <li>Reinstall the system. Deleting the mod isn’t enough, because malware often copies itself.</li>
            </ol>
          ),
        },
      ],
    },
    de: {
      title: 'Schutz vor schädlichen Mods',
      description: 'Eine Mod kann alles, was ein Programm kann. Der Launcher sucht vor dem Start nach Anzeichen für Schadsoftware.',
      sections: [
        {
          id: 'scan',
          title: 'Was der Launcher prüft',
          body: (
            <>
              <p>
                Vor dem Start prüft der Launcher neue und geänderte Mods. Sieht etwas gefährlich aus, sagt ein rotes
                Fenster, was er gefunden hat, und du kannst der Mod erst nach zehn Sekunden vertrauen.
              </p>
              <p>
                Selbst prüfst du etwas unter <strong>Tools</strong> mit <strong>Scan Mods</strong>: deine Bibliothek oder
                eine Instanz, Dateien und Ordner auf deinem Computer oder einen Link, zum Beispiel die Seite einer Mod
                oder eines Modpacks auf Modrinth. Ein Modpack wird mit allen Mods geprüft, die es installieren würde.
                Dateien von einem Link werden nur gelesen, nie gestartet und danach gelöscht. Links zu CurseForge gehen
                noch nicht.
              </p>
              <p>
                Mods, die ohne Zweifel Schadsoftware sind, werden blockiert, und das Spiel startet nicht mit ihnen. Das
                änderst du in den Einstellungen unter <strong>Mods</strong> mit <strong>Block Malware?</strong>, einen
                guten Grund dafür gibt es aber fast nie.
              </p>
              <p>
                Keine Prüfung findet alles, und eine Warnung kann ein Fehlalarm sein. Ein Virenschutz wird dadurch nicht
                ersetzt.
              </p>
              <Picture name="tools" alt="Der Tab „Tools“. „Scan Mods“ ist der zweite Eintrag." />
            </>
          ),
        },
        {
          id: 'habits',
          title: 'So vermeidest du sie',
          body: (
            <ul>
              <li>Hol dir Mods von Modrinth, CurseForge oder der Seite der Leute, die sie machen.</li>
              <li>Öffne keine Mods oder Modpacks, die dir jemand im Chat schickt, auch nicht von Bekannten.</li>
              <li>Sei vorsichtig, wenn du für eine Mod deinen Virenschutz ausschalten sollst.</li>
            </ul>
          ),
        },
        {
          id: 'infected',
          title: 'Wenn du eine gestartet hast',
          body: (
            <ol>
              <li>Trenn den Computer vom Internet.</li>
              <li>
                Ändere deine Passwörter auf einem anderen Gerät, zuerst für E-Mail und Microsoft-Konto, und melde dich
                überall ab.
              </li>
              <li>
                Installiere das System neu. Die Mod zu löschen reicht nicht, weil sich Schadsoftware oft selbst kopiert.
              </li>
            </ol>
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
            <>
              <p>
                Open <strong>Settings</strong>, then <strong>Backups</strong>, and turn on{' '}
                <strong>Enable Automatic Backup After Launch</strong>.
              </p>
              <Picture name="settings-backups" alt="The backup settings: how much to save, the folder, and the automatic backup." />
            </>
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
            <>
              <p>
                Öffne <strong>Settings</strong>, dann <strong>Backups</strong>, und schalte{' '}
                <strong>Enable Automatic Backup After Launch</strong> ein.
              </p>
              <Picture name="settings-backups" alt="Die Einstellungen für Backups: wie viel gesichert wird, der Ordner und das automatische Backup." />
            </>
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
      description: 'Keep settings, pack lists, skins and worlds the same on all your computers.',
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
              <Picture name="settings-sync" alt="The sync settings before signing in, with the button Sign In With The Browser." />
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
              <a href="/app">My Kobyte</a> on this website shows your packs, worlds, skins and used space. You can
              download or delete them there, <a href="/docs/skins">paint and share skins</a>, change your name, password and picture, and rename or remove devices. The Android app does the same.
            </p>
          ),
        },
        {
          id: 'two-step',
          title: 'Protect your account with a code',
          body: (
            <p>
              In <a href="/app">My Kobyte</a>, choose “Turn on two-step sign-in” and scan the QR code with an authenticator
              app or a password manager. Signing in then also needs a code from it, after your name and password. In the
              launcher, use <strong>Sign In With The Browser</strong>. If you lose the app, your recovery key turns it off
              again. If you don’t have that key any more, get a new one there first.
            </p>
          ),
        },
        {
          id: 'password',
          title: 'If you forgot your password',
          body: (
            <p>
              Choose <strong>I Forgot My Password</strong> and enter your recovery key and a new password. All devices are
              signed out, two-step sign-in is turned off, and you get a new recovery key. Without the key and without a connected device, nobody can get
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
              “World (2)”. Playing pauses a sync that is running, and it goes on when you close Minecraft.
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
        'Halte Einstellungen, Modpack-Listen, Skins und Welten auf allen Computern gleich.',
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
              <Picture name="settings-sync" alt="Die Einstellungen für Sync vor der Anmeldung, mit dem Knopf „Sign In With The Browser“." />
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
              <a href="/de/app">Mein Kobyte</a> auf dieser Website zeigt deine Modpacks, Welten, Skins und den belegten
              Platz. Dort kannst du sie herunterladen oder löschen, <a href="/de/docs/skins">Skins malen und teilen</a>, Name, Passwort und Bild ändern und Geräte umbenennen oder abmelden. Die Android-App
              kann dasselbe.
            </p>
          ),
        },
        {
          id: 'two-step',
          title: 'Dein Konto mit einem Code schützen',
          body: (
            <p>
              Wähle in <a href="/de/app">Mein Kobyte</a> „Anmeldung in zwei Schritten einschalten“ und scann den QR-Code mit
              einer Authenticator-App oder einem Passwortmanager. Zum Anmelden brauchst du dann nach Name und Passwort auch
              einen Code daraus. Nutze im Launcher <strong>Sign In With The Browser</strong>. Wenn du die App verlierst,
              schaltet dein Wiederherstellungsschlüssel das wieder aus. Hast du ihn nicht mehr, hol dir dort zuerst einen
              neuen.
            </p>
          ),
        },
        {
          id: 'password',
          title: 'Wenn du dein Passwort vergessen hast',
          body: (
            <p>
              Wähle <strong>I Forgot My Password</strong> und gib deinen Wiederherstellungsschlüssel und ein neues Passwort
              ein. Alle Geräte werden abgemeldet, die Anmeldung in zwei Schritten geht aus, und du bekommst einen neuen Schlüssel. Ohne Schlüssel und ohne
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
              zweite heißt „World (2)“. Wenn du spielst, wartet ein laufender Sync und geht weiter, sobald du Minecraft schließt.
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
            <>
              <ul>
                <li>
                  <strong>For all instances:</strong> <strong>Settings</strong> tab, then <strong>Java/Minecraft</strong>.
                </li>
                <li>
                  <strong>For one instance:</strong> <strong>Settings</strong> on the instance, then{' '}
                  <strong>Java/Minecraft</strong>. This replaces the general setting for that instance.
                </li>
              </ul>
              <Picture name="settings-java" alt="The Java settings with memory, window size, Java path and Java parameters." />
            </>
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
            <>
              <ul>
                <li>
                  <strong>Für alle Instanzen:</strong> Tab <strong>Settings</strong>, dann <strong>Java/Minecraft</strong>.
                </li>
                <li>
                  <strong>Für eine Instanz:</strong> bei der Instanz <strong>Settings</strong>, dann{' '}
                  <strong>Java/Minecraft</strong>. Das ersetzt für diese Instanz die allgemeine Einstellung.
                </li>
              </ul>
              <Picture name="settings-java" alt="Die Java-Einstellungen mit Arbeitsspeicher, Fenstergröße, Java-Pfad und Java-Parametern." />
            </>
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
              <Picture name="commands" alt="The commands of an instance. The wrapper command is the last field." />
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
              <Picture name="commands" alt="Die Befehle einer Instanz. Der „Wrapper command“ ist das letzte Feld." />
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
