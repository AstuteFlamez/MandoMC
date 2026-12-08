# Item Databank and Jawa buyback

## Player experience

Open `/databank` or `/db` to browse MandoMC items and the Minecraft ingredients and supplies used in their recipes. Search by item name or switch to **Uses this ingredient**. Item previews show rarity and category. Hover an ingredient or drop to see its source. Click a craftable item to see the workstation, layout and output quantity. Back returns to the recipe or results you were viewing.

Plastoid marks the Materials tab, a Circuit Board marks Components, and an ignited blue lightsaber marks Lightsabers. Items in Components display their component badge. The stone pickaxe, axe, shovel and hoe appear in Tools. Supplies includes plants players can grow and harvest. The dye previews show how to mix obtainable colors, starting with Electrum Dust for blue dye. Brown wool comes from adult Banthas on Tatooine.

Look for clay along the banks of underground water pools in the Tatooine wilderness. One clay block drops four clay balls without Silk Touch. Two clay balls, one sand and one coal make two Plastoid. The first starter kit includes 16 string for crafting a fishing rod. Raw Agrinium and its storage block remain listed for players with legacy stock.

The Agrinium Pickaxe takes three Agrinium ingots and two sticks. It is also the pickaxe used in the Rhydonium Drill recipe. The standalone Rhydonium Canister has been retired from crafting and the Databank.

Right-click a brown Jawa in the Tatooine wilderness or a gray Jawa on Batuu to open **Sell Goods** directly. Hover an item to see its price, deposit it and confirm the quoted total.

## Rules

The Databank cannot transfer item previews. Items that only have a source are hover-only. Empty recipe cells stay empty. `/db`, `/wiki`, `/recipes` and `/recipe` open the Databank with the same permission. The `guide.hidden-results` list applies to browsing, search, direct recipe lookup and tab completion. It includes building signs, ammunition, the Money Note, the legacy X-wing and items without a current survival source. If a visible recipe uses a hidden item, its grid still shows the required ingredient and quantity. The Imperial Crate Key and Black Kyber return to the Databank when King of the Hill is enabled. Native recipes use their registered ingredient choices. Metal storage recipes remain available as alternate layouts when a refining recipe is preferred.

Both Jawa types use the same buyback rates and transaction ledger. Jawa buyback prices are whole credits per item. Older bundle rates are converted to the nearest whole credit per item with a minimum of one credit. Closing without confirming returns the deposit and cursor. Tutorial sales use practice items and pay no real credits.

## Smallest playable version

Open the E-11 recipe, click Durasteel, and hover its scrap to see where to mine it. Find the Jawa Ionization Blaster in Weapons and read its Tatooine drop source. Sell a stack of sand and one Durasteel Scrap together. The Jawa quotes one credit per sand and 28 credits per scrap.

## Ownership and configuration

The item catalog supplies identities and categories. The Databank uses the recipe registry and `items/recipes.yml`. A standalone listing needs a visible recipe or an acquisition note. Blank notes and the default missing-source message do not qualify. This rule also applies to search and tab completion.

`mobs/jawas.yml` defines item-specific rates in `shop.purchases` and the default in `shop.default-sell-price`. Each catalog item and each registered Minecraft item has its own whole-credit price. The $1 default covers newly added items until a price is assigned. Restart to apply config changes. The sell tray retains the existing credit ledger and saved item custody.

## Verification

Use the `RecipeAcquisitionProbe` and `JawaBuyerProbe` in a disposable Paper runtime. Verify recipe navigation, sources, preview protection, both shop entry points, mixed payouts and deposit returns.
