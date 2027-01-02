"""Prints the server commands that make N owned wolves on a stone floor.

Usage: make_dogs.py <breeds.tsv> <without|natural|looks> <paper|neoforge> [count] [seed]
without: wolves without a profile. natural: a mix of every breed and role. looks: only dogs with a look perk (worst case).
All dogs sit (so they stay where they are), and one unowned wolf walks for the proof that the world ticks.
The owner is the stand-in player of the fixture (LoadOwner.ID). Same seed, same wolves; the dogs around the owner have Cuddle Buddy.
"""
import csv
import random
import sys

TIERS = ("companion_perk_id", "service_perk_id", "working_perk_id")
ROLES = ("COMPANION", "SERVICE", "WORKING")
LOOK_PERKS = ("sonic_bark", "cuddle_buddy")
FLOOR_Y = 100
SPACING = 2
OWNER = "[I;0,1,0,2]"  # UUID(1, 2), the fixture's player
NEAR_OWNER = 4


def profiles(tsv_path):
    """(profile, perks) for each breed and role whose tiers all have a perk, as DogProfileCodec.encode writes it."""
    with open(tsv_path, newline="", encoding="utf-8") as tsv:
        rows = list(csv.DictReader(tsv, delimiter="\t"))
    found = []
    for row in rows:
        for depth, role in enumerate(ROLES, start=1):
            perks = [row[tier] for tier in TIERS[:depth]]
            if all(perk not in ("-", "") for perk in perks):
                slots = [row["breed_id"]] * depth
                found.append(("|".join(["2", row["breed_id"], role, row["breed_id"], *slots, "TAMED"]), perks))
    return found


def nbt(platform, profile):
    base = f"Owner:{OWNER},PersistenceRequired:1b,Invulnerable:1b,Sitting:1b"
    if profile is None:
        return f"{{{base}}}"
    if platform == "paper":
        return f'{{{base},BukkitValues:{{"mcdoggomod:profile":"{profile}"}}}}'
    return f'{{{base},"neoforge:attachments":{{"mc_doggo_mod:profile":{{value:"{profile}"}}}}}}'


def assignment(tsv_path, mix, count, seed):
    """(the profile of each wolf in the order of the grid, the Cuddle Buddy profiles); None without Doggo."""
    if mix == "without":
        return [None] * count, []
    pool = profiles(tsv_path)
    if mix == "looks":
        pool = [p for p in pool if any(perk in LOOK_PERKS for perk in p[1])]
    mixed = [profile for profile, _ in pool]
    random.Random(seed).shuffle(mixed)
    cuddle = [profile for profile, perks in pool if "cuddle_buddy" in perks]
    return [mixed[i % len(mixed)] for i in range(count)], cuddle


def commands(tsv_path, mix, platform, count, seed):
    side = int(count ** 0.5) + 1
    reach = side * SPACING // 2 + 2
    chosen, cuddle = assignment(tsv_path, mix, count, seed)
    yield f"execute in minecraft:overworld run forceload add {-reach - 8} {-reach - 8} {reach + 8} {reach + 8}"
    yield f"execute in minecraft:overworld run fill {-reach} {FLOOR_Y} {-reach} {reach} {FLOOR_Y} {reach} minecraft:stone"
    for index in range(count):
        x, z = (index % side) * SPACING - reach + 2, (index // side) * SPACING - reach + 2
        profile = chosen[index]
        if cuddle and abs(x) <= NEAR_OWNER and abs(z) <= NEAR_OWNER:
            profile = cuddle[index % len(cuddle)]
        yield f"execute in minecraft:overworld run summon minecraft:wolf {x} {FLOOR_Y + 1} {z} {nbt(platform, profile)}"
    yield f"execute in minecraft:overworld run summon minecraft:wolf {reach - 2} {FLOOR_Y + 1} {reach - 2} {{Tags:[\"walker\"],PersistenceRequired:1b}}"


if __name__ == "__main__":
    count = int(sys.argv[4]) if len(sys.argv) > 4 else 1000
    seed = int(sys.argv[5]) if len(sys.argv) > 5 else 20270101
    print("\n".join(commands(sys.argv[1], sys.argv[2], sys.argv[3], count, seed)))
