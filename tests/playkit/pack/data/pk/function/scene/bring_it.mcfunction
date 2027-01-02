# Sneak and use with an empty main hand opens the slots for the owner (PaperDogInventory, NeoForgeDogInventory: onInteract). The bread lands in the hand, so the tour asks for an empty slot.
function pk:begin
data modify storage pk:tmp profile set value "2|border_collie|COMPANION|border_collie|border_collie|TAMED"
function pk:dog
give @s minecraft:bread 3
give @s minecraft:cobblestone 3
