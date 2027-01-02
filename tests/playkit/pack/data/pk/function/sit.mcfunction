# Orders the dog to sit: then it neither follows nor teleports (TamableAnimal.unableToMoveToOwner).
data modify entity @e[tag=pk_dog,limit=1] Sitting set value 1b
