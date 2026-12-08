# Minecraft version policy

Doggo targets the latest stable Minecraft Java Edition release or the immediately preceding stable release (N−1). Pick one target for each Doggo release and build both supported platforms against it.

The v0.3.0 target is Minecraft Java Edition 26.3 and Java 25. This matches Hallonia’s Paper 26.3 build 273 test world. At the time of this decision, Mojang lists 26.4 as the latest release and 26.3 as N−1.

Minecraft 1.21.1 remains the target of the historical v0.2.0 release. It cannot load the Hallonia 26.3 test world. Use a copy of the world for playtests and keep the existing versioned dog profile data during the upgrade.
