// How Capacitor packs the built page into the Android app.
import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'org.master3307.kobyte',
  appName: 'Kobyte',
  webDir: 'dist/phone',
  loggingBehavior: 'debug',
};

export default config;
