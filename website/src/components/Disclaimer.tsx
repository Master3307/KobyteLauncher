import { siteName, upstreamUrl } from '../config';
import type { Lang } from '../text';

// English wording required by https://www.minecraft.net/en-us/usage-guidelines, so German pages show it too.
const required = 'NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.';
const requiredDe =
  'KEIN OFFIZIELLES MINECRAFT-PRODUKT. NICHT VON MOJANG ODER MICROSOFT GENEHMIGT ODER MIT IHNEN VERBUNDEN.';
const upstream = <a href={upstreamUrl}>ATLauncher</a>;

/** The only copy of the disclaimer. `short` is the footer version. */
export function Disclaimer({ lang, short = false }: { lang: Lang; short?: boolean }) {
  if (short) {
    return lang === 'de' ? (
      <p>
        {requiredDe} ATLauncher unterstützt dieses Projekt nicht. <span lang="en">{required}</span>
      </p>
    ) : (
      <p>{required} Not endorsed or supported by ATLauncher.</p>
    );
  }

  return (
    <section className="disclaimer" aria-labelledby="disclaimer-title">
      {lang === 'de' ? (
        <>
          <h2 id="disclaimer-title">Rechtlicher Hinweis</h2>
          <p>
            <strong>{requiredDe}</strong>
          </p>
          <p lang="en">
            <strong>{required}</strong>
          </p>
          <p>
            {siteName} ist ein veränderter Fork von {upstream}. ATLauncher unterstützt oder empfiehlt ihn nicht.
          </p>
          <p>
            Das Spiel ist nicht enthalten. Zum Spielen brauchst du deine eigene Minecraft: Java Edition auf einem
            Microsoft-Konto.
          </p>
        </>
      ) : (
        <>
          <h2 id="disclaimer-title">Disclaimer</h2>
          <p>
            <strong>{required}</strong>
          </p>
          <p>
            {siteName} is a modified fork of {upstream}. ATLauncher does not endorse or support it.
          </p>
          <p>
            It does not include the game. To play, you need your own copy of Minecraft: Java Edition on a Microsoft
            account.
          </p>
        </>
      )}
    </section>
  );
}
