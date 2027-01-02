# Takes 4 hearts from the player in the arena. Scheduled, so it runs without one: the place finds them.
execute as @a[x=0,y=100,z=0,distance=..20] run damage @s 8 minecraft:generic
