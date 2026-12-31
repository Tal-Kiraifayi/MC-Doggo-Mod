#!/usr/bin/env python3
"""Tests of check_client_optional.py: what Doggo does today passes; anything else is refused by the rule named here."""

import contextlib
import io
from pathlib import Path
import tempfile
import unittest

from check_client_optional import JAVA_RULES, MANIFEST_RULES, findings, main

ALLOWED_JAVA = (
    "DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);",
    "DeferredRegister.create(\n    NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);",
    'Component.literal("Bring It")',
    'String side = "CLIENT";',
)
REFUSED_JAVA = (
    ("registered content", "DeferredRegister.createItems(MOD_ID)"),
    ("registered content", "DeferredRegister.create(\n    Registries.SOUND_EVENT, MOD_ID);"),
    ("registered content", "private void add(RegisterEvent event) {}"),
    ("registered content", "modBus.addListener((RegisterEvent event) -> add(event));"),
    ("registered content", "modBus.addListener(RegisterEvent.class, event -> add(event));"),
    ("registered content", "Registry.register(BuiltInRegistries.ITEM, id, item);"),
    ("registered content", "private void add(NewRegistryEvent event) {}"),
    ("registered content", "private void add(NewDatapackRegistryEvent event) {}"),
    ("registered content", "private void add(RegisterDataMapTypesEvent event) {}"),
    ("network payload", "modBus.addListener(RegisterPayloadHandlersEvent.class, event -> add(event));"),
    ("network payload", 'new PayloadRegistrar("1")'),
    ("network payload", 'event.registrar("1").playToClient(TYPE, CODEC, handler);'),
    ("network payload", 'var sender = event.registrar("1");\nsender = sender.optional();'),
    ("network payload", 'event.registrar("1").playToClient(A, B, c);\nother.optional();'),
    ("synced attachment", 'AttachmentType.builder(() -> "").sync(STREAM_CODEC).build()'),
    ("synced entity data", "SynchedEntityData.defineId(Wolf.class, EntityDataSerializers.STRING)"),
    ("translated text", 'Component.translatable("mc_doggo_mod.message")'),
)
ALLOWED_MANIFEST = ('type = "required"\nside = "BOTH"', 'type="required"\nside="BOTH"')
REFUSED_MANIFEST = (
    ("dependency side", 'side = "CLIENT"'),
    ("dependency side", '{ modId = "minecraft", side = "SERVER" }'),
    ("dependency type", 'type = "optional"'),
    ("display test", 'displayTest = "MATCH_VERSION"'),
    ("extended enum", 'enumExtensions = "META-INF/enumextensions.json"'),
    ("feature flag", 'featureFlags = "META-INF/feature_flags.json"'),
)


class RulesTest(unittest.TestCase):
    def assert_fired(self, expected, text, rules):
        with self.subTest(text):
            self.assertEqual(expected, {name for _, name in findings(text, rules)})

    def test_allowed(self):
        for text in ALLOWED_JAVA:
            self.assert_fired(set(), text, JAVA_RULES)
        for text in ALLOWED_MANIFEST:
            self.assert_fired(set(), text, MANIFEST_RULES)

    def test_refused_by_the_named_rule_only(self):
        for name, text in REFUSED_JAVA:
            self.assert_fired({name}, text, JAVA_RULES)
        for name, text in REFUSED_MANIFEST:
            self.assert_fired({name}, text, MANIFEST_RULES)

    def test_every_rule_has_a_refused_case(self):
        self.assertEqual({*JAVA_RULES, *MANIFEST_RULES}, {name for name, _ in REFUSED_JAVA + REFUSED_MANIFEST})

    def test_finding_names_its_line(self):
        self.assertEqual([(3, "translated text")], findings("\n\nComponent.translatable(key)", JAVA_RULES))


class MainTest(unittest.TestCase):
    def setUp(self):
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name)

    def write(self, path, text):
        file = self.root / path
        file.parent.mkdir(parents=True, exist_ok=True)
        file.write_text(text, encoding="utf-8")

    def test_good_folder_passes(self):
        self.write("neoforge/src/main/java/Good.java", ALLOWED_JAVA[0])
        self.write("neoforge/src/main/resources/META-INF/neoforge.mods.toml", ALLOWED_MANIFEST[0])
        output = io.StringIO()
        with contextlib.redirect_stdout(output):
            main(self.root)
        self.assertEqual("No rule fired in 2 source files\n", output.getvalue())

    def test_bad_folder_stops_and_names_each_place(self):
        self.write("paper/src/main/java/Bad.java", '\nComponent.translatable("key")')
        self.write("neoforge/src/main/resources/META-INF/neoforge.mods.toml", 'side = "CLIENT"')
        with self.assertRaises(SystemExit) as stop:
            main(self.root)
        self.assertIn("paper/src/main/java/Bad.java:2: translated text", stop.exception.code)
        self.assertIn("META-INF/neoforge.mods.toml:1: dependency side", stop.exception.code)

    def test_folder_without_sources_stops(self):
        with self.assertRaisesRegex(SystemExit, "nothing was checked"):
            main(self.root)


if __name__ == "__main__":
    unittest.main()
