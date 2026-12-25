import { Open } from '../components/Open';
import { contactEmail, privacyUpdated, responsible, siteName } from '../config';
import type { Lang } from '../text';
import { hosts } from './privacyHosts';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;

const date = new Date(privacyUpdated).toLocaleDateString('de-DE', { dateStyle: 'long', timeZone: 'UTC' });

const services = [
  { name: 'Microsoft und Xbox Live', hosts: hosts.microsoft, why: 'Anmeldung' },
  { name: 'Mojang', hosts: hosts.mojang, why: 'Deine Spiellizenz, dein Spielername und Skin sowie die Dateien des Spiels' },
  { name: 'Modrinth', hosts: hosts.modrinth, why: 'Mods und Modpacks suchen und herunterladen' },
  { name: 'CurseForge', hosts: hosts.curseforge, why: 'Mods und Modpacks suchen und herunterladen' },
  { name: 'Feed The Beast', hosts: hosts.ftb, why: 'Modpacks suchen und herunterladen' },
  { name: 'Technic', hosts: hosts.technic, why: 'Modpacks suchen und herunterladen' },
  { name: 'Mod-Loader', hosts: hosts.loaders, why: 'Versionslisten, und den gewählten Loader oder Server herunterladen' },
  { name: 'Mein eigener Server', hosts: hosts.kobyte, why: 'Einige Dateien, die sehr alte Minecraft-Versionen brauchen, und Sync, wenn du es einschaltest' },
  { name: 'mclo.gs', hosts: hosts.paste, why: 'Nur wenn du selbst ein Log hochlädst' },
];

export function PrivacyDe({ lang }: { lang: Lang }) {
  return (
    <div className="wrap article">
      <h1>Deine Daten, einfach erklärt</h1>
      <p>
        Das hier ist ein Hobbyprojekt. Ich speichere nur, was dafür nötig ist, verkaufe nichts und zeige keine Werbung.
        Hier steht alles in einfachen Worten.
      </p>
      <p className="in-short">
        <strong>Kurz gesagt:</strong> Deine Instanzen, Einstellungen und Konten bleiben auf deinem Computer, außer du
        schaltest Sync ein. Auch dann bleibt dein Minecraft-Konto bei dir. Der Launcher
        hat keine Statistik und kein Tracking, und Absturzberichte sind aus, bis du sie einschaltest. Diese Website hat
        keine Konten und keine Cookies. Du kannst jederzeit alles selbst löschen.
      </p>
      <p>
        {siteName} ist noch nicht veröffentlicht, und diese Website ist eine Vorschau. Mit „Noch offen“ markierte Punkte
        werden vor der ersten Version geklärt.
      </p>
      <ul>
        <li>
          <a href="#responsible">Wer verantwortlich ist</a>
        </li>
        <li>
          <a href="#launcher">Launcher</a>
        </li>
        <li>
          <a href="#sync">Sync</a>
        </li>
        <li>
          <a href="#website">Website</a>
        </li>
        <li>
          <a href="#downloads">Downloads</a>
        </li>
        <li>
          <a href="#delete">Deine Daten löschen</a>
        </li>
        <li>
          <a href="#rights">Deine Rechte</a>
        </li>
        <li>
          <a href="#more">Gut zu wissen</a>
        </li>
      </ul>

      <h2 id="responsible">Wer verantwortlich ist</h2>
      <p>
        {responsible} macht den Launcher, betreibt diese Website und ist für deine Daten verantwortlich. Bei Fragen, für
        eine Kopie deiner Daten oder für alles andere schreib an {mail}.
      </p>
      <p>
        Das ist eine Gmail-Adresse. Google verarbeitet also die Nachrichten, die du schickst. Ich nutze sie nur, um dir
        zu antworten (Artikel 6 Absatz 1 Buchstabe f DSGVO), und lösche sie, wenn du das möchtest.
      </p>

      <h2 id="launcher">Launcher</h2>
      <h3>Was auf deinem Computer gespeichert wird</h3>
      <p>
        All das liegt im Ordner des Launchers auf deinem Computer. Es verlässt ihn nur, wenn du{' '}
        <a href="#sync">Sync</a> einschaltest.
      </p>
      <ul>
        <li>
          <strong>Deine Instanzen:</strong> jeweils mit Mods, Welten, Screenshots und Einstellungen, dazu die Backups, die
          du machst.
        </li>
        <li>
          <strong>Deine Einstellungen:</strong> Design, Sprache, Arbeitsspeicher, Ordner und alles andere, was du
          einstellst.
        </li>
        <li>
          <strong>Deine Konten:</strong> dein Spielername und deine ID sowie die Tokens, mit denen du angemeldet bleibst.
        </li>
        <li>
          <strong>Logs:</strong> was der Launcher und das Spiel getan haben, um Probleme zu finden.
        </li>
      </ul>
      <h3>Anmeldung mit Microsoft</h3>
      <p>
        Du meldest dich auf der Website von Microsoft an. Der Launcher sieht dein Passwort also nie. Er bittet um zwei
        Berechtigungen:
      </p>
      <ul>
        <li>
          <code>XboxLive.signin</code>, um dich bei Xbox Live anzumelden, was Minecraft voraussetzt
        </li>
        <li>
          <code>offline_access</code>, damit du angemeldet bleibst
        </li>
      </ul>
      <p>
        Die Zugangsdaten (Tokens) von Microsoft, Xbox und Minecraft werden mit deinem Spielernamen und deiner Spieler-ID
        in <code>configs/accounts.json</code> gespeichert. Diese Datei ist <strong>nicht verschlüsselt</strong>. Wer sie
        lesen kann, könnte dein Konto in Minecraft benutzen. Gib sie deshalb nie weiter.
      </p>
      <h3>Statistik und Absturzberichte</h3>
      <p>Der Launcher erstellt keine Nutzungsstatistik und verfolgt dich nicht.</p>
      <p>
        Absturzberichte sind aus, solange du nicht in den Einstellungen unter „Logging“ die Option „Send Crash Reports
        Automatically“ einschaltest (deine Einwilligung, Artikel 6 Absatz 1 Buchstabe a DSGVO). Dort kannst du sie
        jederzeit wieder ausschalten.
      </p>
      <p>
        Ein Bericht enthält die Fehlermeldung, die Stelle im Code und die Versionen von Launcher, Java und
        Betriebssystem. In Fehlermeldungen können Ordnernamen stehen, und darin auch dein Benutzername. Eine Kennung, die
        dich identifiziert, enthält der Bericht nicht.
      </p>
      <Open lang={lang}>
        welcher Dienst die Absturzberichte erhält und wie lange er sie speichert. Bis das entschieden ist, kann der
        Launcher keine senden, und die Option ist ausgegraut.
      </Open>
      <h3>Dienste, mit denen sich der Launcher verbindet</h3>
      <p>
        Jeder dieser Dienste erhält deine IP-Adresse sowie Name und Version des Launchers. Es gilt jeweils die
        Datenschutzerklärung des Dienstes.
      </p>
      <dl className="rows">
        {services.map((service) => (
          <div key={service.name}>
            <dt>{service.name}</dt>
            <dd>
              {service.why}
              <br />
              <small>{service.hosts}</small>
            </dd>
          </div>
        ))}
      </dl>
      <p>
        Modpacks und Serversoftware können auch von anderen Adressen kommen, die ihre Autoren oder Hersteller festgelegt
        haben.
      </p>

      <h2 id="sync">Sync</h2>
      <p>
        Sync ist freiwillig und aus, bis du es einschaltest. Es ist noch nicht offen: Mein Server lehnt es vorerst ab.
        So wird es funktionieren.
      </p>
      <p>
        Du wählst, was synchronisiert wird: Einstellungen, die Listen deiner Modpacks, Welten, Configs und Screenshots.
        Diese Dateien liegen auf meinem eigenen Server, damit deine anderen Computer sie holen können (Artikel 6 Absatz 1
        Buchstabe b DSGVO). Sie gehen wie diese Website über Cloudflare.
      </p>
      <ul>
        <li>
          <strong>Kein Name, keine E-Mail:</strong> Du bekommst eine zufällige ID und einen
          Wiederherstellungsschlüssel. Ich speichere nur einen Fingerabdruck davon und kann dir den Schlüssel deshalb
          nicht sagen, wenn du ihn verlierst.
        </li>
        <li>
          <strong>Außerdem gespeichert:</strong> Namen und Größen der Dateien, wann sie geändert wurden, die Namen, die
          du deinen Computern gibst, und wann jeder hinzugefügt und zuletzt benutzt wurde.
        </li>
        <li>
          <strong>Nie synchronisiert:</strong> dein Minecraft-Konto und seine Tokens.
        </li>
        <li>
          <strong>Nicht Ende-zu-Ende-verschlüsselt:</strong> Ich betreibe den Server und könnte die Dateien technisch
          gesehen öffnen. Synchronisiere nichts, was niemand sonst je sehen darf.
        </li>
      </ul>
      <p>
        „Delete Everything“ löscht alles sofort vom Server. Es gibt kein Backup, also lässt es sich nicht zurückholen, und
        auch eine kaputte Festplatte würde es löschen. Wird es ein Jahr lang nicht benutzt, wird es automatisch gelöscht.
      </p>

      <h2 id="website">Website</h2>
      <p>
        Die Website hat keine Konten, Formulare, Werbung oder Statistik. Sie setzt keine Cookies und lädt nichts von
        anderen Websites.
      </p>
      <p>
        Ob sie hell oder dunkel erscheint, richtet sich nach deinem Gerät. Wählst du oben mit dem Schalter das andere,
        merkt sich dein Browser diese Wahl („light“ oder „dark“, sonst nichts). Sie wird nie an mich gesendet. Schaltest
        du zurück, wird sie gelöscht.
      </p>
      <p>
        Die Website läuft auf meinem eigenen Server, und alle Zugriffe gehen über Cloudflare. Um eine Seite
        auszuliefern, verarbeiten beide deine IP-Adresse, die Uhrzeit, die aufgerufene Adresse und die Angaben deines
        Browsers über sich selbst. Das ist nötig, um die Website anzuzeigen und zu schützen (Artikel 6 Absatz 1 Buchstabe
        f DSGVO).
      </p>
      <p>
        Wenn dein Browser die Website nicht erreicht, kann er diesen Fehler an Cloudflare melden. Cloudflare ist ein
        Unternehmen in den USA. Nach eigenen Angaben ist es nach dem Datenschutzrahmen EU-USA
        zertifiziert. Mehr dazu in der{' '}
        <a href="https://www.cloudflare.com/privacypolicy/">Datenschutzerklärung von Cloudflare</a>.
      </p>
      <p>
        Mein Server schreibt Besuche nicht mit. Nur wenn etwas schiefgeht, wird der Fehler mit deiner IP-Adresse
        protokolliert und nach 7 Tagen gelöscht. Backups des Servers gibt es nicht.
      </p>

      <h2 id="downloads">Downloads</h2>
      <p>
        Es gibt noch keine Downloads. Sie werden vom selben Server kommen wie diese Website, ebenfalls über Cloudflare.
        Dabei werden dieselben Daten verarbeitet, und für Logs gelten dieselben Regeln. Ein Konto brauchst du nicht.
      </p>
      <p>
        Der Launcher sucht noch nicht nach Updates. Wenn er es später tut, lädt er von dort die Liste der Versionen, ohne
        eine ID oder andere Angaben über dich.
      </p>
      <p>
        GitHub Releases wird die zweite Quelle. Wenn du sie nutzt, verarbeitet GitHub deine Daten nach der{' '}
        <a href="https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement">
          Datenschutzerklärung von GitHub
        </a>
        .
      </p>

      <h2 id="delete">Deine Daten löschen</h2>
      <p>Dafür musst du mich nicht fragen, und es wirkt sofort.</p>
      <ul>
        <li>
          <strong>Ein Konto:</strong> Öffne den Tab „Accounts“, wähle es aus und klicke auf „Delete“. Damit sind auch
          seine Tokens weg. Den Zugriff bei Microsoft entziehst du unter{' '}
          <a href="https://account.live.com/consent/Manage">Apps mit Zugriff auf dein Microsoft-Konto</a>.
        </li>
        <li>
          <strong>Eine Instanz:</strong> Klicke bei ihr auf „Delete“. Damit werden auch ihre Welten gelöscht.
        </li>
        <li>
          <strong>Alles:</strong> Lösche den Ordner des Launchers. Ohne Backup sind dann auch deine Welten weg.
        </li>
        <li>
          <strong>Synchronisierte Dateien:</strong> Öffne „Settings“, dann „Sync“, und wähle „Delete Everything“. Die
          Dateien auf deinen Computern bleiben.
        </li>
        <li>
          <strong>E-Mails an mich:</strong> Sag Bescheid, und ich lösche sie.
        </li>
      </ul>
      <p>
        Manches bleibt, weil es nicht bei mir liegt: was du auf GitHub geschrieben hast, Logs, die du hochgeladen hast,
        und was Microsoft, Mojang und die anderen Dienste oben über dich speichern. Wende dich dafür an sie.
      </p>

      <h2 id="rights">Deine Rechte</h2>
      <p>
        Nach der DSGVO kannst du Auskunft über deine Daten verlangen, sie berichtigen, löschen oder übertragen lassen und
        ihre Verarbeitung einschränken lassen. Du kannst der Verarbeitung widersprechen. Wenn du in etwas eingewilligt hast,
        zum Beispiel in Absturzberichte, kannst du das jederzeit zurücknehmen. Außerdem kannst du dich bei
        einer <a href="https://www.edpb.europa.eu/about-edpb/about-edpb/members_en">Datenschutzbehörde</a> beschweren.
      </p>

      <h2 id="more">Gut zu wissen</h2>
      <ul>
        <li>Ich verkaufe deine Daten nicht, zeige keine Werbung und nehme kein Geld.</li>
        <li>Ich gebe Daten nur an die hier genannten Dienste weiter oder wenn das Gesetz es verlangt.</li>
        <li>GitHub Issues sind öffentlich. Schreib dort nichts Privates.</li>
        <li>Du bist unter 16? Frag deine Eltern, bevor du Absturzberichte einschaltest (Artikel 8 DSGVO).</li>
        <li>Links auf dieser Website führen zu anderen Websites mit eigenen Datenschutzregeln.</li>
      </ul>
      <p>
        Zuletzt geändert am <time dateTime={privacyUpdated}>{date}</time>. Fragen? Schreib an {mail}.
      </p>
    </div>
  );
}
