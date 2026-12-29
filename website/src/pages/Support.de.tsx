import { contactEmail, issuesUrl } from '../config';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;

/** The German version of Support.tsx. */
export function SupportDe() {
  return (
    <div className="wrap article">
      <h1>Hilfe</h1>
      <p>
        <strong>Wende dich wegen Kobyte nicht an ATLauncher, Mojang oder Microsoft.</strong> Sie haben diesen Launcher
        nicht gemacht und können dir nicht helfen.
      </p>

      <h2>Einen Fehler melden</h2>
      <ol>
        <li>
          Sieh in den <a href={issuesUrl}>GitHub Issues</a> nach, ob der Fehler schon bekannt ist.
        </li>
        <li>
          Wenn nicht, <a href={`${issuesUrl}/new/choose`}>erstelle ein neues Issue</a>. Schreib, was du getan hast, was
          du erwartet hast und was passiert ist. Nenne auch dein Betriebssystem und die Version des Launchers.
        </li>
        <li>
          Wenn du ein Log anhängst, lies es vorher durch und entferne alles Private, zum Beispiel deinen Benutzernamen in
          Ordnerpfaden.
        </li>
      </ol>
      <p>Kein GitHub-Konto? Schreib an {mail}.</p>

      <h2>Eine Sicherheitslücke melden</h2>
      <p>
        Schick sie per E-Mail an {mail}. Bitte erstelle kein öffentliches Issue, damit die Lücke geschlossen werden kann,
        bevor andere sie ausnutzen. Schick nie Passwörter, Anmeldecodes oder deine Datei <code>accounts.json</code>.
      </p>

      <h2>Fehler bei der Anmeldung</h2>
      <p>Der Launcher zeigt diese Meldungen derzeit auf Englisch an.</p>
      <h3 lang="en">“Minecraft Has Not Been Purchased”</h3>
      <p>
        Das verwendete Microsoft-Konto besitzt keine Minecraft: Java Edition. Prüfe, ob du das richtige Konto gewählt
        hast. Mit dem Xbox Game Pass musst du dich einmal im offiziellen Minecraft Launcher anmelden und das Spiel dort
        starten. Dabei wird dein Spielername angelegt.
      </p>
      <h3 lang="en">“Error logging into Xbox Live”</h3>
      <p>
        Die Meldung nennt den Grund: Das Konto hat noch kein Xbox-Profil, es ist ein Kinderkonto ohne Familiengruppe oder
        Xbox Live ist im Land des Kontos nicht verfügbar. Ein Xbox-Profil kannst du anlegen, indem du dich auf{' '}
        <a href="https://www.minecraft.net/login">minecraft.net</a> anmeldest.
      </p>
      <h3 lang="en">“Failed to fetch login code from Microsoft”</h3>
      <p>Prüfe deine Internetverbindung oder wähle im selben Fenster „Login with Browser“.</p>
      <h3 lang="en">“You Must Login Again”</h3>
      <p>Deine gespeicherte Anmeldung ist abgelaufen oder wurde widerrufen. Melde dich neu an.</p>

      <h2>Ein Konto entfernen</h2>
      <ol>
        <li>
          Öffne den Tab „Accounts“, wähle das Konto und klicke auf „Delete“. Damit wird die gespeicherte Anmeldung
          gelöscht.
        </li>
        <li>
          Um dem Launcher auch den Zugriff zu entziehen, entferne ihn bei den{' '}
          <a href="https://account.live.com/consent/Manage">Apps mit Zugriff auf dein Microsoft-Konto</a>.
        </li>
      </ol>

      <h2>Wo die Dateien liegen</h2>
      <p>Alles liegt im Ordner des Launchers:</p>
      <ul>
        <li>
          <code>instances</code>: deine Modpacks mit ihren Mods und Welten
        </li>
        <li>
          <code>servers</code>: Server, die du erstellt hast
        </li>
        <li>
          <code>backups</code>: Sicherungen deiner Instanzen
        </li>
        <li>
          <code>configs</code>: Einstellungen, dazu die Konten in <code>accounts.json</code>
        </li>
        <li>
          <code>logs</code>: Logdateien
        </li>
      </ul>
      <p>
        Wenn du den Launcher als einzelne Datei startest, ist es der Ordner, in dem diese Datei liegt. Sonst ist es{' '}
        <code>%APPDATA%\KobyteLauncher</code> unter Windows, <code>~/Library/Application Support/.kobytelauncher</code>{' '}
        unter macOS und <code>~/.local/share/kobytelauncher</code> unter Linux.
      </p>
    </div>
  );
}
