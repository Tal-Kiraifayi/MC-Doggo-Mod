# Hurt, within 4 blocks (LookPerks.cuddleBuddy). The dog sits, or it would follow from 10 blocks on. The damage waits, as the healing of pk:begin acts on the next tick. No food healing, so each heal is the perk.
function pk:begin
data modify storage pk:tmp profile set value "2|havanese|COMPANION|havanese|havanese|TAMED"
function pk:dog
function pk:sit
gamerule natural_health_regeneration false
schedule function pk:hurt 1s
