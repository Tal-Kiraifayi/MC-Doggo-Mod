#!/usr/bin/env python3
"""Tests of check_client_optional.py: what a client without the mod can handle passes, anything else is named."""

import unittest

from check_client_optional import shut_out

ALLOWED = {
    "attachment types, saved and not synced":
        "DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);",
    "text written out": 'Component.literal("Bring It")',
    "a payload marked optional": 'event.registrar("1")\n    .optional()\n    .playToClient(TYPE, CODEC, handler);',
}
REFUSED = {
    "items": "DeferredRegister.createItems(MOD_ID)",
    "a registry other than attachment types": "DeferredRegister.create(\n    Registries.SOUND_EVENT, MOD_ID);",
    "a register event": "private void add(RegisterEvent event) {}",
    "a direct registration": "Registry.register(BuiltInRegistries.ITEM, id, item);",
    "a new registry": "private void add(NewRegistryEvent event) {}",
    "a data map": "private void add(RegisterDataMapTypesEvent event) {}",
    "a synced attachment": "AttachmentType.builder(() -> \"\").sync(STREAM_CODEC).build()",
    "a payload not marked optional": 'event.registrar("1").playToClient(TYPE, CODEC, handler);',
    "one of two payloads not marked optional":
        'event.registrar("1").optional().playToClient(A, B, c);\nevent.registrar("2").playToClient(D, E, f);',
    "synced entity data": "SynchedEntityData.defineId(Wolf.class, EntityDataSerializers.STRING)",
    "translated text": 'Component.translatable("mc_doggo_mod.message")',
    "an extended enum": 'enumExtensions = "META-INF/enumextensions.json"',
    "a feature flag": 'featureFlags = "META-INF/feature_flags.json"',
}


class ShutOutTest(unittest.TestCase):
    def test_allowed(self):
        for name, text in ALLOWED.items():
            with self.subTest(name):
                self.assertEqual([], shut_out(text))

    def test_refused(self):
        for name, text in REFUSED.items():
            with self.subTest(name):
                self.assertEqual(1, len(shut_out(text)))

    def test_finding_names_its_line(self):
        self.assertEqual(3, shut_out("\n\nComponent.translatable(key)")[0][0])


if __name__ == "__main__":
    unittest.main()
