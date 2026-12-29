// Names, addresses and switches of the website. Texts are in src/locales.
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
/** The same page as Constants.DONATION_URL in the launcher and .github/FUNDING.yml. */
export const donationUrl = 'https://ko-fi.com/master3307';
/** The Weblate of MrKoby07, where everybody can translate the launcher, the website and the app. */
export const translateUrl = 'https://weblate.master3307.org/engage/kobyte/';
export const claudeUrl = 'https://claude.com/claude-code';
export const upstreamUrl = 'https://github.com/ATLauncher/ATLauncher';

/**
 * Set to true only after Mojang has approved sign-in and a release is approved. Until then the download page offers the
 * early versions on GitHub and says what doesn't work yet.
 */
export const released: boolean = false;

/**
 * Where else people can get the launcher. The install guide only shows what is true, so set one to true once it is online:
 * packages is our repository for apt and dnf (packaging/linux/repository), taps the one for Homebrew and Scoop
 * (packaging/stores), winget Microsoft's list.
 */
export const channels: { packages: boolean; taps: boolean; winget: boolean } = { packages: false, taps: false, winget: false };

/** How to check a release signature. Must be filled in before `released` is true. */
export const signing: { keyUrl: string; command: string } | null = {
  keyUrl: '/files/kobyte-release.pem',
  command: 'openssl dgst -sha256 -verify kobyte-release.pem -signature FILE.sig FILE',
};

/** Who is responsible for the website and launcher, shown on the privacy pages. */
export const responsible = 'Korbinian Hirmer';

/** Update whenever the terms change. */
export const termsUpdated = '2026-12-29';

/** Update whenever the privacy pages change. */
export const privacyUpdated = '2026-12-29';
