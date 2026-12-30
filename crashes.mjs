// Crash reports of people who turned them on. The launcher sends them with Sentry's library, so this reads its format,
// but only keeps the crash itself: no address, no name, no list of what was done before.
import { gunzipSync } from 'node:zlib';
import { code, DAY, hash, readBytes, Refused } from './shared.mjs';

/** Older reports are deleted, as the privacy page says. */
const keepDays = 90;
/** How many reports of the same crash are kept, the newest ones. */
const perGroup = 20;
/** So that nobody can fill the disk with made-up crashes. */
const mostGroups = 2000;

/** Messages often contain paths, and paths contain names. */
export function scrub(text) {
  return String(text ?? '')
    .replace(/([\\/](?:home|users|benutzer)[\\/])(?:[^\\/:"'\n]+(?=[\\/])|[^\\/:"'\s]+)/gi, '$1NAME')
    .replace(/[^\s@"'<>]+@[^\s@"'<>]+\.\w+/g, 'EMAIL')
    .replace(/\b\d{1,3}(\.\d{1,3}){3}\b/g, 'ADDRESS')
    .replace(/(?<![\w:])(?:[\da-f]{0,4}:){3,7}[\da-f]{0,4}(?![\w:])/gi, 'ADDRESS')
    .replace(/[\w-]{32,}/g, 'KEY')
    .slice(0, 1000);
}

// Versions look like addresses to scrub(), so these only keep what a version can have.
const short = (text) => (/^[\w.@+() /-]{1,100}$/.test(text ?? '') ? text.trim() : '?');
const name = (text) => (/^[\w.$<>/-]{1,200}$/.test(text ?? '') ? text : '?');

/** The first event of an envelope: a line about the envelope, then for each item a line about it and its content. */
function readEvent(data) {
  let at = data.indexOf(10) + 1;
  while (at > 0 && at < data.length) {
    const end = data.indexOf(10, at);
    if (end < 0) break;
    const item = JSON.parse(data.subarray(at, end).toString());
    const next = data.indexOf(10, end + 1);
    const stop = Number.isInteger(item.length) ? end + 1 + item.length : next < 0 ? data.length : next;
    if (item.type === 'event') return JSON.parse(data.subarray(end + 1, stop).toString());
    at = stop + 1;
  }
  return null;
}

/** Only what helps to find the mistake. Returns null if this isn't about a crash. */
function simplify(event) {
  const errors = (Array.isArray(event?.exception?.values) ? event.exception.values : []).slice(-5).map((error) => ({
    type: name([error?.module, error?.type].filter(Boolean).join('.')),
    message: scrub(error?.value),
    // Sentry puts the place of the crash last
    frames: (Array.isArray(error?.stacktrace?.frames) ? error.stacktrace.frames : [])
      .slice(-40)
      .reverse()
      .map((frame) => `${name(frame?.module)}.${name(frame?.function)}:${Number.isInteger(frame?.lineno) ? frame.lineno : '?'}`),
  }));
  if (!errors.length) return null;
  const tags = event.tags ?? {};
  return {
    errors: errors.reverse(),
    release: short(event.release),
    os: short(`${tags['os.name'] ?? ''} ${tags['os.version'] ?? ''}`),
    java: short(tags['java.version']),
  };
}

/** Receives, groups and deletes crash reports. They are in the database of the sync server. */
export function createCrashes(db) {
  db.exec(`
    CREATE TABLE IF NOT EXISTS crashes (
      id TEXT PRIMARY KEY, title TEXT NOT NULL, first INTEGER NOT NULL, last INTEGER NOT NULL, count INTEGER NOT NULL,
      fixed INTEGER
    ) STRICT;
    CREATE TABLE IF NOT EXISTS crash_reports (
      id TEXT PRIMARY KEY, crash TEXT NOT NULL REFERENCES crashes ON DELETE CASCADE, time INTEGER NOT NULL,
      report TEXT NOT NULL
    ) STRICT;
  `);
  const get = (sql, ...values) => db.prepare(sql).get(...values);
  const all = (sql, ...values) => db.prepare(sql).all(...values);
  const run = (sql, ...values) => db.prepare(sql).run(...values);

  return {
    async receive(request) {
      let event;
      try {
        const data = await readBytes(request, 300_000);
        event = readEvent(request.headers['content-encoding'] === 'gzip' ? gunzipSync(data, { maxOutputLength: 2_000_000 }) : data);
      } catch (error) {
        if (error instanceof Refused) throw error;
        throw new Refused(400, 'bad-report', 'This crash report is not valid');
      }
      const report = simplify(event);
      // Sentry's library also sends other things. They are thrown away.
      if (!report) return {};
      const [error] = report.errors;
      // The same crash has the same kind and place. Line numbers change with every version.
      const id = hash([error.type, ...error.frames.slice(0, 5).map((frame) => frame.replace(/:[^:]*$/, ''))].join('\n')).slice(0, 16);
      const now = Date.now();
      if (!get('SELECT 1 FROM crashes WHERE id = ?', id)) {
        if (get('SELECT count(*) AS n FROM crashes').n >= mostGroups) throw new Refused(507, 'full', 'There is no place for more reports');
        run('INSERT INTO crashes VALUES (?, ?, ?, ?, 0, NULL)', id, error.type, now, now);
      }
      run('UPDATE crashes SET last = ?, count = count + 1 WHERE id = ?', now, id);
      run('INSERT INTO crash_reports VALUES (?, ?, ?, ?)', code(16), id, now, JSON.stringify(report));
      run(
        `DELETE FROM crash_reports WHERE crash = ?1 AND rowid NOT IN
           (SELECT rowid FROM crash_reports WHERE crash = ?1 ORDER BY rowid DESC LIMIT ?2)`,
        id, perGroup,
      );
      return {};
    },
    clean() {
      const old = Date.now() - keepDays * DAY;
      run('DELETE FROM crash_reports WHERE time < ?', old);
      run('DELETE FROM crashes WHERE last < ?', old);
    },
    list: () => all('SELECT * FROM crashes ORDER BY last DESC'),
    details: (id) =>
      all('SELECT time, report FROM crash_reports WHERE crash = ? ORDER BY rowid DESC', id).map(({ time, report }) => ({
        time,
        ...JSON.parse(report),
      })),
    setFixed: (id, fixed) => run('UPDATE crashes SET fixed = ? WHERE id = ?', fixed ? Date.now() : null, id).changes > 0,
    remove: (id) => run('DELETE FROM crashes WHERE id = ?', id).changes > 0,
  };
}
