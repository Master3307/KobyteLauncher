import { type ReactNode, useId } from 'react';
import { Emoji } from './Emoji';

export interface Option {
  value: string;
  label: string;
  /** A file in src/emoji. */
  emoji?: string;
  /** Leads to another page instead of choosing something. */
  href?: string;
  /** The language of that page, if it is another one. */
  lang?: string;
}

/**
 * The one dropdown for everything: the website's header, My Kobyte and the Android app. It is a popover, so the browser opens
 * and closes it, also without JavaScript. public/dropdown.js adds the arrow keys.
 *
 * With `icon`, the button shows only that and not what is chosen.
 */
export function Dropdown({ label, options, value, onChange, icon, className = '' }: {
  label: string;
  options: Option[];
  value?: string;
  onChange?: (value: string) => void;
  icon?: ReactNode;
  className?: string;
}) {
  const id = useId();
  const chosen = options.find((option) => option.value === value);
  const isLinks = options.some(({ href }) => href);
  return (
    <div className={`dropdown ${className}`}>
      <button type="button" className="dropdown-button" popoverTarget={id} aria-haspopup={isLinks ? undefined : 'listbox'} aria-label={chosen ? `${label}: ${chosen.label}` : label}>
        {icon ?? (
          <>
            {chosen?.emoji && <Emoji name={chosen.emoji} />}
            {chosen?.label}
          </>
        )}
      </button>
      <div id={id} popover="auto" className="dropdown-list" role={isLinks ? undefined : 'listbox'} aria-label={isLinks ? undefined : label}>
        {options.map((option) => {
          const content = (
            <>
              {option.emoji && <Emoji name={option.emoji} />}
              {option.label}
            </>
          );
          return option.href ? (
            <a key={option.value} href={option.href} hrefLang={option.lang} lang={option.lang} aria-current={option === chosen ? 'true' : undefined}>
              {content}
            </a>
          ) : (
            // <option> only works in the browser's own dropdown
            // oxlint-disable-next-line jsx-a11y/prefer-tag-over-role
            <button key={option.value} type="button" role="option" value={option.value} aria-selected={option === chosen} onClick={() => onChange?.(option.value)}>
              {content}
            </button>
          );
        })}
      </div>
    </div>
  );
}
