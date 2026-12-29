// Small parts that the manager, the Android app and the dashboard share.
import { type FormEvent, type ReactNode, useEffect, useRef, useState } from 'react';
import { localeOf } from '../locale';

const locale = localeOf(document.documentElement.lang);
export const showDate = (time: number) => new Date(time).toLocaleDateString(locale, { dateStyle: 'medium' });
export const showTime = (time: number) => new Date(time).toLocaleString(locale, { dateStyle: 'medium', timeStyle: 'short' });
/** "1.2 GB", in steps of 1000, like disks are sold. */
export function showSize(bytes: number) {
  const units = ['B', 'kB', 'MB', 'GB', 'TB'];
  const step = bytes < 1000 ? 0 : Math.min(Math.floor(Math.log10(bytes) / 3), 4);
  return `${(bytes / 1000 ** step).toLocaleString(locale, { maximumFractionDigits: 1 })} ${units[step]}`;
}

/** How full something is. From 90 % on, it has a warning colour. */
export function Meter({ used, all, label }: { used: number; all: number; label: string }) {
  return (
    <div className="space">
      <meter min={0} max={all} high={all * 0.9} value={used} aria-label={label} />
      <p>{label}</p>
    </div>
  );
}

/** A question before something that can't be undone. The browser's own dialog keeps the focus inside. */
export function Ask({ title, children, action, cancel, wide, onYes, onClose }: {
  title: string;
  children: ReactNode;
  action: string;
  cancel: string;
  /** As much room as there is. */
  wide?: boolean;
  onYes: (form: FormData) => Promise<void>;
  onClose: () => void;
}) {
  const dialog = useRef<HTMLDialogElement>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  useEffect(() => dialog.current?.showModal(), []);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setBusy(true);
    try {
      await onYes(form);
      onClose();
    } catch (problem) {
      setError((problem as Error).message);
      setBusy(false);
    }
  };
  return (
    <dialog ref={dialog} className={wide ? 'wide' : undefined} onClose={onClose} aria-labelledby="ask">
      <form onSubmit={submit}>
        <h2 id="ask">{title}</h2>
        {children}
        {error && <p role="alert">{error}</p>}
        <div className="actions">
          <button type="button" className="quiet" onClick={() => dialog.current?.close()}>
            {cancel}
          </button>
          <button type="submit" className="button" disabled={busy}>
            {action}
          </button>
        </div>
      </form>
    </dialog>
  );
}
