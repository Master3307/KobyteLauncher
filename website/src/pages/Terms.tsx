import { contactEmail, siteName, termsUpdated } from '../config';
import type { Lang } from '../text';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;
const eula = 'https://www.minecraft.net/en-us/eula';
const twemoji = 'https://github.com/jdecked/twemoji';
const ccBy = 'https://creativecommons.org/licenses/by/4.0/';

/** The terms in both languages. Change them together, and `termsUpdated` in config.ts. */
export function Terms({ lang }: { lang: Lang }) {
  return (
    <div className="wrap article">
      {lang === 'de' ? (
        <>
          <h1>Nutzungsbedingungen</h1>
          <p>
            Zuletzt geändert:{' '}
            <time dateTime={termsUpdated}>{termsUpdated.split('-').toReversed().join('.')}</time>
          </p>
          <p>Das solltest du wissen, bevor du {siteName} oder diese Website benutzt. Ein Kobyte-Konto brauchst du nur für Sync.</p>

          <h2>Der Launcher ist freie Software</h2>
          <p>
            Du darfst ihn für alles benutzen, ihn verändern und weitergeben. Wenn du eine veränderte Version weitergibst,
            musst du auch ihren Quellcode unter derselben Lizenz weitergeben. Genau steht das in der{' '}
            <a href="/de/licence">GPL-3.0-Lizenz</a>. Wenn diese Seite ihr widerspricht, gilt die Lizenz.
          </p>

          <h2>Du brauchst dein eigenes Minecraft</h2>
          <p>
            Das Spiel ist nicht enthalten. Für Minecraft gelten die <a href={eula}>Regeln von Mojang (EULA)</a>.
          </p>

          <h2>Mods und Modpacks gehören ihren Autoren</h2>
          <p>
            Der Launcher lädt sie von anderen Diensten wie Modrinth. Es gelten die Regeln dieser Dienste und der Autoren.
            Ich prüfe die Inhalte nicht. Mods sind Programme und können auf deinem Computer alles tun, was du auch kannst.
            Installiere nur Mods, denen du vertraust.
          </p>

          <h2>Was ich nicht versprechen kann</h2>
          <p>
            Launcher und Website sind kostenlos, und du bekommst sie so, wie sie sind. Ich kann nicht versprechen, dass
            sie fehlerfrei oder immer erreichbar sind. Sichere Welten, die dir wichtig sind.
          </p>
          <p>
            Die Lizenz begrenzt meine Haftung für Schäden. Wo das Gesetz das nicht erlaubt, hafte ich trotzdem, zum
            Beispiel bei Vorsatz, grober Fahrlässigkeit oder wenn Menschen verletzt werden.
          </p>

          <h2>Fair bleiben</h2>
          <p>
            Bitte greif die Website nicht an und überlaste sie nicht. Wenn du eine Sicherheitslücke findest, schreib an{' '}
            {mail}.
          </p>

          <h2>Ideen und Code</h2>
          <p>
            Was du auf GitHub schreibst, ist öffentlich. Code, den du beiträgst, steht unter derselben Lizenz wie der
            Launcher.
          </p>

          <h2>Emojis</h2>
          <p>
            Die Emojis auf dieser Website sind von <a href={twemoji}>Twemoji</a>, © Twitter, Inc. und andere, unter der Lizenz{' '}
            <a href={ccBy}>CC BY 4.0</a>.
          </p>

          <h2>Fragen und Beschwerden</h2>
          <p>Du hast eine Frage oder findest, dass hier etwas deine Rechte verletzt? Schreib an {mail}.</p>
        </>
      ) : (
        <>
          <h1>Terms</h1>
          <p>
            Last updated: <time dateTime={termsUpdated}>{termsUpdated}</time>
          </p>
          <p>This is what you should know before you use {siteName} or this website. You only need a Kobyte account for sync.</p>

          <h2>The launcher is free software</h2>
          <p>
            You may use it for anything, change it and share it. If you share a changed version, you must also share its
            source code under the same licence. The <a href="/licence">GPL-3.0 licence</a> has the exact rules. If this
            page says something different, the licence counts.
          </p>

          <h2>You need your own Minecraft</h2>
          <p>
            The game is not included. <a href={eula}>Mojang’s rules (EULA)</a> apply to Minecraft.
          </p>

          <h2>Mods and modpacks belong to their authors</h2>
          <p>
            The launcher downloads them from other services, such as Modrinth. The rules of those services and authors
            apply. I don’t check the contents. Mods are programs and can do anything on your computer that you can. Only
            install mods you trust.
          </p>

          <h2>What I can’t promise</h2>
          <p>
            The launcher and the website are free, and you get them as they are. I can’t promise that they have no errors
            or are always available. Back up worlds that matter to you.
          </p>
          <p>
            The licence limits my liability for damage. Where the law does not allow that, I am still liable, for example
            for damage caused on purpose, through gross negligence, or when people are injured.
          </p>

          <h2>Play fair</h2>
          <p>
            Please don’t attack or overload the website. If you find a security problem, write to {mail}.
          </p>

          <h2>Ideas and code</h2>
          <p>
            What you write on GitHub is public. Code you contribute is under the same licence as the launcher.
          </p>

          <h2>Emojis</h2>
          <p>
            The emojis on this website are from <a href={twemoji}>Twemoji</a>, © Twitter, Inc. and other contributors, under the{' '}
            <a href={ccBy}>CC BY 4.0</a> licence.
          </p>

          <h2>Questions and complaints</h2>
          <p>Do you have a question, or think something here violates your rights? Write to {mail}.</p>
        </>
      )}
    </div>
  );
}
