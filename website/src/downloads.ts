// Counts the downloads of the launcher on the download page, for the number at its end. Our server only gets that there was
// one more: no name of the file, and nothing about who it was. It leaves out the ones of a signed-in admin.
const counted = new Set<string>();

addEventListener('click', (event) => {
  const link = (event.target as Element).closest?.<HTMLAnchorElement>('.download-page a[download]');
  // the same file twice is most likely the same person who tries again
  if (!link || counted.has(link.href)) return;
  counted.add(link.href);
  fetch('/sync/downloads', { method: 'POST', keepalive: true }).catch(() => {});
});

/** Writes the number into the sentence that is there. It stays hidden without one. */
export async function showDownloads(place: HTMLElement) {
  const response = await fetch('/sync/downloads').catch(() => null);
  const { downloads = 0 } = response?.ok ? ((await response.json()) as { downloads?: number }) : {};
  if (downloads < 2) return; // the sentence says "times"
  place.querySelector('strong')!.textContent = downloads.toLocaleString(document.documentElement.lang);
  place.dataset.total = String(downloads);
  if (place.style.visibility === 'visible') return; // theme.js had it from before a reload
  place.style.visibility = 'visible';
  place.animate({ opacity: [0, 1] }, 250);
}
