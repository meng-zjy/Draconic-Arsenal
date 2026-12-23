# Integrated servers may run the load tag before the local player joins.
execute unless entity @a run schedule function stormcall_trial:restore 1s replace
execute as @a[gamemode=creative,nbt=!{Inventory:[{id:"draconic_arsenal:stormcall"}]}] run give @s draconic_arsenal:stormcall 1
