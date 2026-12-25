# Color Clutch (Fabric 1.21.11)

Like DeathLetter, but with colors. Server-side only (works in singleplayer too).

1. A color name flickers for 3 seconds, then lands on one: **"Blue - You have 10s"**.
2. Get onto a block of that color (wool, concrete, terracotta, glass, ... or anything that looks that color).
3. When time is up, everything within 64x64 blocks of each player that is NOT that color disappears. Clutch with a water bucket!
4. About 15 seconds later the world is restored.

## Commands (cheats on / operator)
- `/colorclutch start` - random color
- `/colorclutch start light_blue` - choose the color (red, blue, light_blue, lime, pink, ...)
- `/colorclutch stop` - cancel a countdown
- `/colorclutch auto on|off` - a new round every 2 minutes (off by default)

## How blocks get a color
If the block's id contains a color word (`blue_wool`, `pink_petals`, `lime_concrete`, ...) that is its color.
Otherwise the block's map color is matched to the nearest of the 16 dye colors, so it is approximate:
grass counts as lime/green, dirt as brown, stone as gray, and so on.
Bedrock, barriers, chests and other blocks with inventories are never removed.

Credits: structure based on DeathLetter by KooBrs (CC BY 4.0). Fabric 1.21.11 version by Azio.
Build: Java 21, `gradle build`, or push to GitHub and use the included Actions workflow.
