// The documentation's guides, for people who have the launcher already. The texts are in src/locales, see guide() in types.ts.
import { Picture } from './Picture';
import { type Doc, guide } from './types';

export const guides: Doc[] = [
  guide('/docs/skins', 'guides', {
    add: (t) => (
      <>
        <p>{t('open-the-skins-tab-and-choose')}</p>
        <Picture name="skins" alt={t.plain('the-skins-tab-a-player-in')} />
      </>
    ),
    met: (t) => <p>{t('players-you-met-shows-the-skins')}</p>,
    wear: (t) => <p>{t('choose-a-skin-and-then-wear')}</p>,
    edit: (t) => <p>{t('edit-and-paint-a-new-one')}</p>,
    share: (t) => <p>{t('choose-one-or-more-skins-and')}</p>,
    web: (t) => <p>{t('my-kobyte-has-the-same-collection', { app: '/app' })}</p>,
  }),
  guide('/docs/import-export', 'guides', {
    import: (t) => (
      <>
        <p>{t('to-copy-instances-from-a-launcher')}</p>
        <Picture name="other-launchers" alt={t.plain('the-page-other-launchers-with-the')} />
        <p>{t('import-from-atlauncher-on-the-same')}</p>
        <p>{t('for-everything-else-choose-create-or')}</p>
        <ul>
          <li>{t('choose-files-or-choose-folder-for')}</li>
          <li>{t('import-after-pasting-a-link-to')}</li>
        </ul>
        <p>{t('curseforge-packs-need-access-to')}</p>
      </>
    ),
    export: (t) => (
      <>
        <ol>
          <li>{t('choose-export-on-the-instance')}</li>
          <li>{t('pick-a-format-the-kobyte-pack')}</li>
          <li>{t('tick-the-folders-to-include-and')}</li>
        </ol>
        <p>{t('if-you-share-the-file-leave')}</p>
        <Picture name="export" alt={t.plain('the-window-for-exporting-with-name')} />
      </>
    ),
  }),
  guide('/docs/mod-loaders', 'guides', {
    steps: (t) => (
      <>
        <ol>
          <li>{t('make-a-backup-of-the-instance')}</li>
          <li>{t('choose-edit-instance-on-the-instance')}</li>
          <li>{t('choose-what-you-want-to-do')}</li>
        </ol>
        <p>{t('mods-are-made-for-one-loader')}</p>
      </>
    ),
    minecraft: (t) => (
      <>
        <ol>
          <li>{t('choose-edit-instance-then-change')}</li>
          <li>{t('pick-a-version-and-choose-check')}</li>
          <li>{t('choose-create-copy-your-instance-and')}</li>
        </ol>
        <p>{t('worlds-can-only-go-to-a')}</p>
      </>
    ),
  }),
  guide('/docs/mod-safety', 'guides', {
    scan: (t) => (
      <>
        <p>{t('before-a-game-starts-the-launcher')}</p>
        <p>{t('to-check-something-yourself-open')}</p>
        <p>{t('mods-that-are-malware-beyond-doubt')}</p>
        <p>{t('no-scan-finds-everything-and-a')}</p>
        <Picture name="tools" alt={t.plain('the-tools-tab-scan-mods-is')} />
      </>
    ),
    habits: (t) => (
      <ul>
        <li>{t('get-mods-from-modrinth-or-curseforge')}</li>
        <li>{t('dont-open-mods-or-packs-that')}</li>
        <li>{t('be-careful-if-a-mod-wants')}</li>
      </ul>
    ),
    infected: (t) => (
      <ol>
        <li>{t('disconnect-the-computer-from-the')}</li>
        <li>{t('change-your-passwords-on-another')}</li>
        <li>{t('reinstall-the-system-deleting-the')}</li>
      </ol>
    ),
  }),
  guide('/docs/backups', 'guides', {
    make: (t) => (
      <>
        <p>{t('choose-backup-on-the-instance-and')}</p>
        <ul>
          <li>{t('normal-backup-worlds-mod-settings')}</li>
          <li>{t('normal-mods-backup-the-same-and')}</li>
          <li>{t('full-backup-the-whole-instance')}</li>
        </ul>
        <p>{t('the-zip-file-is-saved-in')}</p>
      </>
    ),
    auto: (t) => (
      <>
        <p>{t('open-settings-then-backups-and-turn')}</p>
        <Picture name="settings-backups" alt={t.plain('the-backup-settings-how-much-to')} />
      </>
    ),
    restore: (t) => <p>{t('there-is-no-button-for-this')}</p>,
  }),
  guide('/docs/sync', 'guides', {
    start: (t) => (
      <>
        <ol>
          <li>{t('open-settings-then-sync-and-choose')}</li>
          <li>{t('sign-in-on-the-page-that')}</li>
          <li>{t('write-down-the-recovery-key-you')}</li>
          <li>{t('choose-allow-and-the-launcher-is')}</li>
          <li>{t('pick-what-to-sync-and-choose')}</li>
        </ol>
        <p>{t('you-dont-need-an-email-address')}</p>
        <Picture name="settings-sync" alt={t.plain('the-sync-settings-before-signing-in')} />
      </>
    ),
    connect: (t) => <p>{t('open-the-same-page-there-and')}</p>,
    web: (t) => <p>{t('my-kobyte-on-this-website-shows', { app: '/app', skins: '/docs/skins' })}</p>,
    'two-step': (t) => <p>{t('in-my-kobyte-choose-turn-on', { app: '/app' })}</p>,
    password: (t) => <p>{t('choose-i-forgot-my-password-and')}</p>,
    packs: (t) => <p>{t('only-the-list-of-mods-is')}</p>,
    both: (t) => <p>{t('nothing-is-overwritten-if-a-world')}</p>,
    delete: (t) => <p>{t('disconnect-this-computer-stops-sync', { backups: '/docs/backups' })}</p>,
  }),
  guide('/docs/appearance', 'guides', {
    theme: (t) => (
      <>
        <p>{t('open-the-settings-tab-general')}</p>
        <Picture name="settings-general" alt={t.plain('the-general-settings')} />
      </>
    ),
    colours: (t) => <p>{t('logo-colours-changes-the-cube')}</p>,
    detailed: (t) => <p>{t('detailed-logo-is-the-glow')}</p>,
  }),
  guide('/docs/java', 'guides', {
    where: (t) => (
      <>
        <ul>
          <li>{t('for-all-instances-settings-tab-then')}</li>
          <li>{t('for-one-instance-settings-on-the')}</li>
        </ul>
        <Picture name="settings-java" alt={t.plain('the-java-settings-with-memory-window')} />
      </>
    ),
    memory: (t) => <p>{t('change-maximum-memory-ram-the-number')}</p>,
    version: (t) => <p>{t('leave-use-java-provided-by-minecraft')}</p>,
    arguments: (t) => <p>{t('extra-options-go-into-java')}</p>,
  }),
  guide('/docs/server-settings', 'guides', {
    open: (t) => <p>{t('stop-the-server-and-choose-open')}</p>,
    values: (t) => (
      <>
        <dl className="rows">
          {['memory', 'java', 'arguments'].map((name) => (
            <div key={name}>
              <dt>{t(name)}</dt>
              <dd>{t(`${name}-text`)}</dd>
            </div>
          ))}
        </dl>
        <p>{t('save-the-file-and-start-the')}</p>
      </>
    ),
  }),
  guide('/docs/graphics-card', 'guides', {
    check: (t) => <p>{t('press-f3-in-the-game-the')}</p>,
    windows: (t) => <p>{t('open-the-windows-settings-and-go')}</p>,
    linux: (t) => (
      <>
        <p>{t('choose-settings-on-the-instance-then')}</p>
        <pre>
          <code>prime-run %command%</code>
        </pre>
        <p>{t('prime-run-has-to-be-installed')}</p>
        <Picture name="commands" alt={t.plain('the-commands-of-an-instance-the')} />
      </>
    ),
  }),
  guide('/docs/start-options', 'guides', {
    use: (t) => (
      <>
        <p>{t('add-them-to-the-end-of')}</p>
        <pre>
          <code>{t.plain('java-jar-file-jar-launch-my')}</code>
        </pre>
      </>
    ),
    list: (t) => (
      <dl className="rows">
        {['launch', 'launch-server', 'close-launcher', 'no-console', 'working-dir', 'debug'].map((name) => (
          <div key={name}>
            <dt>--{name}</dt>
            <dd>{t(name)}</dd>
          </div>
        ))}
      </dl>
    ),
  }),
];
