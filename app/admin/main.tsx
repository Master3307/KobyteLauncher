// The dashboard, for the person who runs the server. server/admin.mjs answers it and checks everything again. The
// address after # is the page that is open.
import { type FormEvent, type Ref, StrictMode, useCallback, useEffect, useState } from 'react';
import { createRoot } from 'react-dom/client';
import { BlockMark } from '../../website/src/components/BlockMark';
import { Ask, Meter, showDate, showSize, showTime } from '../../website/src/manager/ui';
import '../style.css';

// Only one person uses this, so it is in English only.
type Version = { id: string; version: string; minecraft: string; mods: number; included: string[]; size: number; sha256: string; added: number; downloads: number };
type Pack = { id: string; name: string; description: string; picture: number; live: string | null; downloads: number; versions: Version[] };
type Overview = {
  sync: { accounts: number; paid: number; used: number; promised: number; capacity: number } | null;
  disk: { free: number; size: number };
};
type SyncAccount = { id: string; name: string | null; picture: number; created: number; seen: number; paidUntil: number; unlimited: number; used: number; devices: number };
type Crash = { id: string; title: string; first: number; last: number; count: number; fixed: number | null };
type Report = { time: number; release: string; os: string; java: string; errors: { type: string; message: string; frames: string[] }[] };
type Session = { id: string; browser: string; created: number; seen: number; current: boolean };
type LogEntry = { time: number; admin: string; action: string; detail: string };

/** "1 pack", "2 packs". */
const count = (n: number, word: string, words = `${word}s`) => `${n} ${n === 1 ? word : words}`;

/** Set by Admin, which shows the sign-in page again when a session has ended. */
let onSignedOut = () => {};

/** Asks the dashboard's server. Its errors are written for the admin already. */
async function call<T>(method: string, path: string, body?: object | Blob): Promise<T> {
  const response = await fetch(`/admin/api/${path}`, {
    method,
    ...(body && { body: body instanceof Blob ? body : JSON.stringify(body) }),
  }).catch(() => {
    throw new Error('The server can not be reached');
  });
  const data = await response.json().catch(() => {
    throw new Error(`The server answered ${response.status}`);
  });
  if (response.status === 401) onSignedOut();
  // the cause is the server's short name for the error
  if (!response.ok) throw new Error(data.message, { cause: data.error });
  return data;
}

/** Loads something when a page opens. `state` is what to show until it is there, or the error. */
function useData<T>(path: string) {
  const [data, setData] = useState<T | null>(null);
  const [error, setError] = useState('');
  const load = useCallback(
    () => call<T>('GET', path).then((result) => { setData(result); setError(''); }, (problem) => setError(problem.message)),
    [path],
  );
  useEffect(() => void load(), [load]);
  return { data, error, setError, load, state: error ? <p role="alert">{error}</p> : data ? null : <p>Loading…</p> };
}

/** For a field that appears after a click, and is the only thing to do next. */
const focus = (input: HTMLInputElement | null) => input?.focus();

/** The six digits that signing in and dangerous actions need. */
const CodeField = ({ ref }: { ref?: Ref<HTMLInputElement> }) => (
  <label>
    Code from your authenticator app
    <input ref={ref} name="code" required inputMode="numeric" pattern="[0-9]{6}" maxLength={6} autoComplete="one-time-code" />
  </label>
);

/**
 * The code is asked after the password was right. Name and password stay in the form, hidden, so that password managers
 * see all of it when it is sent.
 */
function SignIn({ onDone }: { onDone: () => void }) {
  const [error, setError] = useState('');
  const [needsCode, setNeedsCode] = useState(false);
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = Object.fromEntries(new FormData(event.currentTarget));
    setBusy(true);
    try {
      await call('POST', 'session', form);
      onDone();
    } catch (problem) {
      const { message, cause } = problem as Error;
      setNeedsCode(needsCode || cause === 'code-needed');
      setError(cause === 'code-needed' ? '' : message);
      setBusy(false);
    }
  };
  return (
    <main className="manager sign-in">
      <h1>Kobyte admin</h1>
      <p>Sign in with your Kobyte account.</p>
      <form className="card" onSubmit={submit}>
        <div hidden={needsCode}>
          <label>
            Name
            <input name="name" required autoComplete="username" autoCapitalize="none" spellCheck={false} />
          </label>
          <label>
            Password
            <input name="password" type="password" required autoComplete="current-password" />
          </label>
        </div>
        {needsCode && <CodeField ref={focus} />}
        {error && <p role="alert">{error}</p>}
        <button type="submit" className="button" disabled={busy}>
          Sign in
        </button>
      </form>
    </main>
  );
}

/** What needs attention, and how full everything is. */
function OverviewPage() {
  const { data, state } = useData<Overview>('overview');
  const crashes = useData<Crash[]>('crashes');
  const packs = useData<Pack[]>('packs');
  if (!data) return state;
  const { sync, disk } = data;
  const open = crashes.data?.filter((crash) => !crash.fixed || crash.last > crash.fixed).length ?? 0;
  const waiting = packs.data?.filter((pack) => pack.versions[0] && pack.versions[0].id !== pack.live) ?? [];
  return (
    <>
      <h1>Overview</h1>
      <section className="card">
        <h2>To do</h2>
        <ul className="items">
          {!sync && <li>The sync server does not answer. Sync and crash reports don’t work right now.</li>}
          {waiting.map((pack) => (
            <li key={pack.id}>
              <span className="grow">
                {pack.name} {pack.versions[0]!.version} is uploaded but not published
              </span>
              <a href={`#packs/${pack.id}`}>Open</a>
            </li>
          ))}
          {open > 0 && (
            <li>
              <span className="grow">{count(open, 'crash', 'crashes')} to look at</span>
              <a href="#crashes">Open</a>
            </li>
          )}
          {sync && !waiting.length && !open && <li>Nothing. Everything is running.</li>}
        </ul>
      </section>
      <div className="halves">
        <section className="card">
          <h2>Sync</h2>
          {sync ? (
            <>
              <p>
                {count(sync.accounts, 'account')}, {sync.paid} with the paid plan. They use {showSize(sync.used)}.
              </p>
              <Meter used={sync.promised} all={sync.capacity} label={`${showSize(sync.promised)} of ${showSize(sync.capacity)} promised to accounts`} />
            </>
          ) : (
            <p>No answer</p>
          )}
        </section>
        <section className="card">
          <h2>Hard disk</h2>
          <p>Shared by sync, packs and all launcher versions.</p>
          <Meter used={disk.size - disk.free} all={disk.size} label={`${showSize(disk.free)} of ${showSize(disk.size)} free`} />
        </section>
      </div>
    </>
  );
}

/** What is asked before something is changed. `needsCode` is for what players notice or what can't be undone. */
type Question = { title: string; text: string; action: string; needsCode?: boolean; run: (form: FormData) => Promise<unknown> };

/** Opens the file picker. The server checks what is really in the file. */
const pick = (accept: string, use: (file: File) => void) => {
  const input = document.createElement('input');
  input.type = 'file';
  input.accept = accept;
  input.addEventListener('change', () => input.files?.[0] && use(input.files[0]));
  input.click();
};

/** The version players get, or undefined if the pack is hidden. */
const liveVersion = (pack: Pack) => pack.versions.find(({ id }) => id === pack.live);

/** All packs, in the order the launcher shows them. */
function PacksPage() {
  const { data, state, setError, load } = useData<Pack[]>('packs');
  const [busy, setBusy] = useState('');
  const upload = async (file: File) => {
    setBusy(`Uploading ${file.name}…`);
    try {
      const { pack } = await call<{ pack: string }>('POST', 'packs', file);
      location.hash = `#packs/${pack}`;
    } catch (problem) {
      setError((problem as Error).message);
      setBusy('');
    }
  };
  const move = (from: number, to: number) => {
    const ids = data!.map(({ id }) => id);
    ids.splice(to, 0, ...ids.splice(from, 1));
    call('POST', 'packs/order', { ids }).then(load, (problem) => setError(problem.message));
  };
  return (
    <>
      <div className="title">
        <h1>Packs</h1>
        <button type="button" className="button" disabled={Boolean(busy)} onClick={() => pick('.mrpack', upload)}>
          Upload a pack
        </button>
      </div>
      <p>Players see these in the launcher’s Kobyte tab, in this order. Export a pack in the launcher in the Modrinth format to get a file.</p>
      <p aria-live="polite">{busy}</p>
      {state}
      {data?.length === 0 && <p className="card">There are no packs yet. Upload the first one.</p>}
      {data?.map((pack, index) => {
        const live = liveVersion(pack);
        const newest = pack.versions[0];
        return (
          <article key={pack.id} className="card">
            <header>
              {pack.picture ? <img src={`/admin/api/packs/${pack.id}/picture?${pack.picture}`} alt="" /> : <BlockMark className="pack-icon" />}
              <div className="grow">
                <h2>
                  <a href={`#packs/${pack.id}`}>{pack.name}</a>
                </h2>
                <p>
                  {live ? `Online: ${live.version} for Minecraft ${live.minecraft}` : 'Not online'}
                  {newest && newest !== live && live && `. Version ${newest.version} is waiting`}
                </p>
                <p>{count(pack.downloads, 'download')}</p>
              </div>
              {data.length > 1 && (
                <div className="actions">
                  <button type="button" className="plain" disabled={index === 0} aria-label={`Move ${pack.name} up`} onClick={() => move(index, index - 1)}>
                    ↑
                  </button>
                  <button type="button" className="plain" disabled={index === data.length - 1} aria-label={`Move ${pack.name} down`} onClick={() => move(index, index + 1)}>
                    ↓
                  </button>
                </div>
              )}
              <a className="quiet" href={`#packs/${pack.id}`} aria-label={`Open ${pack.name}`}>
                Open
              </a>
            </header>
          </article>
        );
      })}
    </>
  );
}

/** One pack: its versions, texts and picture. */
function PackPage({ id }: { id: string }) {
  const { data, state, setError, load } = useData<Pack[]>('packs');
  const [question, setQuestion] = useState<Question | null>(null);
  const [note, setNote] = useState('');
  const pack = data?.find((entry) => entry.id === id);
  const attempt = async (before: string, after: string, work: () => Promise<unknown>) => {
    setNote(before);
    try {
      await work();
      await load();
      setNote(after);
    } catch (problem) {
      setError((problem as Error).message);
      setNote('');
    }
  };
  if (!pack) return state ?? <p>This pack does not exist any more. <a href="#packs">Back to all packs</a></p>;
  const live = liveVersion(pack);
  const publish = (version: Version) =>
    setQuestion({
      title: `Publish ${pack.name} ${version.version}?`,
      text: live ? `Players then get this one instead of ${live.version}.` : 'Everyone who opens the Kobyte tab can then install it.',
      action: 'Publish',
      needsCode: true,
      run: (form) => call('POST', `packs/${id}/publish`, { version: version.id, code: form.get('code') }),
    });
  return (
    <>
      <p>
        <a href="#packs">All packs</a>
      </p>
      <h1>{pack.name}</h1>
      <p>{count(pack.downloads, 'download')}. Only the number is counted, nothing about who downloads.</p>
      <p aria-live="polite">{note}</p>
      {state}
      <div className="columns">
        <section>
          <div className="title">
            <h2>Versions</h2>
            <button type="button" className="quiet" onClick={() => pick('.mrpack', (file) => attempt(`Uploading ${file.name}…`, 'Uploaded. Players get it after you publish it.', () => call('POST', `packs/${id}/versions`, file)))}>
              Upload a version
            </button>
          </div>
          <ul className="items card">
            {pack.versions.map((version, index) => (
              <li key={version.id}>
                <div className="grow">
                  <strong>{version.version}</strong> {version === live && <span className="live">Online</span>}
                  <small>
                    Minecraft {version.minecraft}, {count(version.mods, 'mod')}, {showSize(version.size)}, {showDate(version.added)}, {count(version.downloads, 'download')}
                  </small>
                  {version.included.length > 0 && (
                    <details>
                      <summary>{count(version.included.length, 'file')} not from Modrinth. May you share this?</summary>
                      <ul>
                        {version.included.map((name) => (
                          <li key={name}>{name}</li>
                        ))}
                      </ul>
                    </details>
                  )}
                </div>
                {version !== live && (
                  <>
                    <button type="button" className={index === 0 ? 'button' : 'plain'} onClick={() => publish(version)}>
                      Publish
                    </button>
                    <button
                      type="button"
                      className="plain"
                      onClick={() =>
                        setQuestion({
                          title: `Delete version ${version.version}?`,
                          text: 'You can’t go back to it afterwards.',
                          action: 'Delete',
                          run: () => call('DELETE', `packs/${id}/versions/${version.id}`),
                        })
                      }
                    >
                      Delete
                    </button>
                  </>
                )}
              </li>
            ))}
          </ul>
        </section>
        <aside>
          <section>
            <h2>What players see</h2>
            <form
              key={`${pack.name}\n${pack.description}`}
              onSubmit={(event) => {
                event.preventDefault();
                const form = Object.fromEntries(new FormData(event.currentTarget));
                void attempt('Saving…', 'Saved.', () => call('PATCH', `packs/${id}`, form));
              }}
            >
              <label>
                Name
                <input name="name" required maxLength={100} defaultValue={pack.name} />
              </label>
              <label>
                Description
                <textarea name="description" rows={4} maxLength={500} defaultValue={pack.description} />
              </label>
              <button type="submit" className="quiet">
                Save
              </button>
            </form>
          </section>
          <section>
            <h2>Picture</h2>
            <div className="picture">
              {pack.picture ? <img src={`/admin/api/packs/${id}/picture?${pack.picture}`} alt="" /> : <span>No picture yet</span>}
              <button type="button" className="quiet" onClick={() => pick('image/png', (file) => attempt('Uploading…', 'Saved.', () => call('PUT', `packs/${id}/picture`, file)))}>
                {pack.picture ? 'Change' : 'Add a PNG'}
              </button>
            </div>
          </section>
          <section>
            <h2>Take it away</h2>
            <p>Players who installed the pack keep it either way.</p>
            <div className="actions">
              {live && (
                <button type="button" className="quiet" onClick={() => attempt('Saving…', 'Hidden. You can publish it again any time.', () => call('POST', `packs/${id}/hide`))}>
                  Hide from players
                </button>
              )}
              <button
                type="button"
                className="quiet"
                onClick={() =>
                  setQuestion({
                    title: `Delete ${pack.name}?`,
                    text: 'This deletes the pack with all its versions. It can’t be undone.',
                    action: 'Delete',
                    needsCode: true,
                    run: (form) => call('DELETE', `packs/${id}`, { code: form.get('code') }),
                  })
                }
              >
                Delete
              </button>
            </div>
          </section>
        </aside>
      </div>
      {question && <AskAdmin question={question} onClose={() => { setQuestion(null); void load(); }} />}
    </>
  );
}

/** Asks before something is changed, with a field for the code if it is needed. */
function AskAdmin({ question, onClose }: { question: Question; onClose: () => void }) {
  return (
    <Ask title={question.title} action={question.action} cancel="Cancel" onYes={(form) => question.run(form).then(() => {})} onClose={onClose}>
      <p>{question.text}</p>
      {question.needsCode && <CodeField />}
    </Ask>
  );
}

/** Who uses sync, how much, and with which plan. */
function AccountsPage() {
  const { data, state, load } = useData<SyncAccount[]>('accounts');
  const [question, setQuestion] = useState<Question | null>(null);
  const [plan, setPlan] = useState<SyncAccount | null>(null);
  const [now] = useState(Date.now);
  return (
    <>
      <h1>Sync accounts</h1>
      <p>People choose a name and a password, and can add a picture. You can’t see their files or passwords here.</p>
      {state}
      {data?.length === 0 && <p>Nobody uses sync yet.</p>}
      <ul className="items card">
        {data?.map((account) => (
          <li key={account.id}>
            {account.picture ? (
              <img className="face" src={`/admin/api/accounts/${account.id}/picture`} alt="" />
            ) : (
              <span className="face" aria-hidden="true">
                {account.name?.[0]?.toUpperCase() ?? '?'}
              </span>
            )}
            <div className="grow">
              <strong>{account.name ?? account.id}</strong>
              <small>
                {showSize(account.used)}, {count(account.devices, 'device')}, last used {showDate(account.seen)}, made {showDate(account.created)}
                {account.unlimited ? ', no limit' : account.paidUntil > now && `, paid until ${showDate(account.paidUntil)}`}
              </small>
            </div>
            <button type="button" className="plain" onClick={() => setPlan(account)}>
              Plan
            </button>
            <button
              type="button"
              className="quiet"
              onClick={() =>
                setQuestion({
                  title: `Delete the account of ${account.name ?? account.id}?`,
                  text: 'All its files are gone at once, and nobody can bring them back.',
                  action: 'Delete',
                  needsCode: true,
                  run: (form) => call('DELETE', `accounts/${account.id}`, { code: form.get('code') }),
                })
              }
            >
              Delete
            </button>
          </li>
        ))}
      </ul>
      {plan && (
        <Ask
          title={`Plan of ${plan.name ?? plan.id}`}
          action="Save"
          cancel="Cancel"
          onYes={(form) => call('POST', `accounts/${plan.id}/plan`, { until: Date.parse(String(form.get('until'))) || 0, unlimited: form.has('unlimited') }).then(() => {})}
          onClose={() => { setPlan(null); void load(); }}
        >
          <label>
            Paid plan until (leave empty for the free plan)
            <input name="until" type="date" defaultValue={plan.paidUntil ? new Date(plan.paidUntil).toISOString().slice(0, 10) : ''} />
          </label>
          <label className="check">
            <input name="unlimited" type="checkbox" defaultChecked={Boolean(plan.unlimited)} />
            No limit
          </label>
        </Ask>
      )}
      {question && <AskAdmin question={question} onClose={() => { setQuestion(null); void load(); }} />}
    </>
  );
}

/** The single reports of one crash, written like Java writes them. */
function CrashReports({ id }: { id: string }) {
  const { data, state } = useData<Report[]>(`crashes/${id}`);
  return (
    <>
      {state}
      {data?.map((report, index) => (
        <div key={index}>
          <small>
            {showTime(report.time)}, {report.release}, {report.os}, Java {report.java}
          </small>
          <pre>{report.errors.map((error) => `${error.type}: ${error.message}\n${error.frames.map((frame) => `    at ${frame}`).join('\n')}`).join('\nCaused by: ')}</pre>
        </div>
      ))}
    </>
  );
}

/** Every kind of crash once. One that happens again after it was fixed is marked. */
function CrashesPage() {
  const { data, state, setError, load } = useData<Crash[]>('crashes');
  const [open, setOpen] = useState('');
  const act = (work: Promise<unknown>) => work.then(load, (problem) => setError(problem.message));
  return (
    <>
      <h1>Crash reports</h1>
      <p>Only from people who turned them on. The same crash is listed once, and reports are deleted after 90 days.</p>
      {state}
      {data?.length === 0 && <p>There are no crash reports.</p>}
      <ul className="items card">
        {data?.map((crash) => (
          <li key={crash.id}>
            <div className="grow">
              <strong>{crash.title}</strong> {crash.fixed && (crash.last > crash.fixed ? <span className="live">Came back</span> : 'Fixed')}
              <small>
                Happened {count(crash.count, 'time')}, last {showTime(crash.last)}, first {showDate(crash.first)}
              </small>
            </div>
            <button type="button" className="quiet" aria-expanded={open === crash.id} onClick={() => setOpen(open === crash.id ? '' : crash.id)}>
              Reports
            </button>
            <button type="button" className="plain" onClick={() => act(call('POST', `crashes/${crash.id}/fixed`, { fixed: !crash.fixed }))}>
              {crash.fixed ? 'Not fixed' : 'Mark as fixed'}
            </button>
            <button type="button" className="plain" onClick={() => act(call('DELETE', `crashes/${crash.id}`))}>
              Delete
            </button>
            {open === crash.id && (
              <div style={{ flexBasis: '100%', minInlineSize: 0 }}>
                <CrashReports id={crash.id} />
              </div>
            )}
          </li>
        ))}
      </ul>
    </>
  );
}

/** Open sessions, and what was done in the dashboard. */
function SecurityPage() {
  const sessions = useData<Session[]>('sessions');
  const log = useData<LogEntry[]>('log');
  return (
    <>
      <h1>Security</h1>
      <h2>Where you are signed in</h2>
      {sessions.state}
      <ul className="items card">
        {sessions.data?.map((session) => (
          <li key={session.id}>
            <div className="grow">
              {session.browser || 'Unknown browser'} {session.current && '(this one)'}
              <small>
                Since {showTime(session.created)}, last used {showTime(session.seen)}
              </small>
            </div>
            {!session.current && (
              <button type="button" className="quiet" onClick={() => call('DELETE', `sessions/${session.id}`).then(sessions.load, (problem) => sessions.setError(problem.message))}>
                Sign out
              </button>
            )}
          </li>
        ))}
      </ul>
      <h2>What happened</h2>
      {log.state}
      <ul className="items card">
        {log.data?.map((entry, index) => (
          <li key={index}>
            <div className="grow">
              {entry.action} {entry.detail && `(${entry.detail})`}
              <small>
                {entry.admin}, {showTime(entry.time)}
              </small>
            </div>
          </li>
        ))}
      </ul>
    </>
  );
}

/** The name in the address, the name in the menu and the page. */
const pages = { overview: ['Overview', OverviewPage], packs: ['Packs', PacksPage], accounts: ['Accounts', AccountsPage], crashes: ['Crashes', CrashesPage], security: ['Security', SecurityPage] } as const;
type PageName = keyof typeof pages;
/** What the address asks for, or the overview if there is no such page. */
function current(): { page: PageName; id?: string } {
  const [page = '', id] = location.hash.slice(1).split('/');
  return page in pages ? { page: page as PageName, ...(id && { id }) } : { page: 'overview' };
}

/** Shows the sign-in page or the dashboard. */
function Admin() {
  const [signedIn, setSignedIn] = useState<boolean | null>(null);
  const [{ page, id }, setPlace] = useState(current);
  useEffect(() => {
    onSignedOut = () => setSignedIn(false);
    call('GET', 'session').then(() => setSignedIn(true), () => setSignedIn(false));
    const change = () => setPlace(current());
    addEventListener('hashchange', change);
    return () => removeEventListener('hashchange', change);
  }, []);
  if (signedIn === null) return <main>Loading…</main>;
  if (!signedIn) return <SignIn onDone={() => setSignedIn(true)} />;
  const Page = pages[page][1];
  return (
    <div className="admin manager">
      <header>
        <a className="brand" href="#overview">
          <BlockMark className="brand-mark" />
          Kobyte admin
        </a>
        <nav>
          {Object.entries(pages).map(([name, [title]]) => (
            <a key={name} href={`#${name}`} aria-current={name === page ? 'page' : undefined}>
              {title}
            </a>
          ))}
          <a href="/">Website</a>
        </nav>
        <button type="button" className="plain" onClick={() => call('DELETE', 'session').finally(() => setSignedIn(false))}>
          Sign out
        </button>
      </header>
      <main>{page === 'packs' && id ? <PackPage key={id} id={id} /> : <Page />}</main>
    </div>
  );
}

// The same choice as on the website, which has the switch for it
const theme = localStorage.getItem('theme');
if (theme) document.documentElement.dataset.theme = theme;

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <Admin />
  </StrictMode>,
);
