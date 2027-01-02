# sleeping_guardian
function pk:begin
data modify storage pk:tmp profile set value "2|german_shepherd|COMPANION|german_shepherd|german_shepherd|TAMED"
function pk:dog
setblock 6 100 0 minecraft:red_bed[part=foot,facing=east]
setblock 7 100 0 minecraft:red_bed[part=head,facing=east]
time set 12600
summon minecraft:zombie 15 100 0 {Tags:["pk_prop"],NoAI:1b,PersistenceRequired:1b}
