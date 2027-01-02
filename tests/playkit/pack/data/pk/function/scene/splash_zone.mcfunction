# The dog walks out of the water to an owner on land (Quirks.splashZone). It follows from 10 blocks and teleports from 12 (FollowOwnerGoal, TamableAnimal): at 11 blocks it swims.
function pk:begin
data modify storage pk:tmp profile set value "2|poodle|COMPANION|poodle|poodle|TAMED"
fill 8 95 -3 12 99 3 minecraft:water
data modify storage pk:tmp pos set value "11.5 97 0.5"
function pk:dog
