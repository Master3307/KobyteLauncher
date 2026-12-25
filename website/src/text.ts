// Short texts in both languages. The long pages are in src/pages: Privacy.tsx and Privacy.de.tsx, and so on.
const en = {
  meta: {
    home: {
      title: 'Kobyte Launcher',
      description:
        'A free, open-source launcher for Minecraft: Java Edition modpacks. In development, with no public release yet.',
    },
    download: {
      title: 'Download | Kobyte Launcher',
      description: 'Release status and downloads of Kobyte Launcher for Windows, macOS and Linux.',
    },
    privacy: {
      title: 'Privacy | Kobyte Launcher',
      description:
        'What data Kobyte Launcher, this website and the downloads handle, where it is stored and how to delete it.',
    },
    support: {
      title: 'Support | Kobyte Launcher',
      description: 'How to report bugs and security problems, and answers to common questions.',
    },
    terms: {
      title: 'Terms | Kobyte Launcher',
      description: 'What you may do with Kobyte Launcher, and what I can and cannot promise.',
    },
    notFound: { title: 'Page not found | Kobyte Launcher', description: 'This page does not exist.' },
  },
  nav: { label: 'Main', home: 'Home', download: 'Download', docs: 'Docs', privacy: 'Privacy', support: 'Support', dark: 'Dark mode' },
  skipLink: 'Skip to content',
  footer: { label: 'Footer', source: 'Source code', licence: 'GPL-3.0 licence', terms: 'Terms' },
  open: 'Still open:',
  home: {
    tagline: 'Set up Minecraft modpacks, keep each one separate, and take them with you.',
    status: 'The launcher is in development. There is no public release yet.',
    viewSource: 'View the source code',
    releaseStatus: 'Release status',
    featuresTitle: 'What the code does today',
    features: [
      ['Find modpacks', 'Search and install packs from Modrinth, Feed The Beast and Technic.'],
      ['Pick a mod loader', 'Fabric, Forge, NeoForge, Quilt and Legacy Fabric.'],
      ['Keep things separate', 'Every instance has its own mods, worlds and settings, and can be backed up.'],
      ['Move instances', 'Import and export Modrinth packs and MultiMC instances.'],
      ['Run a server', 'Set up a server from a modpack and start it from the same window.'],
      ['Change the look', 'Light and dark themes, including all four Catppuccin flavours.'],
    ],
    notReady:
      'Not ready yet: Microsoft sign-in under the Kobyte name. It needs approval from Mojang before anyone can play with it.',
    sourceTitle: 'Open source',
    sourceText: 'Kobyte Launcher is free software. You can read, change and share its code.',
    authorTitle: 'Who makes it',
    authorText: 'Has the ideas, decides what gets built and runs this website.',
    claudeText: 'An AI by Anthropic. It writes the code for the changes in this fork, together with MrKoby07.',
    claudeLink: 'About Claude Code',
    projects: 'View my other projects',
  },
  docs: {
    label: 'Documentation',
    onThisPage: 'On this page',
    unreleased: 'There is no release yet. These guides describe the current code, and installing may still change.',
    groups: { start: 'Getting started', guides: 'Guides' },
  },
  notFound: {
    title: 'Page not found',
    text: 'This address does not exist. It may be misspelled, or the page may have moved.',
    home: 'Go to the home page',
  },
  download: {
    title: 'Download',
    inDevelopment: 'In development',
    inDevelopmentText:
      'There is nothing to download yet. The first release needs Mojang’s approval for Microsoft sign-in, and then a final check.',
    loading: 'Loading the latest version. If nothing appears, get it from GitHub:',
    failed: 'The release details could not be loaded. You can get every version from GitHub:',
    version: 'Version',
    released: 'Released:',
    planned: 'Planned for every version',
    choose: 'Choose your download',
    systems: { windows: 'Windows', macos: 'macOS', linux: 'Linux', other: 'Any system with Java' },
    formats: {
      'windows-setup': 'Setup (recommended)',
      'windows-portable': 'Portable',
      'macos-app': 'Application',
      'linux-deb': 'Debian/Ubuntu (.deb)',
      'linux-rpm': 'Fedora/RHEL (.rpm)',
      'linux-aur': 'AUR package',
      'linux-aur-bin': 'AUR package (prebuilt)',
      'linux-flathub': 'Flathub',
      jar: 'Jar',
    },
    check: 'Check your download',
    signature: 'Signature file',
    checkSignature: 'Check the signature with this command:',
    publicKey: 'Public key',
    notes: 'Release notes',
    source: 'Source code of this version',
    older: 'Older versions',
    olderText: 'Old versions don’t get fixes. Use them only if the latest one causes you a problem.',
    mirror: 'Mirror on GitHub Releases',
  },
};

const de: typeof en = {
  meta: {
    home: {
      title: 'Kobyte Launcher: Startseite',
      description:
        'Ein kostenloser Open-Source-Launcher für Modpacks der Minecraft: Java Edition. In Entwicklung, noch nicht veröffentlicht.',
    },
    download: {
      title: 'Herunterladen | Kobyte Launcher',
      description: 'Stand der Veröffentlichung und Downloads von Kobyte Launcher für Windows, macOS und Linux.',
    },
    privacy: {
      title: 'Datenschutz | Kobyte Launcher',
      description:
        'Welche Daten Kobyte Launcher, diese Website und die Downloads verarbeiten, wo sie liegen und wie du sie löschst.',
    },
    support: {
      title: 'Hilfe | Kobyte Launcher',
      description: 'So meldest du Fehler und Sicherheitslücken. Dazu Antworten auf häufige Fragen.',
    },
    terms: {
      title: 'Nutzungsbedingungen | Kobyte Launcher',
      description: 'Was du mit Kobyte Launcher tun darfst und was ich versprechen kann und was nicht.',
    },
    notFound: { title: 'Seite nicht gefunden | Kobyte Launcher', description: 'Diese Seite gibt es nicht.' },
  },
  nav: {
    label: 'Hauptmenü',
    dark: 'Dunkler Modus',
    home: 'Start',
    download: 'Herunterladen',
    docs: 'Anleitung',
    privacy: 'Datenschutz',
    support: 'Hilfe',
  },
  skipLink: 'Zum Inhalt springen',
  footer: { label: 'Fußzeile', source: 'Quellcode', licence: 'GPL-3.0-Lizenz', terms: 'Nutzungsbedingungen' },
  open: 'Noch offen:',
  home: {
    tagline: 'Richte Minecraft-Modpacks ein, halte sie getrennt und nimm sie überallhin mit.',
    status: 'Der Launcher ist in Entwicklung und noch nicht veröffentlicht.',
    viewSource: 'Quellcode ansehen',
    releaseStatus: 'Stand der Veröffentlichung',
    featuresTitle: 'Was der Code heute kann',
    features: [
      ['Modpacks finden', 'Suche und installiere Modpacks von Modrinth, Feed The Beast und Technic.'],
      ['Mod-Loader wählen', 'Fabric, Forge, NeoForge, Quilt und Legacy Fabric.'],
      ['Alles getrennt halten', 'Jede Instanz hat eigene Mods, Welten und Einstellungen und lässt sich sichern.'],
      ['Instanzen mitnehmen', 'Importiere und exportiere Modrinth-Modpacks und MultiMC-Instanzen.'],
      ['Server betreiben', 'Richte einen Server aus einem Modpack ein und starte ihn im selben Fenster.'],
      ['Aussehen ändern', 'Helle und dunkle Designs, darunter alle vier Catppuccin-Varianten.'],
    ],
    notReady:
      'Noch nicht fertig: die Microsoft-Anmeldung unter dem Namen Kobyte. Erst wenn Mojang sie genehmigt, kann man mit dem Launcher spielen.',
    sourceTitle: 'Open Source',
    sourceText: 'Kobyte Launcher ist freie Software. Du darfst den Code lesen, ändern und weitergeben.',
    authorTitle: 'Wer dahintersteckt',
    authorText: 'Hat die Ideen, entscheidet, was gebaut wird, und betreibt diese Website.',
    claudeText: 'Eine KI von Anthropic. Sie schreibt zusammen mit MrKoby07 den Code für die Änderungen in diesem Fork.',
    claudeLink: 'Mehr über Claude Code',
    projects: 'Meine anderen Projekte ansehen',
  },
  docs: {
    label: 'Anleitung',
    onThisPage: 'Auf dieser Seite',
    unreleased:
      'Es gibt noch keine Veröffentlichung. Die Anleitung beschreibt den aktuellen Code, und die Installation kann sich noch ändern. Fett gedruckt sind die englischen Bezeichnungen im Launcher.',
    groups: { start: 'Erste Schritte', guides: 'Anleitungen' },
  },
  notFound: {
    title: 'Seite nicht gefunden',
    text: 'Diese Adresse gibt es nicht. Vielleicht ist sie falsch geschrieben oder die Seite ist umgezogen.',
    home: 'Zur Startseite',
  },
  download: {
    title: 'Herunterladen',
    inDevelopment: 'In Entwicklung',
    inDevelopmentText:
      'Es gibt noch nichts zum Herunterladen. Für die erste Version muss Mojang die Microsoft-Anmeldung genehmigen, danach folgt eine letzte Prüfung.',
    loading: 'Die neueste Version wird geladen. Falls nichts erscheint, findest du sie auf GitHub:',
    failed: 'Die Angaben zur Version konnten nicht geladen werden. Alle Versionen findest du auf GitHub:',
    version: 'Version',
    released: 'Veröffentlicht:',
    planned: 'Für jede Version geplant',
    choose: 'Wähle deinen Download',
    systems: { windows: 'Windows', macos: 'macOS', linux: 'Linux', other: 'Jedes System mit Java' },
    formats: {
      'windows-setup': 'Setup (empfohlen)',
      'windows-portable': 'Portable',
      'macos-app': 'App',
      'linux-deb': 'Debian/Ubuntu (.deb)',
      'linux-rpm': 'Fedora/RHEL (.rpm)',
      'linux-aur': 'AUR-Paket',
      'linux-aur-bin': 'AUR-Paket (fertig gebaut)',
      'linux-flathub': 'Flathub',
      jar: 'Jar',
    },
    check: 'Prüfe deinen Download',
    signature: 'Signaturdatei',
    checkSignature: 'Prüfe die Signatur mit diesem Befehl:',
    publicKey: 'Öffentlicher Schlüssel',
    notes: 'Versionshinweise',
    source: 'Quellcode dieser Version',
    older: 'Ältere Versionen',
    olderText: 'Alte Versionen bekommen keine Fehlerbehebungen. Nimm sie nur, wenn die neueste bei dir Probleme macht.',
    mirror: 'Alternativer Download über GitHub Releases',
  },
};

export const texts = { en, de };
export type Lang = keyof typeof texts;

/** English pages have no prefix, German ones start with /de. */
export const localPath = (lang: Lang, path: string) =>
  lang === 'en' ? path : `/de${path === '/' ? '' : path}`;
