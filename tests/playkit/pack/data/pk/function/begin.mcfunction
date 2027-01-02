# Starts a scene: clean arena, day, clear weather, the player in the middle. The owner of the dog is the player; a run
# with no player (the server check) uses the owner already in storage pk:tmp.
function pk:cleanup
time set 6000
weather clear
effect clear @s
tp @s 0 100 0
execute if entity @s[type=player] run data modify storage pk:tmp owner set from entity @s UUID
