# Herblore Bank

Herblore Bank automatically uses ingredients already stored in the bank.

- **Clean grimy herbs** withdraws 28 level-appropriate herbs with a matching
  bank-X preset and rapidly cleans distinct inventory slots. Any herb whose
  first click is dropped is handled by a slower retry pass.
- **Make unfinished potions** combines clean herbs with vials of water.
- **Finish potions** combines supported unfinished potions with banked
  secondary ingredients.
- **Make super combat potions** withdraws up to 7 each of torstol potion
  (unf) (or clean torstol), super attack(4), super strength(4), and super
  defence(4), then makes super combat potion(4).
- Recipes above the player's current Herblore level are ignored.
- When several recipes are available, the plugin can prefer the highest-level
  recipe.
- A full batch uses the bank's matching **Withdraw-X** preset in one click.
  Set Withdraw-X to **7** for super combat potions so all four ingredients
  are withdrawn with one click each.
  Exact remaining stacks use **Withdraw-All**; only uneven final batches fall
  back to repeated **Withdraw-1** actions.
- Near-Reality's production quantity interface is set to **All** before the
  product is selected.

Enable the plugin while logged in. It deposits the current inventory, processes
available recipes one batch at a time, and stops when no supported recipe can be
made from the remaining bank supplies.
