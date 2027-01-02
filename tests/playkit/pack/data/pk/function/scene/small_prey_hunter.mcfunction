# A chicken within 6 blocks that the dog sees (Quirks.smallPreyHunter): pk:near puts it 4 from the dog. Until then it is 20 blocks out, as the dog strolls up to 10 blocks from you.
function pk:begin
data modify storage pk:tmp profile set value "2|terrier|COMPANION|terrier|terrier|TAMED"
function pk:dog
summon minecraft:chicken 20 100 0 {Tags:["pk_prop"],NoAI:1b,PersistenceRequired:1b}
