# Brings the mob of the scene to where it sets the dog off: the chicken 4 blocks from the dog, wherever it has strolled; the
# zombie beside the bed of sleeping_guardian.
execute at @e[tag=pk_dog,limit=1] run tp @e[type=minecraft:chicken,tag=pk_prop] ~4 100 ~
tp @e[type=minecraft:zombie,tag=pk_prop] 2 100 3
