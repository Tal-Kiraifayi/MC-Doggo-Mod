# You hit the spider, so the dog goes for it (OwnerHurtTargetGoal): 0.9 blocks high, so a bite is 4 x 3 = 12 of its 16 health (BitePerks). Without AI it stays and does not hit back.
function pk:begin
data modify storage pk:tmp profile set value "2|terrier|COMPANION|terrier|terrier|TAMED"
function pk:dog
summon minecraft:spider 6 100 0 {Tags:["pk_prop"],NoAI:1b,PersistenceRequired:1b}
