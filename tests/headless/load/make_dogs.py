"""Prints the server commands that make N owned wolves on a stone floor, mixed over the breeds, roles and perks.

Usage: make_dogs.py <breeds.tsv> <paper|neoforge|plain> [count] [seed]. "plain": the same wolves, no profile.
"""
import csv
import random
import sys

TIERS = ("companion_perk_id", "service_perk_id", "working_perk_id")
ROLES = ("COMPANION", "SERVICE", "WORKING")
FLOOR_Y = 100
SPACING = 2
OWNER = "[I;1,2,3,4]"  # nobody is online: the dogs are owned, and their owner is away


def profiles(tsv_path):
    """One saved profile for each breed and role whose tiers all have a perk, as DogProfileCodec.encode writes it."""
    with open(tsv_path, newline="", encoding="utf-8") as tsv:
        rows = list(csv.DictReader(tsv, delimiter="\t"))
    found = []
    for row in rows:
        for depth, role in enumerate(ROLES, start=1):
            if all(row[tier] not in ("-", "") for tier in TIERS[:depth]):
                slots = [row["breed_id"]] * depth
                found.append("|".join(["2", row["breed_id"], role, row["breed_id"], *slots, "TAMED"]))
    return found


def nbt(platform, profile):
    base = f"Owner:{OWNER},PersistenceRequired:1b"
    if platform == "paper":
        return f'{{{base},BukkitValues:{{"mcdoggomod:profile":"{profile}"}}}}'
    if platform == "neoforge":
        return f'{{{base},"neoforge:attachments":{{"mc_doggo_mod:profile":{{value:"{profile}"}}}}}}'
    return f"{{{base}}}"


def commands(tsv_path, platform, count, seed):
    mixed = profiles(tsv_path)
    random.Random(seed).shuffle(mixed)
    side = int(count ** 0.5) + 1
    reach = side * SPACING // 2 + 2
    yield f"execute in minecraft:overworld run forceload add {-reach - 8} {-reach - 8} {reach + 8} {reach + 8}"
    yield f"execute in minecraft:overworld run fill {-reach} {FLOOR_Y} {-reach} {reach} {FLOOR_Y} {reach} minecraft:stone"
    for index in range(count):
        x, z = (index % side) * SPACING - reach + 2, (index // side) * SPACING - reach + 2
        yield (f"execute in minecraft:overworld run summon minecraft:wolf {x} {FLOOR_Y + 1} {z} "
               f"{nbt(platform, mixed[index % len(mixed)])}")


if __name__ == "__main__":
    tsv, platform = sys.argv[1], sys.argv[2]
    count = int(sys.argv[3]) if len(sys.argv) > 3 else 1000
    seed = int(sys.argv[4]) if len(sys.argv) > 4 else 20270101
    print("\n".join(commands(tsv, platform, count, seed)))
