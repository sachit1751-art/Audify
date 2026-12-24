"""Regression tests for the Audify iOS parity registry gate."""

from __future__ import annotations

import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from tools.ios_parity.validate_registry import (
    DEFAULT_REGISTRY,
    load_registry,
    validate_pr_impact,
    validate_registry,
)


class RegistryValidationTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls) -> None:
        cls.registry = load_registry(DEFAULT_REGISTRY)

    def test_current_registry_passes(self) -> None:
        self.assertEqual(validate_registry(self.registry), [])

    def test_android_auto_saved_albums_remains_in_baseline(self) -> None:
        self.assertIn("SYS-010", self.registry["features"])
        feature = self.registry["features"]["SYS-010"]
        self.assertEqual(feature["ios_scope"], "required_carplay_equivalent")

    def test_duplicate_yaml_keys_are_rejected(self) -> None:
        with tempfile.TemporaryDirectory() as temp_dir:
            duplicate_file = Path(temp_dir) / "duplicate.yml"
            duplicate_file.write_text(
                "registry_version: 1\nregistry_version: 1\n",
                encoding="utf-8",
            )
            with self.assertRaises(ValueError):
                load_registry(duplicate_file)

    def test_autoplay_is_current_android_scope(self) -> None:
        feature = self.registry["features"]["PLAY-005"]
        self.assertEqual(feature["android_maturity"], "source_backed")
        self.assertEqual(feature["ios_scope"], "required")
        self.assertEqual(feature["parity_status"], "not_started")

    def test_pr_with_product_code_requires_parity_section(self) -> None:
        with patch.dict(
            os.environ,
            {
                "CHANGED_FILES_JSON": '["core/app/src/main/Example.kt"]',
                "PR_BODY": "## What changed?\nAdded a playback behavior.\n",
            },
            clear=False,
        ):
            errors = validate_pr_impact(self.registry)
        self.assertTrue(any("parity impact" in error.lower() for error in errors))

    def test_valid_feature_declaration_passes(self) -> None:
        body = (
            "## Android/iOS parity impact\n"
            "Affected feature IDs: PLAY-001, PLAY-002\n"
            "iOS action: Updated both implementations in this PR.\n"
        )
        with patch.dict(
            os.environ,
            {
                "CHANGED_FILES_JSON": '["shared/src/commonMain/kotlin/Playback.kt"]',
                "PR_BODY": body,
            },
            clear=False,
        ):
            errors = validate_pr_impact(self.registry)
        self.assertEqual(errors, [])

    def test_unknown_feature_id_is_rejected(self) -> None:
        body = (
            "## Android/iOS parity impact\n"
            "Affected feature IDs: DOES-NOT-EXIST\n"
            "iOS action: Tracked in issue #123.\n"
        )
        with patch.dict(
            os.environ,
            {
                "CHANGED_FILES_JSON": '["platforms/ios/AppleApp.swift"]',
                "PR_BODY": body,
            },
            clear=False,
        ):
            errors = validate_pr_impact(self.registry)
        self.assertTrue(any("Unknown feature IDs" in error for error in errors))

    def test_no_affected_feature_requires_reason(self) -> None:
        body = (
            "## Android/iOS parity impact\n"
            "Affected feature IDs: none\n"
            "iOS action: No iOS work is needed.\n"
        )
        with patch.dict(
            os.environ,
            {
                "CHANGED_FILES_JSON": '["core/native/CMakeLists.txt"]',
                "PR_BODY": body,
            },
            clear=False,
        ):
            errors = validate_pr_impact(self.registry)
        self.assertTrue(any("Reason:" in error for error in errors))

    def test_unedited_template_placeholders_are_rejected(self) -> None:
        template = (
            "## Android/iOS parity impact\n"
            "Affected feature IDs: <comma-separated IDs from the registry, or none>\n"
            "iOS action: <updated in this PR / tracked in issue #123 / already at parity>\n"
            "Reason: <required when no feature ID is affected>\n"
        )
        with patch.dict(
            os.environ,
            {
                "CHANGED_FILES_JSON": '["core/app/src/main/Example.kt"]',
                "PR_BODY": template,
            },
            clear=False,
        ):
            errors = validate_pr_impact(self.registry)
        self.assertTrue(errors)

    def test_docs_only_change_does_not_require_code_declaration(self) -> None:
        with patch.dict(
            os.environ,
            {
                "CHANGED_FILES_JSON": '["README.md"]',
                "PR_BODY": "Documentation-only change.",
            },
            clear=False,
        ):
            errors = validate_pr_impact(self.registry)
        self.assertEqual(errors, [])


if __name__ == "__main__":
    unittest.main()
