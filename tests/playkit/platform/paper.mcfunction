# Paper keeps the profile as a string in the Bukkit data container:
#   paper/.../DoggoPlugin.java:32 (NamespacedKey "profile" of plugin MCDoggoMod), core NativeDogTransfer.java:31 (PAPER_PROFILE).
# The perks read it when the wolf joins the world: PaperDogLooks.java:43, PaperDogQuirks.java:26.
$summon minecraft:wolf ~2 ~ ~ {Owner:$(owner),Tags:["pk_dog"],PersistenceRequired:1b,BukkitValues:{"mcdoggomod:profile":"$(profile)"}}
