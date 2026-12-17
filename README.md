# ChessSMP

Paper plugin (1.21.11, Java 21).

## Build
    mvn clean package
Jar ends up in `target/ChessSMP.jar` -> drop into `plugins/`. Build with JDK 21 and Maven.

## How it works
- Everyone starts with **3 energy** (max **8**).
- **Killing a player = +1 energy**, dying = -1 energy.
- At **5 energy** you're rolled a random chess piece (Pawn/Knight/Bishop/Rook/Queen/King).
- The **first player ever** to roll a piece gets an **upgraded** version (stronger, shorter cooldowns, marked with a star).
  If you reroll away and later roll that piece again, it's still upgraded.
- Use the **Chess Board** item (soulbound):
  - Right-click: Ability 1
  - Shift + Right-click: Ability 2
  - Left-click: Ultimate (only at 8/8 energy)
- **0 energy = CHECKMATE**: you're kicked and can't rejoin until revived with a **Revive Token**.

## Items
| Item | Use |
|---|---|
| Chess Board | Triggers piece abilities |
| Revive Token | Right-click -> pick a checkmated player to revive |
| Reroll Token | Reroll into a different piece |
| Energy Crystal | +1 energy |
| Kingslayer (legendary) | +25% damage, wither on hit, double vs Kings |
| Bishop's Staff (legendary) | Right-click holy beam |

Revive Token and Reroll Token have crafting recipes (see `ItemManager.java`). Everything else is given with
`/chess give <player> <item>`.

## Commands
`/chess info [player]`, `/chess board`, and (op / `chesssmp.admin`):
`/chess energy <set|add> <player> <n>`, `/chess piece <player> <piece|none>`,
`/chess give <player> <item>`, `/chess revive <player>`

All numbers (energy, thresholds, upgrade strength) live in `config.yml`.
