# Audify Android/iOS Feature Parity Registry

This directory is the machine-readable acceptance contract for **one Audify product** running on Android and Apple platforms. Android is the reference implementation. The iOS implementation may use different system APIs and internal code, but it must preserve the same user-visible capability, behavior, settings, defaults, data semantics, and failure states.

## Source of truth

- [`features.yml`](features.yml) is the canonical registry. Do not maintain a second hand-edited feature list elsewhere.
- Every capability has a stable ID. Keep IDs when titles or implementation locations change; add IDs for genuinely new capabilities rather than repurposing old ones.
- The registry currently contains **159 feature records across 15 categories**. Of these, **152 are in the iPhone/CarPlay parity scope** (including external-provider handling and Android capabilities that are still being verified); four are explicitly not current Android features, two are separate Apple Watch/Apple TV product targets, and one preserves an existing product boundary. Another 14 roadmap records document deferred or not-current work without turning it into a current iOS requirement.
- The current baseline is Android `main` at `2c0012a68e0660960fbea9011a0917d343e0f240`, reconciled for the saved-albums Android Auto addition at `d8b08d154672fd619d1f8d0aea66fa7e747f1898`.
- The iPhone parity set includes required capabilities, external-provider capabilities, currently shipped subsets with Android follow-up, and the relevant Apple CarPlay equivalent. Separate Apple TV and Apple Watch targets are not silently included in iPhone-app scope.

## Important boundaries

Feature/update parity is **not** the same as synchronizing a user's playlists, settings, downloads, queue, listening history, or pet data between their devices. Cloud synchronization of personal data is not an existing product capability and requires a separate product decision. The parity registry tracks whether both platform builds implement the same product.

Android TV and Wear OS are separate Android products. Their equivalents (Apple TV and Apple Watch) require separate scope decisions. iOS system integrations should provide the closest supported Apple equivalent; any unavailable integration must be documented and approved rather than silently omitted.

## Field guide

| Field | Meaning |
|---|---|
| `android_maturity` | Whether the Android capability is source-backed, provider-dependent, partially verified, planned, or a separate target. |
| `android_status` | Human-readable maturity and caveats for the current Android implementation. |
| `android_evidence` | Source paths and documents to inspect when validating the Android behavior. |
| `ios_scope` | Whether the feature is required, provider-dependent, currently partial on Android, excluded until Android ships it, or a separate Apple target. |
| `parity_status` | Current iOS implementation/parity state. |
| `precondition` | A guard that must be satisfied before implementation or scope can change. |

Allowed `parity_status` values:

| Status | Meaning |
|---|---|
| `not_started` | Required iOS work has not started or passed parity validation. |
| `in_progress` | iOS work is underway; parity is not established. |
| `parity_passed` | Contract, tests, and required device checks have passed with evidence recorded. |
| `blocked_platform` | An Apple platform/API limitation is being investigated; an approved exception is not implied. |
| `blocked_provider` | A third-party provider, account, region, API, or terms limitation is blocking verification. |
| `android_changed_ios_update_required` | Android changed; iOS must be updated before the change can be considered synchronized. |
| `not_in_scope_separate_target` | Requires a separately approved Apple TV/Apple Watch or other product target. |
| `not_current_android_feature` | Not a current Android capability; it is not an iOS parity requirement until Android ships it. |

Do not mark a feature `parity_passed` because a screen compiles or a control is visible. Record meaningful evidence under `parity_evidence` (test names/results, device and OS checks, provider state, and relevant build/run references). Platform exceptions require a written rationale and explicit approval.

## Development workflow

1. Before changing Android product code, identify the affected feature IDs and update the Android contract/evidence if behavior changed.
2. Update the iOS implementation in the same change where practical. Otherwise set `parity_status: android_changed_ios_update_required` and link the follow-up issue in `ios_follow_up`.
3. Keep shared logic in common KMP source sets only when its dependencies and behavior are genuinely portable. Android-specific and Apple-specific adapters remain in their respective source sets.
4. Add shared tests for shared rules and platform tests for OS integrations. Test on the physical iPhone when behavior depends on device APIs, audio routes, background execution, storage, or permissions.
5. The `iOS parity registry` GitHub workflow validates registry integrity and requires a parity-impact declaration in pull requests that change product code.
6. The integration branch is `platform/ios`; do not develop directly on `main`. Bring new Android changes from `main` into `platform/ios` deliberately and reconcile affected feature IDs.

## Validation

Run locally from the repository root:

```powershell
python -m pip install "PyYAML>=6,<7"
python tools/ios_parity/validate_registry.py
```

For a pull-request impact declaration, the CI validator also consumes the PR body and changed-file list. The template section must state affected IDs, the iOS action, and a reason when no feature ID is affected.

## Updating the Android baseline

When `main` advances, do not simply rewrite `android_reference.commit`. Audit the delta first, determine whether it introduces, changes, removes, or merely refactors capabilities, update feature contracts/evidence and stable IDs as needed, then record the new baseline commit. A code refactor with no product behavior change does not require a new feature ID, but its parity impact must still be declared in the pull request.
