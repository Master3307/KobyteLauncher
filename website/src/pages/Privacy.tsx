import { contactEmail, privacyUpdated, responsible } from '../config';
import { longTexts, translator } from '../longTexts';
import { localeOf } from '../locale';
import type { Lang } from '../text';
import { hosts } from './privacyHosts';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;

/**
 * What the website and the launcher really store and send. The texts are in src/locales, in legal.json. If they change,
 * update `privacyUpdated` in config.ts.
 */
export function Privacy({ lang }: { lang: Lang }) {
  const texts = longTexts(lang).legal.privacy;
  const t = translator(lang, texts);
  const date = <time dateTime={privacyUpdated}>{new Date(privacyUpdated).toLocaleDateString(localeOf(lang), { dateStyle: 'long', timeZone: 'UTC' })}</time>;
  return (
    <div className="wrap article">
      <h1>{t('your-data-plainly-explained')}</h1>
      <p>{t('this-is-a-hobby-project-i')}</p>
      <p className="in-short">{t('in-short-your-instances-settings-and')}</p>
      <p>{t('there-is-only-an-early-version')}</p>
      <ul>
        <li>{t('who-is-responsible', { responsible: '#responsible' })}</li>
        <li>{t('launcher', { launcher: '#launcher' })}</li>
        <li>{t('sync', { sync: '#sync' })}</li>
        <li>{t('website', { website: '#website' })}</li>
        <li>{t('downloads', { downloads: '#downloads' })}</li>
        <li>{t('deleting-your-data', { delete: '#delete' })}</li>
        <li>{t('your-rights', { rights: '#rights' })}</li>
        <li>{t('good-to-know', { more: '#more' })}</li>
      </ul>
      <h2 id="responsible">{t('who-is-responsible-2')}</h2>
      <p>{t('name-makes-the-launcher-runs-this', { mail, name: responsible })}</p>
      <p>{t('this-is-a-gmail-address-so')}</p>
      <h2 id="launcher">{t('launcher-2')}</h2>
      <h3>{t('what-is-stored-on-your-computer')}</h3>
      <p>{t('all-of-this-is-in-the', { sync: '#sync' })}</p>
      <ul>
        <li>{t('your-instances-mods-worlds')}</li>
        <li>{t('your-settings-theme-language-memory')}</li>
        <li>{t('your-accounts-your-player-name-and')}</li>
        <li>{t('logs-what-the-launcher-and-the')}</li>
      </ul>
      <h3>{t('microsoft-sign-in')}</h3>
      <p>{t('you-sign-in-on-microsofts-own')}</p>
      <ul>
        <li>{t('xboxlive-signin-to-sign-in-to')}</li>
        <li>{t('offline-access-to-keep-you-signed')}</li>
      </ul>
      <p>{t('the-resulting-microsoft-xbox-and')}</p>
      <h3>{t('statistics-and-crash-reports')}</h3>
      <p>{t('the-launcher-has-no-usage-statistics')}</p>
      <p>{t('crash-reports-are-off-unless-you')}</p>
      <p>{t('a-report-contains-the-error-message')}</p>
      <p>{t('reports-go-to-my-own-server')}</p>
      <h3>{t('services-the-launcher-contacts')}</h3>
      <p>{t('every-service-the-launcher-connects')}</p>
      <dl className="rows">
        {(Object.keys(hosts) as (keyof typeof hosts)[]).map((id) => (
          <div key={id}>
            <dt>{texts.services[id].name}</dt>
            <dd>
              {texts.services[id].why}
              <br />
              <small>{hosts[id]}</small>
            </dd>
          </div>
        ))}
      </dl>
      <p>{t('modpacks-and-server-software-can')}</p>
      <h2 id="sync">{t('sync-2')}</h2>
      <p>{t('sync-is-optional-and-off-until')}</p>
      <p>{t('you-choose-what-is-synced-settings')}</p>
      <ul>
        <li>{t('your-account-a-name-you-choose')}</li>
        <li>{t('your-password-and-recovery-key-i')}</li>
        <li>{t('two-step-sign-in-only-if')}</li>
        <li>{t('also-stored-the-names-and-sizes')}</li>
        <li>{t('never-synced-your-minecraft-account')}</li>
        <li>{t('not-end-to-end-encrypted-i')}</li>
      </ul>
      <p>{t('delete-everything-removes-all-of-it')}</p>
      <h2 id="website">{t('website-2')}</h2>
      <p>{t('the-website-has-no-advertising', { downloads: '#downloads' })}</p>
      <p>{t('my-kobyte-shows-what-you-synced')}</p>
      <p>{t('light-or-dark-mode-follows-your')}</p>
      <p>{t('it-runs-on-my-own-server')}</p>
      <p>{t('if-your-browser-cant-reach-the', { cloudflare: 'https://www.cloudflare.com/privacypolicy/' })}</p>
      <p>{t('my-server-doesnt-write-down-visits')}</p>
      <h2 id="downloads">{t('downloads-2')}</h2>
      <p>{t('the-launchers-files-are-on-github', { github: 'https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement' })}</p>
      <p>{t('when-it-starts-the-launcher-checks')}</p>
      <p>{t('for-our-own-packs-i-count')}</p>
      <h2 id="donations">{t('donations')}</h2>
      <p>{t('the-donation-links-in-the-launcher', { kofi: 'https://more.ko-fi.com/privacy' })}</p>
      <h2 id="delete">{t('deleting-your-data-2')}</h2>
      <p>{t('you-dont-need-to-ask-me')}</p>
      <ul>
        <li>{t('a-minecraft-account-open-the', { consent: 'https://account.live.com/consent/Manage' })}</li>
        <li>{t('an-instance-select-delete-on-it')}</li>
        <li>{t('everything-delete-the-launchers')}</li>
        <li>{t('your-kobyte-account-and-synced-files')}</li>
        <li>{t('emails-to-me-ask-and-i')}</li>
      </ul>
      <p>{t('some-things-stay-because-they-are')}</p>
      <h2 id="rights">{t('your-rights-2')}</h2>
      <p>{t('under-the-gdpr-you-can-ask', { authorities: 'https://www.edpb.europa.eu/about-edpb/about-edpb/members_en' })}</p>
      <h2 id="more">{t('good-to-know-2')}</h2>
      <ul>
        <li>{t('i-dont-sell-your-data-show')}</li>
        <li>{t('i-pass-data-on-only-to')}</li>
        <li>{t('github-issues-are-public-dont-write')}</li>
        <li>{t('are-you-under-16-ask-a')}</li>
        <li>{t('links-on-this-website-lead-to')}</li>
      </ul>
      <p>{t('last-changed-on-date-questions-write', { date, mail })}</p>
    </div>
  );
}
