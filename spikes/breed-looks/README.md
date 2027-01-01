# A test look for breed looks

Two pictures for the first slice of [breed looks](../../docs/design/breed-looks.md). They are for tests only: loud, flat colours, one per part of the body. The build doesn't ship this folder. Nobody has seen them in a game yet.

| File | Size | SHA-256 |
|---|---|---|
| `test_look.png` | 64×32, adult | `915f474f6af4252b33e71c5b3758a58e3d4c28a1e147b238647281c207d1b7f2` |
| `test_look_baby.png` | 32×32, puppy | `dd5f6e25377c4275906a04af3e74c3d72b5176e7cf403b98e7ff85eddbe7ab14` |

- **Origin:** both are written by [`make_test_look.py`](make_test_look.py), 2027-01-01, by PO Winterqueen (an AI agent). The script draws rectangles at the places that the game's wolf models use in 26.3. No pixel comes from the game or from anybody else.
- **Licence:** the script MIT, the pictures CC BY 4.0 ([ADR 0009](../../docs/decisions/0009-licence.md)).
- **Check:** `python3 spikes/breed-looks/make_test_look.py && git diff --exit-code spikes/breed-looks` changes nothing.

| Colour | Part |
|---|---|
| Yellow | Head |
| White | Muzzle |
| Pink | Ears |
| Green | Mane (adults only) |
| Light blue | Body |
| Orange | Legs |
| Dark blue | Tail |

A part in another part's colour, or a hole, means that the layout is wrong.
