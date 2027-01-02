# Starts a scene: clean arena, the same rules and the same player every time. Storage pk:tmp gets the dog's place (fixed,
# so that a sitting dog stays where the scene put it) and, when a player runs it, the owner. A run with no player (the
# server check) uses the owner already in storage.
function pk:cleanup
gamerule advance_time false
gamerule advance_weather false
gamerule spawn_monsters false
gamerule players_sleeping_percentage 100
gamerule natural_health_regeneration true
difficulty normal
time set 6000
weather clear
gamemode survival @s
effect clear @s
effect give @s minecraft:instant_health 1 10 true
effect give @s minecraft:saturation 1 20 true
tp @s 0 100 0
data modify storage pk:tmp pos set value "2 100 0"
execute if entity @s[type=player] run data modify storage pk:tmp owner set from entity @s UUID
