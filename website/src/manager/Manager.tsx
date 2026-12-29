import { type ComponentProps, type FormEvent, type ReactNode, type Ref, useCallback, useEffect, useRef, useState } from 'react';
import {
  type Account, answerLauncher, ApiError, appAddress, connect, deleteEverything, type Device, downloadItem, type Item,
  type LauncherRequest, loadAccount, loadItems, loadPack, loadPicture, newAppKey, type Pack, readRequest, removeDevice, removeItem,
  renameDevice, renewKey, setName, setPassword, setPicture, turnOffTwoStep, turnOnTwoStep, type Way,
} from './api';
import { qrCode } from './qr';
import { BlockMark } from '../components/BlockMark';
import { count, say, t } from './text';
import { Skins } from './Skins';
import { Ask, Meter, showDate, showSize } from './ui';

/** An error in the person's language. */
const explain = (error: unknown) => new Error((error instanceof ApiError && (t.errors as Partial<Record<string, string>>)[error.code]) || t.failed);
/** Waits for the work, and turns its error into one the person can read. */
const orExplain = (work: Promise<unknown>) => work.then(() => {}, (error) => Promise.reject(explain(error)));

/** What a synced file is. Known ones have a name in manager.json, without the end of the file's name. */
const titleOf = (file: string) => (t.files as Partial<Record<string, string>>)[file.split('.')[0]!] ?? file;

/** A field with its label. Everything else goes to the <input>. */
function Field({ name, label, help, ...input }: { name: string; label: string; help?: string } & ComponentProps<'input'>) {
  return (
    <label>
      {label}
      <input name={name} required spellCheck={false} autoCapitalize="none" {...input} />
      {help && <small>{help}</small>}
    </label>
  );
}
const NewPassword = ({ name, label }: { name: string; label: string }) => (
  <Field name={name} label={label} help={t.passwordHelp} type="password" autoComplete="new-password" minLength={10} maxLength={200} />
);
const NameField = ({ value, help }: { value?: string; help?: string }) => (
  <Field name="name" label={t.name} help={help} defaultValue={value} autoComplete="username" minLength={3} maxLength={20} pattern="[A-Za-z0-9_\-]+" />
);

/** For a field that appears after a click, and is the only thing to do next. */
const focus = (input: HTMLInputElement | null) => input?.focus();
const AppCode = ({ ref }: { ref?: Ref<HTMLInputElement> }) => (
  <Field ref={ref} name="totp" label={t.appCode} inputMode="numeric" pattern="[0-9]{6}" maxLength={6} autoComplete="one-time-code" />
);

/** What each way to connect asks for. */
const fields: Record<Way, ReactNode> = {
  signIn: (
    <>
      <NameField />
      <Field name="password" label={t.password} type="password" autoComplete="current-password" maxLength={200} />
    </>
  ),
  create: (
    <>
      <NameField help={t.nameHelp} />
      <NewPassword name="password" label={t.password} />
    </>
  ),
  key: (
    <>
      {/* not "off", or browsers save this key as the name */}
      <Field name="recoveryKey" label={t.key} autoComplete="one-time-code" autoCapitalize="characters" maxLength={60} />
      <NewPassword name="password" label={t.newPassword} />
    </>
  ),
  code: <Field name="code" label={t.code} autoComplete="off" autoCapitalize="characters" maxLength={20} />,
};

/** A new recovery key, until the person says that it is saved. */
function NewKey({ value, onDone }: { value: string; onDone: () => void }) {
  return (
    <div className="card small">
      <h2>{t.keyTitle}</h2>
      <p>{t.keyText}</p>
      <pre className="key">{value}</pre>
      <div className="actions">
        <Copy text={value} />
        <button type="button" className="button" onClick={onDone}>
          {t.saved}
        </button>
      </div>
    </div>
  );
}

function Copy({ text }: { text: string }) {
  const [copied, setCopied] = useState(false);
  return (
    <button type="button" className="quiet" onClick={() => navigator.clipboard.writeText(text).then(() => setCopied(true))}>
      {copied ? t.copied : t.copy}
    </button>
  );
}

/** Tells password managers which account a password in the same form belongs to. */
const AccountName = ({ account }: { account: Account }) => <input name="username" autoComplete="username" defaultValue={account.name ?? ''} readOnly hidden />;
const OldPassword = () => <Field name="password" label={t.oldPassword} type="password" autoComplete="current-password" maxLength={200} />;

/** Everything needed to turn two-step sign-in on. The key is only here and in the app until the server has seen a code. */
function TwoStepFields({ account, appKey }: { account: Account; appKey: string }) {
  const address = appAddress(account.name ?? account.id, appKey);
  // one path for all squares, with the empty edge that scanners need
  const path = qrCode(address).flatMap((row, y) => row.flatMap((dark, x) => (dark ? [`M${x + 4} ${y + 4}h1v1h-1z`] : []))).join('');
  return (
    <>
      <svg className="qr" viewBox="0 0 45 45" role="img" aria-label={t.qrCode}>
        <path d={path} />
      </svg>
      <p>
        <a href={address}>{t.openApp}</a> {t.orType}
      </p>
      <pre className="key">{appKey.match(/.{4}/g)!.join(' ')}</pre>
      <Copy text={appKey} />
      <AccountName account={account} />
      <OldPassword />
      <AppCode />
    </>
  );
}

/**
 * Signing in and the other ways to connect. A new recovery key is shown before it goes on, because there is no second
 * time. Accounts with two-step sign-in are asked for the code after that. What was typed before stays in the form, hidden,
 * so that password managers see all of it when it is sent.
 */
function Connect({ onDone }: { onDone: () => void }) {
  const [way, setWay] = useState<Way>('signIn');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  const [needsCode, setNeedsCode] = useState(false);
  const [newKey, setNewKey] = useState('');
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = Object.fromEntries(new FormData(event.currentTarget));
    setBusy(true);
    setError('');
    try {
      const key = await connect(way, form);
      if (key) setNewKey(key);
      else onDone();
    } catch (problem) {
      const asksForCode = problem instanceof ApiError && problem.code === 'code-needed';
      setNeedsCode(needsCode || asksForCode);
      setError(asksForCode ? '' : explain(problem).message);
      setBusy(false);
    }
  };
  if (newKey)
    return <NewKey value={newKey} onDone={onDone} />;
  return (
    <div className="card small">
      <form key={way} onSubmit={submit}>
        <h2>{t.ways[way].title}</h2>
        <div hidden={needsCode}>
          {t.ways[way].help && <p>{t.ways[way].help}</p>}
          {fields[way]}
        </div>
        {needsCode && <AppCode ref={focus} />}
        {error && <p role="alert">{error}</p>}
        <button type="submit" className="button" disabled={busy}>
          {t.ways[way].action}
        </button>
      </form>
      <ul className="other-ways">
        {(Object.keys(t.ways) as Way[]).filter((other) => other !== way).map((other) => (
          <li key={other}>
            <button
              type="button"
              className="plain"
              onClick={() => {
                setWay(other);
                setNeedsCode(false);
                setError('');
              }}
            >
              {t.ways[other].other}
            </button>
          </li>
        ))}
      </ul>
    </div>
  );
}

/** The profile picture, or the first letter of the name. */
function Picture({ account }: { account: Account }) {
  const [address, setAddress] = useState('');
  useEffect(() => {
    if (account.picture) loadPicture(account.picture).then(setAddress, () => {});
  }, [account.picture]);
  return account.picture && address ? (
    <img className="face" src={address} alt="" />
  ) : (
    <span className="face" aria-hidden="true">
      {account.name?.[0]?.toUpperCase() ?? '?'}
    </span>
  );
}

/** What Ask shows before something is changed. */
type Question = { title: string; text: string; action: string; wide?: boolean; fields?: ReactNode; run: (form: FormData) => Promise<unknown> };
type AskFor = (question: Question) => void;

/** A world, folder or picture, with buttons to download and delete it. */
function Entry({ item, title, label, ask }: { item: Item; title: string; label: string; ask: AskFor }) {
  const [state, setState] = useState<{ busy?: boolean; done?: string; error?: string }>({});
  const file = item.kind === 'skins' ? 'Skins.kobyteskins' : item.kind === 'worlds' || item.names.at(-1) === 'config' ? `${item.names.at(-1)}.zip` : item.names.at(-1)!;
  const download = async () => {
    setState({ busy: true });
    try {
      await downloadItem(item, file);
      setState({ done: say('downloaded', { name: file }) });
    } catch (problem) {
      setState({ error: explain(problem).message });
    }
  };
  return (
    <li>
      <div className="grow">
        {title}
        <small>
          {label && `${label}, `}
          {showSize(item.size)}, {say('changed', { date: showDate(item.changed) })}
        </small>
        <small aria-live="polite">{state.busy ? t.loading : state.done}</small>
        {state.error && <p role="alert">{state.error}</p>}
      </div>
      {item.kind !== 'settings' && (
        <button type="button" className="plain" disabled={state.busy} aria-label={`${t.download}: ${title}`} onClick={download}>
          {t.download}
        </button>
      )}
      <button
        type="button"
        className="plain"
        aria-label={`${t.delete}: ${title}`}
        onClick={() => ask({ title: say('deleteItem', { name: title }), text: t.deleteItemText, action: t.delete, run: () => removeItem(item) })}
      >
        {t.delete}
      </button>
    </li>
  );
}

/** One pack with everything that belongs to it. */
function PackCard({ folder, items, ask }: { folder: string; items: Item[]; ask: AskFor }) {
  const list = items.find(({ kind }) => kind === 'packs');
  const files = items.filter(({ kind }) => kind !== 'packs');
  const [pack, setPack] = useState<Pack | null>(null);
  const [error, setError] = useState('');
  useEffect(() => {
    if (list) loadPack(list).then(setPack, (problem) => setError(explain(problem).message));
  }, [list]);
  const name = pack?.name ?? folder;
  return (
    <article className="card">
      <header>
        <BlockMark className="pack-icon" />
        <div className="grow">
          <h3>{name}</h3>
          <p>{pack ? [`Minecraft ${pack.minecraft}`, pack.loader].filter(Boolean).join(', ') : error || (list ? t.loading : t.noList)}</p>
        </div>
        {list && (
          <button
            type="button"
            className="plain"
            aria-label={`${t.delete}: ${name}`}
            onClick={() => ask({ title: say('deleteItem', { name }), text: `${t.deletePackText} ${t.deleteItemText}`, action: t.delete, run: () => removeItem(list) })}
          >
            {t.delete}
          </button>
        )}
      </header>
      {pack && (
        <details>
          <summary>{count('mods', pack.mods.length)}</summary>
          <ul className="mods">
            {pack.mods.map((mod) => (
              <li key={mod.name}>
                {mod.page ? (
                  <a href={mod.page} target="_blank" rel="noreferrer">
                    {mod.name}
                  </a>
                ) : (
                  mod.name
                )}
              </li>
            ))}
          </ul>
          {pack.note && <p>{pack.note}</p>}
        </details>
      )}
      {files.length > 0 && (
        <ul className="items">
          {files.map((item) => (
            <Entry key={item.key} item={item} title={titleOf(item.names.at(-1)!)} label={(t.kinds as Partial<Record<string, string>>)[item.kind] ?? ''} ask={ask} />
          ))}
        </ul>
      )}
    </article>
  );
}

/** Everything of an account that is signed in. */
function Synced({ account, items, onChange }: { account: Account; items: Item[]; onChange: () => void }) {
  const [question, setQuestion] = useState<Question | null>(null);
  const folders = [...new Set(items.filter(({ names }) => names.length).map(({ names }) => names[0]!))].toSorted();
  const settings = items.find(({ kind }) => kind === 'settings');
  const skins = items.find(({ kind }) => kind === 'skins');
  const picker = useRef<HTMLInputElement>(null);
  const [newKey, setNewKey] = useState('');
  const [error, setError] = useState('');
  const changePicture = (file: File | null) => {
    setError('');
    setPicture(file).then(onChange, (problem) => setError(explain(problem).message));
  };
  const askTwoStep = () => {
    if (account.twoStep) return setQuestion({ title: t.twoStepOff, text: t.twoStepOffText, action: t.turnOff, fields: <AppCode />, run: (form) => turnOffTwoStep(String(form.get('totp'))) });
    const key = newAppKey();
    return setQuestion({
      title: t.twoStepOn,
      text: t.twoStepText,
      action: t.turnOn,
      fields: <TwoStepFields account={account} appKey={key} />,
      run: (form) => turnOnTwoStep({ key, password: String(form.get('password')), totp: String(form.get('totp')) }),
    });
  };
  const askDevice = (device: Device) =>
    setQuestion({
      title: say('removeDevice', { name: device.current ? t.thisDevice : device.name }),
      text: t.removeDeviceText,
      action: device.current ? t.signOut : t.remove,
      run: () => removeDevice(device.current ? 'this' : device.id),
    });
  if (newKey) return <NewKey value={newKey} onDone={() => setNewKey('')} />;
  return (
    <div className="columns">
      <div>
        <h2>{t.packs}</h2>
        {!folders.length && <p className="card">{t.nothing}</p>}
        {folders.map((folder) => (
          <PackCard key={folder} folder={folder} items={items.filter(({ names }) => names[0] === folder)} ask={setQuestion} />
        ))}
        <Skins item={skins} ask={setQuestion} onChange={onChange} explain={explain}>
          {skins && (
            <ul className="items">
              <Entry item={skins} title={t.allSkins} label="" ask={setQuestion} />
            </ul>
          )}
        </Skins>
      </div>
      <aside>
        <section>
          <div className="profile">
            <Picture account={account} />
            <h2>{account.name ?? account.id}</h2>
          </div>
          <div className="actions links">
            <button type="button" className="plain" onClick={() => picker.current?.click()}>
              {account.picture ? t.editPicture : t.addPicture}
            </button>
            <button type="button" className="plain" onClick={() => setQuestion({ title: t.editName, text: '', action: t.save, fields: <NameField value={account.name ?? ''} help={t.nameHelp} />, run: (form) => setName(String(form.get('name'))) })}>
              {t.editName}
            </button>
            <button
              type="button"
              className="plain"
              onClick={() =>
                setQuestion({
                  title: t.editPassword,
                  text: t.editPasswordText,
                  action: t.save,
                  fields: (
                    <>
                      <AccountName account={account} />
                      <OldPassword />
                      <NewPassword name="newPassword" label={t.newPassword} />
                    </>
                  ),
                  run: (form) => setPassword(String(form.get('password')), String(form.get('newPassword'))),
                })
              }
            >
              {t.editPassword}
            </button>
            {/* an admin gets the codes on the server */}
            {!account.admin && (
              <button type="button" className="plain" onClick={askTwoStep}>
                {account.twoStep ? t.twoStepOff : t.twoStepOn}
              </button>
            )}
            <button
              type="button"
              className="plain"
              onClick={() =>
                setQuestion({
                  title: t.renewKey,
                  text: t.renewKeyText,
                  action: t.renewKey,
                  fields: (
                    <>
                      <AccountName account={account} />
                      <OldPassword />
                      {account.twoStep && <AppCode />}
                    </>
                  ),
                  run: async (form) => setNewKey(await renewKey(Object.fromEntries(form))),
                })
              }
            >
              {t.renewKey}
            </button>
            {account.picture && (
              <button type="button" className="plain" onClick={() => changePicture(null)}>
                {t.removePicture}
              </button>
            )}
          </div>
          <input
            ref={picker}
            type="file"
            accept="image/*"
            hidden
            onChange={(event) => {
              const file = event.currentTarget.files?.[0];
              event.currentTarget.value = '';
              if (file) changePicture(file);
            }}
          />
          <small>{t.pictureHelp}</small>
          {error && <p role="alert">{error}</p>}
        </section>
        <section>
          <h2>{t.storage}</h2>
          {account.quota === null ? (
            <p>{say('usedUnlimited', { used: showSize(account.used) })}</p>
          ) : (
            <Meter used={account.used} all={account.quota} label={say('used', { used: showSize(account.used), all: showSize(account.quota) })} />
          )}
          {account.paidUntil && <p>{say('paidUntil', { date: showDate(account.paidUntil) })}</p>}
          {settings && (
            <ul className="items">
              <Entry item={settings} title={t.launcherSettings} label="" ask={setQuestion} />
            </ul>
          )}
        </section>
        <section>
          <h2>{t.devices}</h2>
          <ul className="items">
            {account.devices.map((device) => (
              <li key={device.id}>
                <div className="grow">
                  {device.name}
                  <small>{device.current ? t.thisDevice : say('lastSeen', { date: showDate(device.seen) })}</small>
                </div>
                <button
                  type="button"
                  className="plain"
                  aria-label={`${t.rename}: ${device.name}`}
                  onClick={() =>
                    setQuestion({
                      title: t.renameDevice,
                      text: '',
                      action: t.save,
                      fields: <Field ref={focus} name="name" label={t.name} defaultValue={device.name} maxLength={60} autoComplete="off" />,
                      run: (form) => renameDevice(device.id, String(form.get('name'))),
                    })
                  }
                >
                  {t.rename}
                </button>
                <button type="button" className="plain" aria-label={`${device.current ? t.signOut : t.remove}: ${device.name}`} onClick={() => askDevice(device)}>
                  {device.current ? t.signOut : t.remove}
                </button>
              </li>
            ))}
          </ul>
        </section>
        <section>
          <h2>{t.deleteAll}</h2>
          <p>{t.deleteAllShort}</p>
          <button type="button" className="quiet" onClick={() => setQuestion({ title: t.deleteAllTitle, text: t.deleteAllText, action: t.deleteAll, run: deleteEverything })}>
            {t.deleteAll}
          </button>
        </section>
      </aside>
      {question && (
        <Ask
          title={question.title}
          action={question.action}
          cancel={t.cancel}
          wide={question.wide}
          onYes={(form) => orExplain(question.run(form)).finally(onChange)}
          onClose={() => setQuestion(null)}
        >
          {question.text && <p>{question.text}</p>}
          {question.fields}
        </Ask>
      )}
    </div>
  );
}

/** The launcher asks to use this account. */
function Allow({ request, account, onChange }: { request: LauncherRequest; account: Account; onChange: () => void }) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const run = async (work: () => Promise<unknown>) => {
    setBusy(true);
    setError('');
    try {
      await work();
    } catch (problem) {
      setError(explain(problem).message);
      setBusy(false);
    }
  };
  const answer = (allowed: boolean) => run(async () => location.replace(await answerLauncher(request, allowed)));
  return (
    <div className="card small">
      <h2>{t.allowTitle}</h2>
      <div className="profile">
        <Picture account={account} />
        <strong>{account.name}</strong>
      </div>
      <p>{say('allowText', { device: request.device })}</p>
      <p>{t.allowWarning}</p>
      {error && <p role="alert">{error}</p>}
      <div className="actions">
        <button type="button" className="button" disabled={busy} onClick={() => answer(true)}>
          {t.allow}
        </button>
        <button type="button" className="quiet" disabled={busy} onClick={() => answer(false)}>
          {t.refuse}
        </button>
      </div>
      <div className="actions links">
        <button type="button" className="plain" disabled={busy} onClick={() => run(async () => (await removeDevice('this'), onChange()))}>
          {t.otherAccount}
        </button>
      </div>
    </div>
  );
}

/** What an account has synced, on the website and in the Android app. Decides what is shown: signing in, allowing or the files. */
export function Manager() {
  const [data, setData] = useState<{ account: Account; items: Item[] } | 'signed-out' | null>(null);
  const [request, setRequest] = useState(() => readRequest(location.hash));
  const [error, setError] = useState('');
  const load = useCallback(async () => {
    try {
      const [account, items] = await Promise.all([loadAccount(), loadItems()]);
      setData({ account, items });
      setError('');
    } catch (problem) {
      if (problem instanceof ApiError && problem.code === 'signed-out') setData('signed-out');
      else setError(explain(problem).message);
    }
  }, []);
  useEffect(() => {
    void Promise.resolve().then(load);
    // the page doesn't load again when it is already open in this tab
    const read = () => setRequest(readRequest(location.hash));
    // public/theme.js brings it back as it was left, so what is new since then is added quietly
    const comeBack = (event: Event) => {
      if ((event as CustomEvent).detail !== false || !document.getElementById('manager')) return;
      read();
      void load();
    };
    addEventListener('hashchange', read);
    addEventListener('page', comeBack);
    return () => {
      removeEventListener('hashchange', read);
      removeEventListener('page', comeBack);
    };
  }, [load]);
  if (error) return <p role="alert">{error}</p>;
  if (!data) return <p>{t.loading}</p>;
  if (data === 'signed-out')
    return (
      <>
        {request && <p>{t.launcherFirst}</p>}
        <Connect onDone={load} />
      </>
    );
  return request ? <Allow request={request} account={data.account} onChange={load} /> : <Synced {...data} onChange={load} />;
}
