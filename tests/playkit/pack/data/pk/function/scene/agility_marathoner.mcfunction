# 200 blocks at a sprint with the dog within 16, then 5 s still on ground with 3 blocks around: the dog follows from 10 blocks and teleports from 12, so it stays near (Quirks.agilityMarathoner, QuirkMemory, FollowOwnerGoal).
function pk:begin
data modify storage pk:tmp profile set value "2|border_collie|COMPANION|border_collie|border_collie|TAMED"
function pk:dog
