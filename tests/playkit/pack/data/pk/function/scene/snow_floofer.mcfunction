# 10 s without a break with snow under the paws (Quirks.snowFloofer, QuirkMemory.noticeSnow). The dog strolls up to 10 blocks, so the whole floor is snow.
function pk:begin
data modify storage pk:tmp profile set value "2|husky|COMPANION|husky|husky|TAMED"
fill -24 99 -24 24 99 24 minecraft:snow_block
function pk:dog
