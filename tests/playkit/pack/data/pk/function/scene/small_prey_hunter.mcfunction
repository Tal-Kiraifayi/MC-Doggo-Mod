# small_prey_hunter
function pk:begin
data modify storage pk:tmp profile set value "2|terrier|COMPANION|terrier|terrier|TAMED"
function pk:dog
summon minecraft:chicken 12 100 0 {Tags:["pk_prop"],NoAI:1b,PersistenceRequired:1b}
