# Playtest results

Record the exact build tested and link the evidence for taming, puppy birth, and profile persistence across restart. Use `pending`, `passed`, or `failed` for each platform.

| ID | Minecraft | Paper API | Server build | NeoForge | ModDev | Java | Paper | NeoForge result | Date | Evidence |
| --- | --- | --- | ---: | --- | --- | ---: | --- | --- | --- | --- |
| v0.3.0-main | 26.3 | 26.3.build.273-stable | 273 | 26.3.0.119 | 2.0.148 | 25 | passed | pending | 2026-12-08 | [Paper playtest report](#v030-paper-playtest) |
| dev-26.4 | 26.4 | 26.4.build.50-alpha | 50 | 26.4.0.0-beta | 2.0.150 | 25 | passed | pending | 2026-12-08 | [Paper 26.4 preview report](#paper-264-preview-playtest) |
| dev-26.4.1 | 26.4.1 | 26.4.1.build.83-alpha | 83 | 26.4.1.5-beta | 2.0.150 | 25 | pending | pending | | |

## v0.3.0 Paper playtest

**Passed 3/3.** Tested with Paper 26.3 build 273, Java 25, and a Minecraft 26.3 client on a local copy of the Hallonia test world. The tester confirmed the release JAR digest `sha256:b5f08a1f59ab937a723eb0bde624a3991a83e00a0826508aa022c8ff7060e334`. The server console showed no errors or exceptions across both runs. [Tested release](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/releases/tag/v0.3.0)

| Check | Evidence |
| --- | --- |
| Taming | Two tames showed breed and role announcements and saved profiles. The Labrador’s Pale coat stayed the same. |
| Puppy birth | Both litters produced a baby with a Pale coat and an assigned profile. The second announcement was observed on-screen. |
| Restart | All three rechecked profiles matched exactly after a clean restart. The coats matched and the rechecked puppy remained a baby. |

Profiles recorded during the session

```text
1|labrador_retriever|SERVICE|labrador_retriever|labrador_retriever|labrador_retriever
1|samoyed|COMPANION|samoyed|samoyed
1|american_eskimo_dog|SERVICE|american_eskimo_dog|american_eskimo_dog|american_eskimo_dog
1|havanese|SERVICE|havanese|havanese|havanese
```

The local server used offline mode. Wolves were summoned, then tamed with bones. The breeding cooldown was cleared for the second litter.

## Paper 26.4 preview playtest

**Passed 3/3.** Tested MC Doggo Mod `0.4.0-dev.1` on Paper 26.4 build 50 alpha with Java 25 and a 26.4 client. The tester used a fresh lab-world copy upgraded from 26.3. [Tested CI run at `5b75032`](https://github.com/Tal-Kiraifayi/MC-Doggo-Mod/actions/runs/48120966346)

| Check | Evidence |
| --- | --- |
| Taming | A Husky and an American Eskimo Dog both received Companion profiles and kept their Pale coats. |
| Puppy birth | The Labrador Retriever puppy received a Companion profile, had a Pale coat, and had a negative age. |
| Restart | The three profiles and coats matched exactly after a clean restart. The puppy remained a baby. |

The local server ran in offline mode. The wolves were summoned, then tamed with bones. Breeding used the regular cooldown. Neither run had Doggo errors or exceptions. Each run logged one Paper data-converter warning from the 26.3 to 26.4 world upgrade. NeoForge 26.4 is pending.
