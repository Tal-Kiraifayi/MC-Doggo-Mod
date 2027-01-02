# NeoForge keeps the profile as an attachment, a compound with one field "value":
#   neoforge/.../DoggoMod.java:52-54 (attachment "profile"), DogProfileAttachment.java:16-20 (key and codec), NativeDogTransfer.java:41.
# The perks read it when the wolf joins the world: NeoForgeDogLooks.java:42, NeoForgeDogQuirks.java:20.
$summon minecraft:wolf ~2 ~ ~ {Owner:$(owner),Tags:["pk_dog"],PersistenceRequired:1b,"neoforge:attachments":{"mc_doggo_mod:profile":{value:"$(profile)"}}}
