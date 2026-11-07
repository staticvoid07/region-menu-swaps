# Region Menu Swaps

Custom left-click swaps, shift-click swaps and menu hides for any item, NPC or object, optionally limited to the regions you choose.

For example, make *Crafting Guild* the left-click option on your max cape only while you are at the bank you use, or hide *Drop* everywhere.

## Features

- **Swaps**: move any menu entry to left-click.
- **Shift-click swaps**: move any menu entry to left-click while shift is held.
- **Hides**: remove menu entries you never want to see.
- **Print region ID**: shows your current region ID in chat whenever it changes, so you can find the IDs to use in your rules.

## Rule syntax

Each of the Swaps, Shift-click swaps and Hides boxes takes one rule per line:

```
[regionIds:] option[, target[, topOption[, topTarget]]]
```

| Part | Meaning |
| --- | --- |
| `regionIds` | Optional. Comma separated region IDs the rule is active in. Leave it out (or use `*`) to apply the rule everywhere. |
| `option` | The menu option, e.g. `Crafting guild`. |
| `target` | Optional. The item, NPC or object, e.g. `Max cape`. |
| `topOption`, `topTarget` | Optional. Only apply the rule when the current left-click entry matches these. |

- Matching is not case sensitive.
- `*` is a wildcard, e.g. `Withdraw-*` or `*rune*`. An empty field matches anything.
- Lines starting with `//` or `#` are ignored.
- When several swap rules match, the one higher in the list wins.
- Entries inside sub menus (such as the max cape teleports) use their parent's target, so `Crafting guild, Max cape` works.
- Shift-click swaps replace the regular swaps while shift is held.
- Examine and Cancel are only hidden once the menu is opened, so the core Menu Entry Swapper's shift-click settings and spell cancelling keep working.

### Examples

```
// Max cape to Crafting Guild at the Grand Exchange and Edgeville
12598, 12342: Crafting guild, Max cape

// Teleport to house with the Construction cape in the Crafting Guild
11571: Tele to POH, Construction cape*

// Everywhere
Use, Rune pouch
```

Shift-click swaps:

```
12342: Bank, Banker
```

Hides:

```
Drop, *
12342: Walk here
```

## Limitations

Player options, blackjacking options and spells cast on players or NPCs are never swapped or hidden.
