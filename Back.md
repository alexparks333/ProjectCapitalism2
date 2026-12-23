# The Back slot

One more place on every player's body, for things worn on the back. Code: `back/` (`Back` = the rules and the
attachment's value, `BackSlot` = the slot), `mixin/InventoryMenuMixin` (adds it to the inventory),
`mixin/CreativeBackSlotMixin` (places it in the creative inventory), `client/BjornLayer` (draws what's worn).

- **Where:** in your inventory, just above the offhand slot, to the right of your player (inventory slot 46, x 77 y 44).
  The vanilla inventory picture has no slot there, so its frame is drawn on (`client/BackSlotFrame`,
  `mixin/InventoryScreenMixin`); empty, it shows a backpack outline (`textures/gui/sprites/container/slot/back.png`) and
  hovering it says "Back: Wear a bag or an Animal Bjorn here". In the creative inventory it's left of the offhand slot.
- **What fits:** one item from the item tag **`capitalism:back_items`** (`data/capitalism/tags/item/back_items.json`). Now:
  the **Animal Bjorn** (`PetTrainer.md`), **Phoenix Wings** (`Cases.md`, only for looks) and the **Designer's bags** (Backpack, Food Satchel, Seed Satchel: `Designer.md`;
  a new bag goes in the tag too).
- **A worn bag adds slots** (a leather pouch beside the inventory, `designer/BagSlot`, `client/BagPanel`). Its things
  only stay in it while it's worn: taking it off **spills them on the ground** (`Back.set` and `BackSlot.remove` call
  `designer/Bags.spill`). Dying drops them and **destroys the bag**. `Back.peek` reads the slot without creating its data
  (the bag slots ask while a player is still being made).
- **Saved** with the player (`ModAttachments.BACK`) and **synced to everyone who can see them**, so what's on your back
  shows on you (`client/BjornLayer`).
- **Dying** drops it like the rest of your things; with keepInventory you keep it.

## Testing
`pets/PetTests` > `pet_bjorn`: the inventory has the Back slot (slot 46), only `back_items` fit, and dying drops it.

## On an Armor Stand (`back/StandDisplay`, `client/ArmorStandDisplayLayer`)

For showing off: right-click an **Armor Stand** holding a **Designer's bag** or **Phoenix Wings** and the stand wears it
on its back (one at a time; not the Animal Bjorn, which holds an animal). **Sneak + right-click** the stand with an
**empty hand** to take it back. Breaking the stand drops it (with its armor). Kept on the stand
(`ModAttachments.STAND_BACK`, synced so everyone sees it), drawn with the same models the players wear (the wings
folded). The **cosmetic hats** (Chef's Hat, Welder's Mask, Wizard's Hat, Farmer's Hat, Founder's Hat and Spectacles,
Phoenix's Headwrap, Traveler's Pipe, Ghost Sheet, Crab Eyes, the Noise-Cancelling Headphones) and the **Pirate Hat** go
in a stand's head slot like any helmet (vanilla right-click) and are drawn on it too. Tested by
`designer/DesignerTests` ("designer_stand"); `-Pphoto=bags` has a stand shot.
