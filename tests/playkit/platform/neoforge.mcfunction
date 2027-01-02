# NeoForge keeps the profile as an attachment, a compound with one field "value":
#   neoforge/.../DoggoMod.java:52-54 (attachment "profile"), DogProfileAttachment.java:16-20 (key and codec), NativeDogTransfer.java:41.
# The perks read it when the wolf joins the world: NeoForgeDogLooks.java:42, NeoForgeDogQuirks.java:20.
# A summoned tame wolf has 8 health. Taming gives 40, so this does too (Wolf.applyTamingSideEffects).
$summon minecraft:wolf $(pos) {Owner:$(owner),Tags:["pk_dog"],PersistenceRequired:1b,attributes:[{id:"minecraft:max_health",base:40.0d}],"neoforge:attachments":{"mc_doggo_mod:profile":{value:"$(profile)"}}}
