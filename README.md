# Region Menu Swaps

Custom left-click swaps, shift-click swaps and menu hides for any item, NPC or object, scoped to regions you capture in-game or applied everywhere.

For example, make *Crafting Guild* the left-click option on your max cape only while you are at your bank, or hide *Drop* everywhere.

## Features

- **Side panel configuration**: stand in an area and click **Add current region** to create a rule group for that region, or **Add global** for rules that apply everywhere.
- **Multiple regions per group**: click **Include current** inside any region group to have its rules apply in additional locations too.
- **Swaps**: move any menu entry to left-click.
- **Shift-click swaps**: move any menu entry to left-click while shift is held.
- **Hides**: remove menu entries you never want to see.

## Rule syntax

Each **Swaps**, **Shift-click swaps**, and **Hides** box takes one rule per line:

```
option[, target[, topOption[, topTarget]]]
```

| Part | Meaning |
| --- | --- |
| `option` | The menu option, e.g. `Crafting guild`. |
| `target` | Optional. The item, NPC or object, e.g. `Max cape`. |
| `topOption`, `topTarget` | Optional. Only apply the rule when the current left-click entry matches these. |

- Matching is not case sensitive.
- `*` is a wildcard, e.g. `Withdraw-*` or `*rune*`. An empty field matches anything.
- Lines starting with `//` or `#` are ignored.
- When several swap rules match, lower groups in the panel and lower lines within a box win.
- Entries inside sub menus (such as the max cape teleports) use their parent's target, so `Crafting guild, Max cape` works.
- Shift-click swaps replace the regular swaps while shift is held.
- Examine and Cancel are only hidden once the menu is opened, so the core Menu Entry Swapper's shift-click settings and spell cancelling keep working.

### Examples

Swaps (in a captured bank group):

```
// Max cape to Crafting Guild
Crafting guild, Max cape
```

Swaps (in a global group):

```
Use, Rune pouch
```

Shift-click swaps:

```
Bank, Banker
```

Hides:

```
Drop, *
Walk here
```

## Limitations

Player options, blackjacking options and spells cast on players or NPCs are never swapped or hidden.
