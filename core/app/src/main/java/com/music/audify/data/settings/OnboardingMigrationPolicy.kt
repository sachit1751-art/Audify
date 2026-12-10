package com.music.audify.data.settings

/** A package installed recently is a first run, even if Android restored preferences. */
internal fun isFreshPackageInstall(firstInstallTime: Long, lastUpdateTime: Long): Boolean =
    lastUpdateTime - firstInstallTime <= 60_000L

/** Existing preference keys are evidence of an upgrade, not a first install. */
internal fun shouldCompleteOnboardingForExistingInstall(
    currentPreferenceKeys: Set<String>,
    legacyPreferenceKeys: Set<String>,
    onboardingKey: String,
    migrationKey: String,
): Boolean {
    if (onboardingKey in currentPreferenceKeys) return false
    val existingKeys = currentPreferenceKeys - migrationKey
    return existingKeys.isNotEmpty() || legacyPreferenceKeys.isNotEmpty()
}

/** A restored settings backup must not make a reinstall look like an app update. */
internal fun shouldMigrateLegacyOnboardingCompletion(
    firstInstallTime: Long,
    lastUpdateTime: Long,
    legacyCompleted: Boolean,
): Boolean = legacyCompleted && lastUpdateTime - firstInstallTime > 60_000L

/** A non-empty preference file is never a first install, even if it only has a migration marker. */
internal fun shouldSeedFirstInstallDefaults(
    currentPreferenceKeys: Set<String>,
    isPackageUpdate: Boolean = false,
): Boolean = currentPreferenceKeys.isEmpty() && !isPackageUpdate

/** An existing explicit performance choice must survive upgrades from versions without the marker. */
internal fun shouldApplyHighPerformanceDefault(
    currentPreferenceKeys: Set<String>,
    highPerformanceKey: String,
): Boolean = highPerformanceKey !in currentPreferenceKeys

/** Recover a partially completed migration only when the marker is the sole target key. */
internal fun shouldRecoverLegacyPreferencesFromMarkerOnlyStore(
    currentPreferenceKeys: Set<String>,
    legacyPreferenceKeys: Set<String>,
    migrationKey: String,
): Boolean = currentPreferenceKeys == setOf(migrationKey) && legacyPreferenceKeys.isNotEmpty()

/** Restore only legacy values whose current destination still equals a known first-install default. */
internal fun legacyPreferenceKeysOverwrittenByFirstInstallDefaults(
    currentValues: Map<String, Any?>,
    legacyValues: Map<String, Any?>,
    firstInstallDefaults: Map<String, Any>,
): Set<String> = firstInstallDefaults.keys.filterTo(mutableSetOf()) { key ->
    currentValues[key] == firstInstallDefaults[key] &&
        legacyValues.containsKey(key) &&
        legacyValues[key] != firstInstallDefaults[key]
}

/** Recover even a small number of lost preferences once the seeded-default pattern is established. */
internal fun shouldRecoverPreferencesLostToFirstInstallSeeding(
    highPerformanceDefaultApplied: Boolean,
    matchingDefaultCount: Int,
    restoreKeyCount: Int,
): Boolean = highPerformanceDefaultApplied && matchingDefaultCount >= 12 && restoreKeyCount > 0

/** Never overwrite a destination preference; import only keys not already present. */
internal fun legacyPreferenceKeysToImport(currentPreferenceKeys: Set<String>, legacyPreferenceKeys: Set<String>): Set<String> =
    legacyPreferenceKeys - currentPreferenceKeys
