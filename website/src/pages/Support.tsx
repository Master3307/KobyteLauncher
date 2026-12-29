import { contactEmail, issuesUrl } from '../config';
import { longTexts, translator } from '../longTexts';
import type { Lang } from '../text';

const mail = <a href={`mailto:${contactEmail}`}>{contactEmail}</a>;

/** Where to get help. The texts are in src/locales, in docs.json. */
export function Support({ lang }: { lang: Lang }) {
  const t = translator(lang, longTexts(lang).docs.support);
  /** The launcher's messages are in English on every page. */
  const english = lang === 'en' ? undefined : 'en';
  return (
    <div className="wrap article">
      <h1>{t('support')}</h1>
      <p>{t('do-not-contact-atlauncher-mojang-or')}</p>
      <h2>{t('report-a-bug')}</h2>
      <ol>
        <li>{t('look-through-the-github-issues-to', { issues: issuesUrl })}</li>
        <li>{t('if-not-open-a-new-issue', { choose: `${issuesUrl}/new/choose` })}</li>
        <li>{t('if-you-add-a-log-read')}</li>
      </ol>
      <p>{t('no-github-account-write-to-mail', { mail })}</p>
      <h2>{t('report-a-security-problem')}</h2>
      <p>{t('send-it-by-email-to-mail', { mail })}</p>
      <h2>{t('sign-in-errors')}</h2>
      {lang !== 'en' && <p>{t('messages-in-english')}</p>}
      <h3 lang={english}>{t('minecraft-has-not-been-purchased')}</h3>
      <p>{t('the-microsoft-account-you-used-does')}</p>
      <h3 lang={english}>{t('error-logging-into-xbox-live')}</h3>
      <p>{t('the-message-says-which-of-these', { minecraft: 'https://www.minecraft.net/login' })}</p>
      <h3 lang={english}>{t('failed-to-fetch-login-code-from')}</h3>
      <p>{t('check-your-internet-connection-or')}</p>
      <h3 lang={english}>{t('you-must-login-again')}</h3>
      <p>{t('your-saved-sign-in-has-expired')}</p>
      <h2>{t('remove-an-account')}</h2>
      <ol>
        <li>{t('open-the-accounts-tab-choose-the')}</li>
        <li>{t('to-withdraw-the-launchers-access-as', { consent: 'https://account.live.com/consent/Manage' })}</li>
      </ol>
      <h2>{t('where-files-are-stored')}</h2>
      <p>{t('everything-is-in-the-launchers-own')}</p>
      <ul>
        <li>{t('instances-your-modpacks-with-their')}</li>
        <li>{t('servers-servers-you-created')}</li>
        <li>{t('backups-instance-backups')}</li>
        <li>{t('configs-settings-and-accounts-in')}</li>
        <li>{t('logs-log-files')}</li>
        <li>{t('docs-these-guides')}</li>
      </ul>
      <p>{t('if-you-run-the-launcher-as')}</p>
    </div>
  );
}
