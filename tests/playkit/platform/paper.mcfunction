# Paper keeps the profile as a string in the Bukkit data container:
#   paper/.../DoggoPlugin.java:32 (NamespacedKey "profile" of plugin MCDoggoMod), core NativeDogTransfer.java:31 (PAPER_PROFILE).
# The perks read it when the wolf joins the world: PaperDogLooks.java:43, PaperDogQuirks.java:26.
# A summoned tame wolf has 8 health. Taming gives 40, so this does too (Wolf.applyTamingSideEffects).
$summon minecraft:wolf $(pos) {Owner:$(owner),Tags:["pk_dog"],PersistenceRequired:1b,attributes:[{id:"minecraft:max_health",base:40.0d}],BukkitValues:{"mcdoggomod:profile":"$(profile)"}}
