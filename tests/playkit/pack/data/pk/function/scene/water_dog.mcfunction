# water_dog
function pk:begin
data modify storage pk:tmp profile set value "2|labrador_retriever|COMPANION|labrador_retriever|labrador_retriever|TAMED"
fill 8 95 -3 12 99 3 minecraft:water
fill 13 99 -1 15 99 1 minecraft:glass
setblock 14 99 0 minecraft:water
setblock 14 100 0 minecraft:glass
data modify storage pk:tmp pos set value "14.5 99.1 0.5"
function pk:dog
effect give @s minecraft:water_breathing 120 0 true
