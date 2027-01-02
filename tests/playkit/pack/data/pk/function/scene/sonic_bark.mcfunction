# A hostile mob in sight within 4 blocks (LookPerks.sonicBark), sitting or not. The zombie walks at you, past the dog. At 14000 it does not burn.
function pk:begin
data modify storage pk:tmp profile set value "2|husky|COMPANION|husky|husky|TAMED"
function pk:dog
function pk:sit
time set 14000
summon minecraft:zombie 12 100 0 {Tags:["pk_prop"],NoAI:1b,PersistenceRequired:1b}
