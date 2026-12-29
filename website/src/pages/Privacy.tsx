import { contactEmail, privacyUpdated, responsible, siteName } from '../config';
import { hosts } from './privacyHosts';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;

const date = new Date(privacyUpdated).toLocaleDateString('en-GB', { dateStyle: 'long', timeZone: 'UTC' });

const services = [
  { name: 'Microsoft and Xbox Live', hosts: hosts.microsoft, why: 'Signing in' },
  { name: 'Mojang', hosts: hosts.mojang, why: 'Your game licence, player name and skin, the game’s own files, and the skins of players whose names you enter' },
  { name: 'Modrinth', hosts: hosts.modrinth, why: 'Searching for and downloading mods and packs, and checking for updates with fingerprints (hashes) of your mod files' },
  { name: 'CurseForge', hosts: hosts.curseforge, why: 'Searching for and downloading mods and packs' },
  { name: 'Feed The Beast', hosts: hosts.ftb, why: 'Searching for and downloading packs' },
  { name: 'Technic', hosts: hosts.technic, why: 'Searching for and downloading packs' },
  { name: 'Mod loaders', hosts: hosts.loaders, why: 'Version lists, and downloading the loader or server you picked' },
  { name: 'My own server', hosts: hosts.kobyte, why: 'Our own packs, a few files that very old Minecraft versions need, the list of known malware for the mod scan (the whole list, so I never learn which mods you have), and sync and crash reports if you turn them on' },
  { name: 'OptiFine, MinecraftCapes and LabyMod', hosts: hosts.capes, why: 'Only when you look up a player’s cape there. They get that player’s name or ID' },
  { name: 'mclo.gs', hosts: hosts.paste, why: 'Only when you choose to upload a log' },
];

/**
 * What the website and the launcher really store and send. Privacy.de.tsx says the same in German: change both
 * together, and `privacyUpdated` in config.ts.
 */
export function Privacy() {
  return (
    <div className="wrap article">
      <h1>Your data, plainly explained</h1>
      <p>
        This is a hobby project. I keep only what is needed to make it work, never sell anything and show no ads. Here
        is everything, in plain words.
      </p>
      <p className="in-short">
        <strong>In short:</strong> your instances, settings and accounts stay on your computer, unless you turn on
        sync. Even then, your Minecraft account stays with you. The launcher has no
        statistics or tracking, and crash reports are off unless you turn them on. This website sets one cookie,
        and only when you sign in to your Kobyte account. You can delete everything yourself at any time.
      </p>
      <p>
        There is only an early version of {siteName} so far. It can’t sign in to Microsoft and doesn’t
        contact CurseForge.
      </p>
      <ul>
        <li>
          <a href="#responsible">Who is responsible</a>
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
          <a href="#delete">Deleting your data</a>
        </li>
        <li>
          <a href="#rights">Your rights</a>
        </li>
        <li>
          <a href="#more">Good to know</a>
        </li>
      </ul>

      <h2 id="responsible">Who is responsible</h2>
      <p>
        {responsible} makes the launcher, runs this website and is responsible for your data. Questions, a copy of your
        data, or anything else: write to {mail}.
      </p>
      <p>
        This is a Gmail address, so Google processes the messages you send. I use them only to answer you (Article
        6(1)(f) GDPR) and delete them when you ask.
      </p>

      <h2 id="launcher">Launcher</h2>
      <h3>What is stored on your computer</h3>
      <p>All of this is in the launcher’s own folder on your computer. It only leaves it if you turn on <a href="#sync">sync</a>.</p>
      <ul>
        <li>
          <strong>Your instances:</strong> mods, worlds, screenshots and settings of each one, and the backups you make.
        </li>
        <li>
          <strong>Your settings:</strong> theme, language, memory, folders and everything else you set up.
        </li>
        <li>
          <strong>Your accounts:</strong> your player name and ID, and the tokens that keep you signed in.
        </li>
        <li>
          <strong>Logs:</strong> what the launcher and the game did, to help find problems.
        </li>
      </ul>
      <h3>Microsoft sign-in</h3>
      <p>
        You sign in on Microsoft’s own website, so the launcher never sees your password. It asks for two permissions:
      </p>
      <ul>
        <li>
          <code>XboxLive.signin</code>, to sign in to Xbox Live, which Minecraft requires
        </li>
        <li>
          <code>offline_access</code>, to keep you signed in
        </li>
      </ul>
      <p>
        The resulting Microsoft, Xbox and Minecraft tokens are saved with your player name and ID in{' '}
        <code>configs/accounts.json</code>. That file is <strong>not encrypted</strong>. Anyone who can read it could
        use your account in Minecraft, so never share it.
      </p>
      <h3>Statistics and crash reports</h3>
      <p>
        The launcher has no usage statistics and no tracking. It writes down what it did, such as scans, updates and
        backups, in <code>logs/activity</code> on your computer. These files are never sent.
      </p>
      <p>
        Crash reports are off unless you turn on “Send Crash Reports Automatically” in the settings under Logging (your
        consent, Article 6(1)(a) GDPR). You can turn it off again there at any time.
      </p>
      <p>
        A report contains the error message, where the error happened in the code, and your launcher, Java and operating
        system versions. My server removes user names in folder names, email addresses and IP addresses from the message
        before it saves the report. A report has no ID that identifies you.
      </p>
      <p>
        Reports go to my own server, through Cloudflare, and are deleted after 90 days. Because they don’t say who they
        are from, I can’t find yours for you.
      </p>
      <h3>Services the launcher contacts</h3>
      <p>
        Every service the launcher connects to receives your IP address and the launcher’s name and version. Its own
        privacy policy applies.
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
        Modpacks and server software can also be downloaded from other addresses that the pack’s author or the
        software’s makers chose. If you scan a link with <strong>Scan Mods</strong>, the launcher downloads the file from
        there and, for a modpack, its mods. The same goes for links to skins and packs that you paste.
      </p>

      <h2 id="sync">Sync</h2>
      <p>
        Sync is optional and off until you turn it on.
      </p>
      <p>
        You choose what is synced: settings, the lists of your packs, your skins, worlds, configs with your
        server list, and screenshots. These files are
        stored on my own server, so that your other computers can get them (Article 6(1)(b) GDPR). They travel through
        Cloudflare, like this website.
      </p>
      <ul>
        <li>
          <strong>Your account:</strong> a name you choose, which doesn’t have to be your real one, and a picture if you
          add one. Only you and I can see them. I don’t ask for an email address.
        </li>
        <li>
          <strong>Your password and recovery key:</strong> I only store fingerprints of them, so I can’t read them or
          tell you them if you lose them.
        </li>
        <li>
          <strong>Two-step sign-in:</strong> only if you turn it on, I store the key your authenticator app makes its codes
          from. The server needs the key itself to check them. It is deleted when you turn this off.
        </li>
        <li>
          <strong>Also stored:</strong> the names and sizes of the files, when they changed, the names of your
          computers, and when each was added and last used. If you sign in through the browser, the name is only your
          operating system, such as “Linux”. While you are signed in, the launcher loads your name and picture when it
          starts. To stop people from guessing passwords, the server also counts
          attempts per IP address. That is only in its memory and gone after two days at most.
        </li>
        <li>
          <strong>Never synced:</strong> your Minecraft account and its sign-in tokens.
        </li>
        <li>
          <strong>Not end-to-end encrypted:</strong> I run the server, so I could technically open the files. Don’t sync
          anything that nobody else may ever see.
        </li>
      </ul>
      <p>
        “Delete Everything” removes all of it from the server at once. There is no backup, so it can’t be brought back,
        and a broken disk would lose it too. If nobody uses it for a year, it is deleted automatically.
      </p>

      <h2 id="website">Website</h2>
      <p>
        The website has no advertising, doesn’t follow what you do and loads nothing from other websites. The only thing it
        counts are <a href="#downloads">downloads</a>. You can use all of it without an account, except “My Kobyte”.
      </p>
      <p>
        “My Kobyte” shows what you synced. When you sign in there, your browser gets one cookie, <code>__Host-kobyte</code>.
        It keeps you signed in for up to a year and does nothing else, so no consent is needed for it (§ 25(2) TDDDG).
        Signing out deletes it.
      </p>
      <p>
        Light or dark mode follows your device. If you pick the other one with the button at the top, your browser
        remembers that choice (“light” or “dark”, nothing else). It is never sent to me. Pick your device’s mode again
        and it is gone. The same goes for own colours from “My Kobyte”: your browser remembers only the colours, until you
        pick “Kobyte” again. When you reload a page or change the language, it remembers for a moment how far you had
        scrolled. None of this is sent to me.
      </p>
      <p>
        It runs on my own server, with all traffic passing through Cloudflare. To deliver a page, both process
        your IP address, the time, the address you open and what your browser says about itself. This is needed to show
        the site and keep it secure (Article 6(1)(f) GDPR).
      </p>
      <p>
        If your browser can’t reach the website, it may report that error to Cloudflare. Cloudflare is a company in the
        United States. It states that it is certified under the EU–U.S. Data Privacy
        Framework. See <a href="https://www.cloudflare.com/privacypolicy/">Cloudflare’s privacy policy</a>.
      </p>
      <p>
        My server doesn’t write down visits. Only when something goes wrong, the error is logged with your IP address and
        deleted after 7 days. Backups of the server are not made.
      </p>

      <h2 id="downloads">Downloads</h2>
      <p>
        The launcher’s files are on GitHub Releases. This website doesn’t contact GitHub, only your browser does when you
        download one. GitHub then processes your data under the{' '}
        <a href="https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement">
          GitHub Privacy Statement
        </a>
        . No account is needed.
      </p>
      <p>
        When it starts, the launcher checks for updates. For that it loads the list of versions from my own server, without an
        ID or anything else about you.
      </p>
      <p>
        For our own packs, I count how often each version was downloaded, and for the launcher, how often a download was
        started on this website. Only these numbers are saved, nothing about who it was or when.
      </p>

      <h2 id="donations">Donations</h2>
      <p>
        The donation links in the launcher and on this website lead to Ko-fi. Nothing is sent there until you open one. What
        you enter there is handled by Ko-fi and the payment service you choose, see{' '}
        <a href="https://more.ko-fi.com/privacy">Ko-fi’s privacy policy</a>. Ko-fi shows me the name and message you enter,
        the amount, and in some cases your email address. Donating is voluntary and unlocks nothing.
      </p>

      <h2 id="delete">Deleting your data</h2>
      <p>You don’t need to ask me for any of this, and it takes effect right away.</p>
      <ul>
        <li>
          <strong>A Minecraft account:</strong> open the Accounts tab, choose it and select “Delete”. This removes its tokens. To
          also withdraw access at Microsoft, see the{' '}
          <a href="https://account.live.com/consent/Manage">apps with access to your Microsoft account</a>.
        </li>
        <li>
          <strong>An instance:</strong> select “Delete” on it. This also deletes its worlds.
        </li>
        <li>
          <strong>Everything:</strong> delete the launcher’s folder. Without a backup, your worlds are gone too.
        </li>
        <li>
          <strong>Your Kobyte account and synced files:</strong> open Settings, then Sync, or “My Kobyte” on this website,
          and choose “Delete Everything”. The files on your
          computers stay.
        </li>
        <li>
          <strong>Emails to me:</strong> ask, and I delete them.
        </li>
      </ul>
      <p>
        Some things stay because they are not with me: what you wrote on GitHub, logs you uploaded, and what Microsoft,
        Mojang and the other services above keep about you. Ask them to delete it.
      </p>

      <h2 id="rights">Your rights</h2>
      <p>
        Under the GDPR you can ask for access to your data, for its correction, deletion or transfer, and for its use
        to be restricted. You can object to its use. If you agreed to something, such as crash reports, you can take that back
        at any time. You can also complain to a{' '}
        <a href="https://www.edpb.europa.eu/about-edpb/about-edpb/members_en">data protection authority</a>.
      </p>

      <h2 id="more">Good to know</h2>
      <ul>
        <li>I don’t sell your data, show ads or take payments.</li>
        <li>I pass data on only to the services named on this page, or if the law requires it.</li>
        <li>GitHub Issues are public. Don’t write anything private there.</li>
        <li>Are you under 16? Ask a parent before you turn on crash reports (Article 8 GDPR).</li>
        <li>Links on this website lead to other websites with their own privacy rules.</li>
      </ul>
      <p>
        Last changed on <time dateTime={privacyUpdated}>{date}</time>. Questions? Write to {mail}.
      </p>
    </div>
  );
}
