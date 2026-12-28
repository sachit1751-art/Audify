import type { AudifyElectronApi } from "../electron/preload";

declare global {
  interface Window {
    audifyElectron?: AudifyElectronApi;
  }
}

export {};
