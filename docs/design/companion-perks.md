# The Companion perks

- **Status:** Both slices (Ankle Biter and Sleeping Guardian; the guard at the bed, Sonic Bark, Cuddle Buddy and Water Dog) passed their server checks on both platforms (2026-12-31, [run 53071952527](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53071952527) at 6e412ced), and each planted fault was caught by the checks named for it. No person has played either; an AI agent played both on Paper on 2027-01-01 (build `7f3b2d3`, much of it staged by console, sound and looks not judged; [results](../playtest.md#perks-and-quirks-on-paper-an-ai-agents-play-2027-01-01)). NeoForge was not played. The four rulings of 2026-12-31 ([section 9](#9-what-the-owner-decided), items 6 to 9) are built with their core tests and server checks, which passed on both platforms (2026-12-31, [run 53101966983](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53101966983) at ef03be7a); each of the nine planted faults was caught ([DOG-PERK-7](../known-issues.md)).
- **Rules:** [dog-system.md](../dog-system.md#companion-perk-logic). The parts marked “Draft” there are approved as written (relayed by PO Winterqueen, 2026-12-31). What that text left open is decided in [section 9](#9-what-the-owner-decided).
- **Decisions this builds on:** [ADR 0006](../decisions/0006-extend-vanilla-wolf.md), [ADR 0012](../decisions/0012-dog-tag-and-player-tiers.md) (server tier), [ADR 0013](../decisions/0013-dog-combat-damage-timing.md) (one hit, multiplied), [ADR 0014](../decisions/0014-dog-tag-item.md).
- **Platform facts** are read from the code of Minecraft 26.3, NeoForge 26.3.0.119 and Paper 26.3 build 273, by class and method. They are not seen in a running game unless it says so.

Everything here is server tier: nothing is registered, and no packet is new. A player without the mod gets all of it.

## 1. The rules

| Perk | The rule as the owner wrote it | Draft parts, approved as written |
|---|---|---|
| Bring It | Two item slots | Built: [dog-system.md](../dog-system.md#platform-integration) |
| Sleeping Guardian | “The dog guards the owner while awake and asleep. Its attack deals 2× damage against a mob that approaches within two blocks of the owner’s bed while the owner is sleeping.” | 3D distance from either block of the bed, at attack time. Hostile mobs count. Awake: ordinary defence, normal damage. The bonus ends when the owner leaves the bed. One damage event. |
| Ankle Biter | “The dog deals 3× attack damage against enemies at most one block tall. Among enemies, height alone decides eligibility. Baby zombies, baby zombie riders, and spiders qualify.” | The height of the struck entity at that moment, baby state included. A rider counts by itself. **Ruling of 2027-01-01:** a grown dog with this perk is drawn and sized at 75%; puppies stay as they are ([size](#ankle-biter-size)). |
| Sonic Bark | “The dog can give a bark with one knockback impulse every 30 seconds.” | A hostile mob within four blocks; a distinct bark; push the closest one away from the dog; 600 ticks per dog, started only by a perk bark. The strength is decided in section 9. |
| Cuddle Buddy | “The dog gives passive health regeneration.” | Dog and owner within four blocks in the same dimension: Regeneration I for both, in a short window. Several dogs don't add up. A stronger effect stays. |
| Water Dog | “The dog’s underwater breathing matches the player’s.” | Both submerged: the dog has the owner's air and the good of the owner's effects and gear. One-way. Otherwise the game's own rule. |

**Readings**, where the text needs one to be built:

- **“Enemy”, “hostile mob”:** what the game itself marks so (`Enemy`; Bukkit's `Enemy`). The 44 classes that carry the mark on Paper carry it in the game too, and none differs. Players, pets, villagers and farm animals never have it. So no perk can touch them, whatever the dog does by itself.
- **“At most one block tall”:** height ≤ 1.0, the `scale` attribute included. In: spider 0.9, cave spider, baby zombie, husk, drowned and zombified piglin 0.98, silverfish, endermite, small slime, vex, phantom, a closed shulker. Out: a medium slime, 1.04.
- **“Within two blocks of the bed”:** from the mob's feet to the nearest point of either bed block, ≤ 2.0. That is the two blocks around the bed.
- **“Sleeping”:** the player lies in a bed, from the first tick.

## 2. One dispatch

```
trait IDs of the dog          one table per kind of moment       answer
(quirk + each granted perk) → bite:   ankle_biter, sleeping_guardian → a factor
                              look:   sonic_bark, cuddle_buddy       → an action
                              breath: water_breathing                → an air value
```

- `DogTraits.idsOf(profile)` gives the IDs: the quirk, and the perk of each tier the role grants, each from its own source breed. So an All American Dog needs no case of its own.
- `PerkHandlers` is a map from trait ID to handler (Strategy, in a registry). An ID without a handler does nothing. A perk of level 2 or 3, or a quirk, is a new handler and one line in its table, once the planner names it. Neither the adapters nor the save change.
- The perk Water Dog has the ID `water_breathing`. `water_dog` is the quirk, which players see as “Splash Zone” since 2026-12-31.
- **Two perks on one bite** can't happen today, because only level 1 has perks. If it does, the larger factor counts; 2× and 3× don't make 6×. That is a proposal for the day level 2 is designed.
- An unreadable profile has no perks. The dispatch never throws: on NeoForge an exception in a listener would break the hit.
- The adapters answer questions about the world (`Bite`), only when asked. The core has every rule and every number, and the geometry of the bed.

## 3. The bite: Ankle Biter and Sleeping Guardian

| | Paper | NeoForge |
|---|---|---|
| Hook | `EntityDamageByEntityEvent` | `LivingIncomingDamageEvent` |
| Which hits | Damage type `mob_attack`, a tamed wolf as the direct entity | The same |
| When | `LOW`, cancelled events skipped | `HIGH`, cancelled events are not delivered |
| Change | `setDamage(getDamage() × factor)` | `setAmount(getAmount() × factor)` |
| Against armour | **Before.** `setDamage(double)` runs the armour, resistance and enchantment functions again for the new amount. Setting only the `BASE` modifier would keep the old armour number, so it is not used. | **Before.** The event fires in `LivingEntity.hurtServer` ahead of shield, cooldown and `actuallyHurt`, which reckons armour. |
| Who gets the kill | The same hit goes on with the same source. `resolvePlayerResponsibleForDamage` names the owner of a tamed wolf, as without Doggo: player drops and experience. | The same |

**Another plugin or mod** sees the multiplied amount if it listens at the normal order or later, and has the last word: it can cap, change or cancel. A hit that was cancelled stays cancelled. One that changes the amount earlier is multiplied as part of the bite.

### Ankle Biter size

Owner's ruling of 2027-01-01: a **grown** dog with Ankle Biter is drawn and sized at **75%**. A puppy keeps the game's puppy size and is 75% once it has grown up. The hitbox shrinks with it, so players without the mod see it too: there is no client code.

| | Paper | NeoForge |
|---|---|---|
| Rule | `DogSize.factor(savedProfile, grown)` in the core: 0.75, or 1 | The same |
| Attribute | `Attribute.SCALE` (`minecraft:scale`, synced to every client) | `Attributes.SCALE` |
| Modifier | One, key `mcdoggomod:ankle_biter_size` (the plugin's namespace), amount −0.25, `MULTIPLY_SCALAR_1`, `addTransientModifier` | One, key `mc_doggo_mod:ankle_biter_size`, amount −0.25, `ADD_MULTIPLIED_TOTAL`, `addOrUpdateTransientModifier` |
| Where it is set | `PaperDogSize.sync`, the only place | `NeoForgeDogSize.sync`, the only place |
| When | Each dog is looked at when it enters the world, when it gets a profile, and about every 10 ticks (`LookRound`): taming, a restart of the entity, growing up and a lost perk all end in the same call | The same |

Transient, so nothing is saved: a dog that loads again gets it again, and the same key is never added twice. A dog without the perk, a puppy or a dog with no readable profile has the modifier taken away. Other modifiers of the scale, and the puppy size of the game, are not touched. The perk's own rule about the target's height (section 3) is about the struck mob, not the dog.

**The box at load.** In `LivingEntity.tick` the game runs `Entity.tick` (with `baseTick` and its check for a wall) first and `refreshDirtyAttributes` later, so a changed scale reaches the dog's box one tick late. Run 53206274885 on both platforms: a dog at 75% that sat flush against a full block came back from its chunk one point weaker and standing (the full-size control dog was hurt too, so the staging is right). So after each change of the modifier both platforms refresh the box at once: NeoForge `refreshDimensions()`; Paper the same call by name through the handle, as `PaperSittingPose` does (the API lacks it; where a server differs the log says so once), but not inside `EntityAddToWorldEvent`, where the chunk system is updating the dog's section and Paper refuses the position update with an error in the log (run 53207483771, 13 dogs): a dog from a save is refreshed in `EntitiesLoadEvent` (called from the chunk's load callback, outside that update, before entities tick), any other dog in the next tick. A modifier saved with the dog was weighed and not taken: the game refreshes a loaded attribute at the end of the first tick as well, and an uninstall would leave small dogs. Nothing is saved, so nothing is left behind by an uninstall, a breed changed by command takes the size away within about 10 ticks, and saves from before this change need no migration. A puppy that grows up beside a wall is as exposed as in the game for up to 10 ticks (the game's own growth already widens its box); the dog is then smaller than in the game, not larger.

**Checked on servers:** 13 checks on each platform passed on both (2027-01-01, [run 53175401902](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53175401902) at f1e991a): size after taming, growing up, a lost perk and a reload of the chunk; another modifier stays; the bite of a dog at 75% on a husk equals that of a full-size control dog (4.0 and 4.0), a spider takes 12, another dog 4; reach to a husk next to it; wolf armour stays on and protects. Three more passed in [run 53200064254](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53200064254) at cb8c2aa on both platforms: a second look leaves the modifier as it was; the save holds no size; a sitting dog at 75% against a full block survives a reload. All of them passed again in [run 53210279790](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53210279790) at 31cb836, now with proof that the dog by the wall ticked after coming back and with a full-size control dog there that is hurt or stands up. **After Doggo is removed** the dogs are full size again at the next load, so one that sits flush against a wall can take wall damage and stand up (read in the code, not run). **Reach:** a hitbox of 0.6 wide at full size is 0.45 at 75%, so the dog's melee box is 7.5 cm shorter on each side (0.3 to 0.225; the game adds the same reach to each); the checks show it still reaches a husk 1.2 blocks away, not how much it loses in play. Other parts are for the play test ([DOG-PERK-8](../known-issues.md)).

**Push and target:** a stronger bite does not push further; the game's push does not depend on damage. Armour of the target wears more, as with any stronger hit.

**A difference between the platforms.** For half a second after a hit, the game lets only a stronger hit through, and only the difference. Paper compares the plain bite before any event; NeoForge compares the multiplied one. So if the owner hits a spider for 7 and the dog bites for 4 in that half second, Paper drops the bite, and NeoForge lets 12 − 7 = 5 through. Paper has no earlier event, and NeoForge keeps the last damage protected. Accepted as like the platform, DOG-PERK-2 in [known issues](../known-issues.md). Two dogs on one target meet the same rule: the second bite in that half second adds nothing, or only the difference.

**The dog guards by itself.** A hit on a sleeping player wakes them first (`hurtServer` calls `stopSleeping`), and a tamed wolf of the game goes for what hurt its owner, what its owner hit, what hurt itself, and skeletons. So without a rule of its own the dog would seldom bite near the bed while its owner sleeps. The owner decided that it goes (section 9). `BedGuard` has the rules, one class on each platform does the work:

- Every 10 ticks, for each sleeping player (not each dog): hostile mobs within two blocks of the bed. Usually none, and that is the end.
- Then the owner's Sleeping Guardian dogs that are no further from the mob than a dog follows (`FOLLOW_RANGE`, 16 blocks), weren't told to sit and have no target. Each goes for the closest mob that counts. Not creepers and ghasts, which the game's dogs leave alone. Which of the others count is one rule in the core, `PerkTargets`, shared with Sonic Bark: [section 4](#which-mob-counts).
- **A dog that was told to sit stays sitting.** An order is an order (section 9).
- On NeoForge `Mob.setTarget` tells other mods. On Paper `Mob.setTarget` tells nobody, so the adapter calls `EntityTargetLivingEntityEvent` first (reason `CUSTOM`) and does what the event says in the end.
- The game never lets go of a target that somebody else gave the dog, however far away it is. So the guard remembers which dogs it sent, and takes the target back when the mob is further away than the dog follows, or in another world, **or when the owner is no longer asleep there** (ruling 9). `BedGuard.pursuit` decides. Letting go means more than `setTarget(null)`: a mob that has hit the dog is also held by the game's own target goals (`HurtByTargetGoal`, `OwnerHurtByTargetGoal`), which set it again at once. So the running target goals stop too (NeoForge: `WrappedGoal.stop` of the dog's `targetSelector`; Paper: `MobGoals.getRunningGoals(dog, GoalType.TARGET)`), and the dog's memory of who hit it and its anger are cleared (`stopBeingAngry` on NeoForge, `setAngry(false)` on Paper; in the game this clears the last attacker, the target and the anger, and nothing else: not sitting, owner or collar). That is needed because a goal remembers only the time of the hit it started on: a mob that had hit the dog again since would be taken up again from that memory. **What counts again is a hit after the owner woke:** if the mob hits the dog or its owner then, the dog defends itself as any dog does. A hit from before is forgotten. The dog then goes back to its owner by the game's own follow goal, which needs nothing from us. A target that somebody else gave the dog meanwhile is left alone. If another mod refuses that on NeoForge, the guard tries again at the next look. Nothing of this is saved.
- The bed is where the sleeper lies, the same as for the bite. `Player.getBedLocation` on Paper is the respawn point and is not used.

## 4. Sonic Bark, Cuddle Buddy, Water Dog

**Sonic Bark.** On a look (section 5): ready, and a hostile mob in four blocks that counts ([below](#which-mob-counts))? The core picks the closest one and starts the wait. A mob that doesn't count starts no wait. The adapter plays the sound and pushes: `LivingEntity.knockback(strength, dx, dz)` on Paper, `LivingEntity.knockback` of the game on NeoForge. Both respect knockback resistance, and both ask other plugins (`EntityKnockbackEvent`, cause `UNKNOWN`; `LivingKnockBackEvent`). A mob that rides is not moved, as with any push of the game. The sound is the game's own bark, deeper and louder (pitch 0.6, volume 2); nothing is registered. It is no damage, so nobody gets angry and no kill is credited. A push that somebody cancels still uses up the wait; otherwise the dog would bark twice a second.

<a id="which-mob-counts"></a>**Which mob counts** (Sonic Bark and the guard, rulings 6 to 8). `PerkTargets.counts` is the one rule; the platforms only report five facts about a mob, for the dog that asks (`PaperMobFacts`, `NeoForgeMobFacts`):

| Fact | Paper | NeoForge | Counts when |
|---|---|---|---|
| seen (asked last, for the closest mob first, and not at all once one counts) | `LivingEntity.hasLineOfSight(Entity)` | `LivingEntity.hasLineOfSight(Entity)`: dog's eye to the mob's eye, blocks that collide stop it, so no wall and no floor | true |
| named | `Entity.customName() != null` | `Entity.hasCustomName()` | false |
| leashed | `LivingEntity.isLeashed()` | `Leashable.isLeashed()` | false |
| beingCured | `ZombieVillager.isConverting()` | `ZombieVillager.isConverting()` | false |
| calm | An enderman or zombified piglin (`PigZombie`) that is not set on the owner or on this dog | The same (`Enderman`, `ZombifiedPiglin`) | false |

**Anger, and what we took.** Both mobs are `NeutralMob`s in the game: they keep whom they are angry at, and the game sets them on it as their target (`NeutralMob.updatePersistentAnger`). Paper's API tells only `PigZombie.isAngry()` (angry at somebody, or at everybody), not at whom. So both platforms take the same fact, the mob's **target**: angry at the owner or at this dog means set on the owner or on this dog. Anger at another player, at another dog or at a villager doesn't count, and neither does an anger that the game has not yet turned into a target (the mob is then calm for us until it is). This is also a change for the guard's piglins: a piglin that was angry at somebody else used to count. A mob with a name, on a lead, or cured at the moment is left alone whatever its kind. The game leads no hostile mob (`Mob.canBeLeashed`); a lead comes from a plugin, a mod or a command.

**Cuddle Buddy.** On a look: the owner is in the same world and in four blocks? Regeneration I heals when the remaining time is a multiple of 50 ticks (`RegenerationMobEffect`). Setting the time anew to a fixed value would hit that multiple again and again, and heal too fast. So the core answers “add exactly 50 ticks” when 50 or fewer remain. That keeps the game's pace, for any number of dogs, because the second dog finds more than 50 left. It ends at most 100 ticks after they part. If a stronger Regeneration is there, nothing is added. Ambient, without particles.

**Water Dog.** No look: the hook is the dog's own breath, each tick under water.

| | Paper | NeoForge |
|---|---|---|
| Hook | `EntityAirChangeEvent` of the dog | `LivingBreatheEvent` of the dog |
| When | The dog is under water and the amount would fall | The dog is under water and can't breathe there |
| Owner has air | The amount becomes the owner's, at most what the dog can hold | Air used or refilled is the difference to the owner's |
| Owner has none | Left to the game: the dog runs out and drowns by its own count | The same |

Water breathing, a helmet or a conduit keeps the owner's air up, and so the dog's. An owner without air who gets such an effect doesn't drown, but on NeoForge their air stays at 0. Then the dog keeps the last bit of air. Drowning damage is never touched; it follows from the air. Both facts get a check each.

## 5. What it costs, and the limit

| Work | How often | Estimate |
|---|---|---|
| Bite | Per bite of a tamed dog: about one a second in a fight | One string split and a few map lookups; the bed only for a Sleeping Guardian |
| Water Dog | Per tick and dog under water | One player lookup |
| Guard | Every 10 ticks per sleeping player | One search of the mobs near the bed; the dogs only if there is one |
| Bark, Cuddle | A look every 10 ticks per loaded dog with that perk, spread over the ticks (`LookRound`) | One search of a 9-block box; none while the bark waits or the owner is far |

**Limit for looks:** at most 100 dogs in one tick on the whole server. Up to 1,000 such dogs keep the 10 ticks. Beyond that each waits longer, and nothing else slows down. Dogs without these two perks are never on the list. The target is below 1 ms per tick with 1,000 such dogs. **Measured once** (DOG-PERK-4, [results](../../tests/headless/load/README.md)): with 1,000 sitting dogs and one stand-in owner, the median tick is +0.15 ms on NeoForge (33 looks a tick) and +0.29 ms (100 looks a tick, the worst case); on Paper -0.30 and -0.80 ms, with single pairs from -1.10 to +1.65 ms, so on Paper no cost is seen above a scatter of up to about 2 ms, and the target is not proven there. A tick has 50 ms. Not measured: dogs that walk, more than one owner, real player machines. The table above stays an estimate. Bites need no limit: their number is bounded by the fights.

## 6. Cases

| Case | Bite perks | Sonic Bark | Cuddle Buddy | Water Dog |
|---|---|---|---|---|
| Event cancelled by another | No change | No push, the wait starts | No effect | The dog's air stays as it was |
| Another changes the amount | Section 3 | Its push counts | The stronger effect stays | Its amount counts if it listens later |
| Players, PvP | 1×, also against a player who lies or swims | Never a target | Only the owner gets it | Only reads the owner |
| Pets, other animals | 1× | Never a target | Only the dog itself | – |
| Sitting dog | It doesn't bite. Should it, the rule holds | Barks and stays sitting | Works | Works |
| Owner offline | Ankle Biter works; Guardian 1× | Works | Nothing | The game's rule |
| Owner in another world | The same | Works | Nothing | The game's rule |
| Chunk unload | Nothing kept | Off the list; the wait is saved | Runs out by itself | Nothing kept |
| Two dogs, one owner | Each bite by itself; never 2× of 3× | Each its own wait; both may push | One pace | Each by itself |
| No readable profile | 1× | Nothing | Nothing | The game's rule |
| Dog dies, changes hands | Nothing kept | The wait goes with the dog | The new owner | The new owner |

## 7. Saved state

- **Slice 1 saves nothing.** No key and no format changes.
- **Sonic Bark's last time**: a key of its own beside the profile, `sonic_bark_last`, the world's game time. The profile string stays as it is, so v0.4.0 reads it.
- **Back to v0.4.0:** Paper keeps the unknown key. NeoForge drops it when it next saves the dog, as with the dog tag. The loss is one wait of 30 seconds at most.
- **Missing, unreadable, or later than now** (a dog from another world): the bark is ready. Never an error.
- **Paper ↔ NeoForge:** `NativeDogTransfer` carries it, with a test, as [ADR 0005](../decisions/0005-save-format-and-migration.md) asks.

## 8. What the dog tag shows

No change and no new text. `Perk Lv 1: Ankle Biter` has stood there since the dog tag came; now it is true. It shows no waits and no numbers.

## 9. What the owner decided

Decided by the owner on 2026-12-31, relayed by PO Winterqueen:

1. **A Sleeping Guardian goes by itself** for a hostile mob near the bed while its owner sleeps, as in section 3. On a server with one player the night is over after five seconds in bed, so it is mostly seen on servers where others stay awake.
2. **Sonic Bark pushes about five blocks:** strength 1.0, twice what one level of Knockback adds to a sword. Calculated from the game's rules: 5.2 blocks on flat stone. The server check asks for 4 to 6.5 and writes the measured distance into its log (`FIXTURE NOTE`).
3. **A sitting dog barks too** and stays sitting. The bark is no attack.
4. **Ankle Biter counts for enemies only,** as built, and not for small animals such as a chicken or a rabbit.
5. **A Sleeping Guardian that was told to sit stays sitting,** also for a mob near the bed.
6. **Sonic Bark works only on a mob the dog can see** (2026-12-31, relayed by PO Winterqueen): a line of sight, not through walls or floors. The guard already asked for it; it now asks the same rule.
7. **Both perks leave alone** a mob with a name tag's name, a leashed one, and a zombie villager that is being cured (2026-12-31).
8. **Both perks leave calm endermen and calm zombified piglins alone** and act once those are angry at the owner or at the dog (2026-12-31). What the game can tell of the anger, and what we took, is [above](#which-mob-counts).
9. **When the owner wakes up, the guard stops** (2026-12-31): the dog lets its target go, a mob that has already hit it included (the running self-defence against that mob ends too, and a hit after the wake-up counts again), and comes back to its owner by its normal behaviour.

### Open for the owner

Built as described, and not decided:

- Sonic Bark doesn't move a hostile mob that rides, and doesn't push its mount instead; the wait starts all the same.
- **Anger at somebody else (ruling 8).** “Angry at the owner or the dog” leaves alone an enderman or zombified piglin that is angry at a friend of the owner, at another player, or at another dog of the same owner, although the owner may want it fought. The dogs go for it only once it is set on the owner or on the dog that asks. Built as the ruling reads; wider is one change in `isSetOnOwnerOrDog`.

## 10. Checks

- **Core:** one test per row of the rules and the borders (1.0 and 2.0 blocks), the no-match case, All American Dog, unreadable profile.
- **Server, both platforms:** `tests/headless/perks`, in the same run as the Bring It and dog tag checks. Each measured bite has a fresh target. The sleeping owner also lies on the foot of the bed, has no respawn point, and has one at another bed. A hit is cancelled before and after Doggo hears of it. `check-fixture-log.sh` fails on an exception that the platform swallowed, such as “Could not pass event”. The perks of slice 2 have a stage of their own (`PerkStage`); Sonic Bark's wait is looked up again after the restart. The checks of the guard prove that the dog gets the mob as its target, or doesn't. They don't prove that it gets there or bites: their dogs stand still. Step 5 of the play test covers that.
- **The rulings 6 to 9:** `PerkTargetsTest` has the rule (every fact alone, all combinations, and that sight is asked last), `LookPerksTest` and `BedGuardTest` the way each perk uses it, and `BedGuardTest` `BedGuard.pursuit`. On both platforms seven server checks were added, in `LookPerkChecks` (through `SonicBarkRulingChecks`) and `BedGuardChecks`: a mob behind a wall; a mob with a name, on a lead and a zombie villager that is being cured; calm endermen and piglins; angry ones (each perk); the owner waking up, with a mob that has hit the dog twice and a dog with its AI on, so that the game's own goal holds the target; the fixture first checks that the goal runs, and fails with its own words if not. Sonic Bark's six dogs stand in two rows with mobs two blocks on, none within four blocks of another dog's mobs, so they run in the time of one check and all mobs refuse every push (the wait shows the bark). The guard's new scenes take four extra waits of 26 ticks; everything else runs beside existing checks. All of it passed on both platforms, with the lifecycle checks beside it (2027-01-01, [run 53111283388](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53111283388) at e1c3ce27); each of nine planted faults was caught by the checks named for it ([DOG-PERK-7](../known-issues.md)). **Not checked:** the walk back to the owner (the fixture's dogs have no AI): play test step 8 covers it.
- **By hand:** play test, [Ankle Biter and Sleeping Guardian](../playtest.md#ankle-biter-and-sleeping-guardian) and [Sonic Bark, Cuddle Buddy and Water Dog](../playtest.md#sonic-bark-cuddle-buddy-and-water-dog).

## 11. Standards alignment

| Element | Standard | Disposition, reason |
|---|---|---|
| Dispatch | GoF Strategy, chosen from a registry by ID | Adopt |
| Rules and numbers in the core | Ports and adapters; ADR 0007 | Adopt |
| Damage | The platforms' own damage events; ADR 0013 | Adopt |
| “Enemy” | The game's own mark | Adopt |
| Which mob counts | One rule in the core (`PerkTargets`), facts from the platforms: the game's line of sight, name, lead, cure and target | Adopt the game's facts; the anger is taken from the target because Paper's API has nothing closer (section 4) |
| Regeneration, push, air | The game's effect, knockback and air | Adopt |
| Cooldown after a hit | The game's rule | Adapt: differs by platform, DOG-PERK-2 |
| Limit of looks per tick | Round robin with a fixed budget | Adopt |
| Saving | ADR 0005 and 0014: a key of its own | Adopt |
