// Names, addresses and switches of the website. Texts are in text.ts.
import { bugs } from '../package.json';

export const siteName = 'Kobyte Launcher';
/** Without a slash at the end. */
export const siteUrl = 'https://kobyte.master3307.org';

/** The only place the address is defined is "bugs.email" in package.json. */
export const contactEmail = bugs.email;

export const repoUrl = 'https://github.com/Master3307/KobyteLauncher';
export const issuesUrl = bugs.url;
export const releasesUrl = `${repoUrl}/releases`;
export const licenceUrl = `${repoUrl}/blob/master/LICENSE`;
/** Where "View my other projects" leads for now. */
export const projectsUrl = 'https://github.com/Master3307?tab=repositories';
export const claudeUrl = 'https://claude.com/claude-code';
export const upstreamUrl = 'https://github.com/ATLauncher/ATLauncher';

/** The demo without sign-in, a pre-release on GitHub. Not linked any more once `released` is true. */
export const demoUrl = `${releasesUrl}/tag/v0.1.0.0`;

/** Set to true only after Mojang has approved sign-in and a release is approved. */
export const released: boolean = false;

/** How to check a release signature. Must be filled in before `released` is true. */
export const signing: { keyUrl: string; command: string } | null = {
  keyUrl: '/files/kobyte-release.pem',
  command: 'openssl dgst -sha256 -verify kobyte-release.pem -signature FILE.sig FILE',
};

/** Who is responsible for the website and launcher, shown on the privacy pages. */
export const responsible = 'Korbinian Hirmer';

/** Update whenever the terms change. */
export const termsUpdated = '2026-12-25';

/** Update whenever the privacy pages change. */
export const privacyUpdated = '2026-12-25';
