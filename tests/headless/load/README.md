# Load cost kit

Measures what 1,000 owned dogs cost a server per tick, with and without the Doggo JAR (DOG-PERK-4, DOG-QUIRK-2). Workflow `Load cost` (`.github/workflows/load-cost.yml`), started by hand; it reports and never fails on slowness. `run-load.sh` starts one server per variant; `load_table.py` builds the table from the median tick time (P50) of three runs with and three without the mod.

## Results (GitHub's machines, build 403c5fd, 1,000 dogs that sit, one stand-in owner)

Difference in median tick time with the mod, in milliseconds. A tick has 50 ms.

| Run | NeoForge natural (33 looks a tick) | NeoForge worst case (100 looks) | Paper natural | Paper worst case |
|---|---|---|---|---|
| [Proof run](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53259362192): 30 microseconds planted in each look | +0.78 (1.0 planted) | +2.96 (3.0 planted) | +1.60 | +3.35 |
| [Normal run](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53260997473) | +0.15 | +0.29 | -0.30 | -0.80 |

- Proof run: the planted wait is seen on both platforms, so the method can show a cost of about 1 ms or more.
- Normal run on Paper: single pairs scatter from -1.10 to +1.65 ms, so no cost is seen above a scatter of up to about 2 ms. A negative number is scatter, not a gain.
- Normal run on NeoForge: +0.15 and +0.29 ms, inside the target of 1 ms per tick for 1,000 such dogs.
- [Run 53230194954](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/53230194954) (build c9d32f6) is not used: its NeoForge numbers left the looks out (`/tick query` does not include Post handlers); its Paper numbers were +0.55 and +0.60.

## What this shows and what it does not

- Shows: for 1,000 dogs that sit, one owner and an otherwise empty server, the looks and the check add at most 0.29 ms to the median tick of 50 ms on NeoForge. On Paper no cost is seen above a scatter of up to about 2 ms. Both on GitHub's machines.
- Does not show: dogs that walk, the quirks (a sitting dog starts none, so DOG-QUIRK-2 stays open), more than one owner, real player machines, whether Paper meets the target of 1 ms.
