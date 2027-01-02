# sleeping_guardian
function pk:begin
data modify storage pk:tmp profile set value "2|german_shepherd|COMPANION|german_shepherd|german_shepherd|TAMED"
function pk:dog
gamerule players_sleeping_percentage 101
setblock 0 100 2 minecraft:red_bed[part=foot,facing=south]
setblock 0 100 3 minecraft:red_bed[part=head,facing=south]
time set 13000
summon minecraft:zombie 18 100 3 {Tags:["pk_prop"],NoAI:1b,PersistenceRequired:1b}
