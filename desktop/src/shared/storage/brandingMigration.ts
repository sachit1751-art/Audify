/**
 * Move browser storage keys from the legacy namespace to Audify.
 * Values are copied before old keys are removed so interrupted migrations
 * can safely resume on the next launch.
 */
export function migrateLegacyBrandingStorage(): void {
  if (typeof window === "undefined") return;

  try {
    const storage = window.localStorage;
    const legacyKeys: string[] = [];
    for (let index = 0; index < storage.length; index += 1) {
      const key = storage.key(index);
      if (key?.startsWith("liner_") || key?.startsWith("liner:")) {
        legacyKeys.push(key);
      }
    }

    for (const oldKey of legacyKeys) {
      const newKey = oldKey.replace(/^liner(?=[_:])/, "audify");
      if (storage.getItem(newKey) === null) {
        const value = storage.getItem(oldKey);
        if (value !== null) {
          storage.setItem(
            newKey,
            value.replaceAll('"signOutWithLiner"', '"signOutWithAudify"'),
          );
        }
      }
      storage.removeItem(oldKey);
    }
  } catch {
    // Storage may be unavailable in restricted contexts; the app can still run.
  }
}
