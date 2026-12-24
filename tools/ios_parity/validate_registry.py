#!/usr/bin/env python3
"""Validate Audify's Android/iOS feature-parity registry and PR declarations."""

from __future__ import annotations

import argparse
import json
import os
import re
import sys
from pathlib import Path
from typing import Any

import yaml


ROOT = Path(__file__).resolve().parents[2]
DEFAULT_REGISTRY = ROOT / "ios-parity" / "features.yml"
FEATURE_ID_RE = re.compile(r"^[A-Z]{2,5}-\d{3}$")
COMMIT_RE = re.compile(r"^[0-9a-f]{40}$")

PARITY_STATUSES = {
    "not_started",
    "in_progress",
    "parity_passed",
    "blocked_platform",
    "blocked_provider",
    "android_changed_ios_update_required",
    "not_in_scope_separate_target",
    "not_current_android_feature",
}

ANDROID_MATURITY = {
    "source_backed",
    "source_backed_external_dependency",
    "documented_source_backed",
    "partial_or_verification_pending",
    "source_backed_device_verification_pending",
    "not_current_android",
    "separate_android_target",
    "boundary_requires_confirmation",
}

IOS_SCOPES = {
    "required",
    "required_with_external_dependency_handling",
    "current_subset_then_follow_android_completion",
    "excluded_until_android_ships",
    "separate_apple_product_target",
    "preserve_product_boundary",
    "required_carplay_equivalent",
}

REQUIRED_FEATURE_FIELDS = (
    "category",
    "title",
    "contract",
    "android_maturity",
    "android_status",
    "android_evidence",
    "ios_scope",
    "parity_status",
)

PRODUCT_CODE_PREFIXES = (
    "core/app/src/",
    "shared/src/",
    "sharedUi/src/",
    "platforms/",
    "core/native/",
    "core/backend/",
    "docs/features/",
)
PRODUCT_CODE_EXACT_PATHS = {
    "build.gradle.kts",
    "settings.gradle.kts",
    "gradle.properties",
    "core/app/build.gradle.kts",
    "shared/build.gradle.kts",
    "sharedUi/build.gradle.kts",
}


class UniqueKeyLoader(yaml.SafeLoader):
    """SafeLoader variant that rejects duplicate YAML keys instead of hiding them."""


def _construct_unique_mapping(
    loader: UniqueKeyLoader, node: yaml.MappingNode, deep: bool = False
) -> dict[Any, Any]:
    mapping: dict[Any, Any] = {}
    for key_node, value_node in node.value:
        key = loader.construct_object(key_node, deep=deep)
        try:
            duplicate = key in mapping
        except TypeError as exc:
            raise yaml.constructor.ConstructorError(
                "while constructing a mapping",
                node.start_mark,
                "found an unhashable key",
                key_node.start_mark,
            ) from exc
        if duplicate:
            raise yaml.constructor.ConstructorError(
                "while constructing a mapping",
                node.start_mark,
                f"duplicate key {key!r}",
                key_node.start_mark,
            )
        mapping[key] = loader.construct_object(value_node, deep=deep)
    return mapping


UniqueKeyLoader.add_constructor(
    yaml.resolver.BaseResolver.DEFAULT_MAPPING_TAG, _construct_unique_mapping
)


def _is_nonempty_string(value: Any) -> bool:
    return isinstance(value, str) and bool(value.strip())


def load_registry(path: Path) -> dict[str, Any]:
    if not path.is_file():
        raise ValueError(f"Registry file does not exist: {path}")
    try:
        with path.open("r", encoding="utf-8") as stream:
            data = yaml.load(stream, Loader=UniqueKeyLoader)
    except (OSError, UnicodeError, yaml.YAMLError) as exc:
        raise ValueError(f"Could not parse {path}: {exc}") from exc
    if not isinstance(data, dict):
        raise ValueError("Registry root must be a YAML mapping.")
    return data


def validate_registry(data: dict[str, Any]) -> list[str]:
    errors: list[str] = []

    if data.get("registry_version") != 1:
        errors.append("registry_version must be 1.")
    if data.get("product") != "Audify":
        errors.append("product must be 'Audify'.")

    reference = data.get("android_reference")
    if not isinstance(reference, dict):
        errors.append("android_reference must be a mapping.")
    else:
        if reference.get("branch") != "main":
            errors.append("android_reference.branch must be 'main'.")
        commit = reference.get("commit")
        if not isinstance(commit, str) or not COMMIT_RE.fullmatch(commit):
            errors.append("android_reference.commit must be a full 40-character commit SHA.")

    acceptance = data.get("acceptance_contract")
    if not isinstance(acceptance, list) or not acceptance or any(
        not _is_nonempty_string(item) for item in acceptance
    ):
        errors.append("acceptance_contract must be a non-empty list of strings.")

    sync_policy = data.get("sync_policy")
    if not isinstance(sync_policy, list) or not sync_policy or any(
        not _is_nonempty_string(item) for item in sync_policy
    ):
        errors.append("sync_policy must be a non-empty list of strings.")

    features = data.get("features")
    if not isinstance(features, dict):
        errors.append("features must be a mapping keyed by stable feature ID.")
        return errors

    if len(features) < 159:
        errors.append(f"Expected at least 159 audited feature records; found {len(features)}.")

    for feature_id, feature in features.items():
        prefix = f"{feature_id}"
        if not isinstance(feature_id, str) or not FEATURE_ID_RE.fullmatch(feature_id):
            errors.append(f"{prefix}: ID must match PREFIX-000 (uppercase letters and three digits).")
        if not isinstance(feature, dict):
            errors.append(f"{prefix}: feature record must be a mapping.")
            continue

        for field in REQUIRED_FEATURE_FIELDS:
            if not _is_nonempty_string(feature.get(field)):
                errors.append(f"{prefix}: missing or empty required field '{field}'.")

        maturity = feature.get("android_maturity")
        if not isinstance(maturity, str) or maturity not in ANDROID_MATURITY:
            errors.append(f"{prefix}: unknown android_maturity '{maturity}'.")

        ios_scope = feature.get("ios_scope")
        if not isinstance(ios_scope, str) or ios_scope not in IOS_SCOPES:
            errors.append(f"{prefix}: unknown ios_scope '{ios_scope}'.")

        status = feature.get("parity_status")
        if not isinstance(status, str) or status not in PARITY_STATUSES:
            errors.append(f"{prefix}: unknown parity_status '{status}'.")

        if not _is_nonempty_string(feature.get("android_evidence")):
            errors.append(f"{prefix}: android_evidence must not be empty.")

        if status == "not_current_android_feature":
            if ios_scope != "excluded_until_android_ships":
                errors.append(f"{prefix}: not-current Android features must be excluded_until_android_ships.")
            if maturity != "not_current_android":
                errors.append(f"{prefix}: not-current parity status requires not_current_android maturity.")

        if status == "not_in_scope_separate_target" and ios_scope != "separate_apple_product_target":
            errors.append(f"{prefix}: separate-target status requires separate_apple_product_target scope.")

        if maturity == "separate_android_target" and ios_scope != "separate_apple_product_target":
            errors.append(f"{prefix}: separate Android target must be explicitly classified as a separate Apple target.")

        if status == "parity_passed":
            evidence = feature.get("parity_evidence")
            if not isinstance(evidence, list) or not evidence or any(
                not _is_nonempty_string(item) for item in evidence
            ):
                errors.append(f"{prefix}: parity_passed requires non-empty parity_evidence entries.")

        if status == "android_changed_ios_update_required" and not _is_nonempty_string(
            feature.get("ios_follow_up")
        ):
            errors.append(f"{prefix}: Android changes awaiting iOS require an ios_follow_up tracker.")

    deferred = data.get("not_current_or_deferred_android_scope")
    if not isinstance(deferred, list) or len(deferred) < 14:
        errors.append("not_current_or_deferred_android_scope must retain at least 14 audited roadmap boundaries.")
    else:
        known_ids = set(features)
        for index, item in enumerate(deferred):
            if not isinstance(item, dict) or not _is_nonempty_string(item.get("item")):
                errors.append(f"Deferred record {index + 1} must have an item description.")
                continue
            related = item.get("related", [])
            if not isinstance(related, list):
                errors.append(f"Deferred record {index + 1}: related must be a list.")
                continue
            unknown = [
                feature_id
                for feature_id in related
                if not isinstance(feature_id, str) or feature_id not in known_ids
            ]
            if unknown:
                errors.append(
                    f"Deferred record {index + 1}: unknown related IDs: "
                    f"{', '.join(str(item) for item in unknown)}."
                )

    # Guard a recently discovered Android Auto capability against accidental omission.
    auto_albums = features.get("SYS-010")
    if not isinstance(auto_albums, dict):
        errors.append("SYS-010 is required for Android Auto saved-albums browsing.")
    else:
        contract = str(auto_albums.get("contract", "")).lower()
        if "android auto" not in contract or "album" not in contract:
            errors.append("SYS-010 must describe Android Auto saved-albums browsing.")
        if auto_albums.get("ios_scope") != "required_carplay_equivalent":
            errors.append("SYS-010 must retain the Apple CarPlay equivalent scope.")

    return errors


def validate_pr_impact(data: dict[str, Any]) -> list[str]:
    errors: list[str] = []
    changed_files_raw = os.environ.get("CHANGED_FILES_JSON", "[]")
    try:
        changed_files = json.loads(changed_files_raw)
    except json.JSONDecodeError as exc:
        return [f"CHANGED_FILES_JSON is not valid JSON: {exc}"]

    if not isinstance(changed_files, list) or any(not isinstance(p, str) for p in changed_files):
        return ["CHANGED_FILES_JSON must be a JSON array of file paths."]

    normalized_paths = [path.replace("\\", "/").lstrip("./") for path in changed_files]
    code_changed = any(
        path.startswith(PRODUCT_CODE_PREFIXES) or path in PRODUCT_CODE_EXACT_PATHS
        for path in normalized_paths
    )
    if not code_changed:
        return errors

    body = os.environ.get("PR_BODY", "")
    section_match = re.search(
        r"(?ims)^##\s+Android/iOS parity impact\s*\n(.*?)(?=^##\s+|\Z)", body
    )
    if not section_match:
        return [
            "This pull request changes product code and must include the '## Android/iOS parity impact' section."
        ]

    section = section_match.group(1)
    affected_match = re.search(r"(?im)^\s*Affected feature IDs\s*:\s*(.+?)\s*$", section)
    action_match = re.search(r"(?im)^\s*iOS action\s*:\s*(.+?)\s*$", section)
    if not affected_match:
        errors.append("Parity section must include 'Affected feature IDs: ...'.")
    if (
        not action_match
        or len(action_match.group(1).strip()) < 8
        or "<" in action_match.group(1)
        or ">" in action_match.group(1)
    ):
        errors.append("Parity section must include a meaningful 'iOS action: ...' declaration.")

    if not affected_match:
        return errors

    raw_ids = affected_match.group(1).strip()
    if raw_ids.lower() == "none":
        reason_match = re.search(r"(?im)^\s*Reason\s*:\s*(.+?)\s*$", section)
        if (
            not reason_match
            or len(reason_match.group(1).strip()) < 12
            or "<" in reason_match.group(1)
            or ">" in reason_match.group(1)
        ):
            errors.append("When no feature ID is affected, include a meaningful 'Reason: ...'.")
        return errors

    ids = [item.strip().strip("`") for item in raw_ids.split(",") if item.strip()]
    if not ids:
        errors.append("List at least one feature ID, or write 'none' with a reason.")
        return errors

    if len(ids) != len(set(ids)):
        errors.append("Affected feature IDs must not contain duplicates.")

    features = data.get("features", {})
    unknown = [feature_id for feature_id in ids if feature_id not in features]
    malformed = [feature_id for feature_id in ids if not FEATURE_ID_RE.fullmatch(feature_id)]
    if malformed:
        errors.append(f"Malformed feature IDs: {', '.join(malformed)}.")
    if unknown:
        errors.append(f"Unknown feature IDs: {', '.join(unknown)}.")

    return errors


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--registry", type=Path, default=DEFAULT_REGISTRY)
    parser.add_argument(
        "--check-pr-impact",
        action="store_true",
        help="Require a valid parity-impact declaration when PR product code changed.",
    )
    args = parser.parse_args()

    try:
        data = load_registry(args.registry)
    except ValueError as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1

    errors = validate_registry(data)
    if args.check_pr_impact:
        errors.extend(validate_pr_impact(data))

    if errors:
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        print(f"Registry validation failed with {len(errors)} error(s).", file=sys.stderr)
        return 1

    features = data["features"]
    print(
        "Registry valid: "
        f"{len(features)} feature IDs, "
        f"{len({item['category'] for item in features.values()})} categories, "
        f"{len(data['not_current_or_deferred_android_scope'])} deferred/not-current records."
    )
    if args.check_pr_impact:
        print("PR parity-impact declaration valid (or no product-code paths changed).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
