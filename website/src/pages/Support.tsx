import { contactEmail, issuesUrl } from '../config';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;

/** Where to get help. Support.de.tsx says the same in German. */
export function Support() {
  return (
    <div className="wrap article">
      <h1>Support</h1>
      <p>
        <strong>Do not contact ATLauncher, Mojang or Microsoft for Kobyte support.</strong> They did not make this
        launcher and cannot help with it.
      </p>

      <h2>Report a bug</h2>
      <ol>
        <li>
          Look through the <a href={issuesUrl}>GitHub Issues</a> to see if it is already known.
        </li>
        <li>
          If not, <a href={`${issuesUrl}/new/choose`}>open a new issue</a>. Say what you did, what you expected and what
          happened, and add your operating system and launcher version.
        </li>
        <li>If you add a log, read it first and remove anything private, such as your user name in folder paths.</li>
      </ol>
      <p>No GitHub account? Write to {mail}.</p>

      <h2>Report a security problem</h2>
      <p>
        Send it by email to {mail}. Please do not open a public issue, so it can be fixed before others can use it.
        Never send passwords, sign-in codes or your <code>accounts.json</code> file.
      </p>

      <h2>Sign-in errors</h2>
      <h3>“Minecraft Has Not Been Purchased”</h3>
      <p>
        The Microsoft account you used does not own Minecraft: Java Edition. Check that you picked the right account.
        With Xbox Game Pass, sign in to the official Minecraft Launcher and start the game there once. This creates
        your player name.
      </p>
      <h3>“Error logging into Xbox Live”</h3>
      <p>
        The message says which of these it is: the account has no Xbox profile yet, it is a child account that is not
        in a family group, or Xbox Live is not available in the account’s country. You can create an Xbox profile by
        signing in at <a href="https://www.minecraft.net/login">minecraft.net</a>.
      </p>
      <h3>“Failed to fetch login code from Microsoft”</h3>
      <p>Check your internet connection, or choose “Login with Browser” in the same window.</p>
      <h3>“You Must Login Again”</h3>
      <p>Your saved sign-in has expired or was withdrawn. Sign in again to replace it.</p>

      <h2>Remove an account</h2>
      <ol>
        <li>Open the Accounts tab, choose the account and select “Delete”. This removes its saved sign-in.</li>
        <li>
          To withdraw the launcher’s access as well, remove it from the{' '}
          <a href="https://account.live.com/consent/Manage">apps with access to your Microsoft account</a>.
        </li>
      </ol>

      <h2>Where files are stored</h2>
      <p>Everything is in the launcher’s own folder:</p>
      <ul>
        <li>
          <code>instances</code>: your modpacks, with their mods and worlds
        </li>
        <li>
          <code>servers</code>: servers you created
        </li>
        <li>
          <code>backups</code>: instance backups
        </li>
        <li>
          <code>configs</code>: settings, and accounts in <code>accounts.json</code>
        </li>
        <li>
          <code>logs</code>: log files
        </li>
      </ul>
      <p>
        If you run the launcher as a single file, its folder is the one that file is in. Otherwise it is{' '}
        <code>%APPDATA%\KobyteLauncher</code> on Windows, <code>~/Library/Application Support/.kobytelauncher</code> on
        macOS and <code>~/.local/share/kobytelauncher</code> on Linux.
      </p>
    </div>
  );
}
