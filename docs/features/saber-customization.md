# Saber customization
Status: verified in a disposable Paper 26.3 server
Branch: bilal/saber-workbench-plain

## Player experience

Completing Ilum awards a random kyber crystal once per rolling 24 hours. Existing Kyber Crate keys still open the crate on Batuu. Black Kyber is one of Ilum’s rare results.

Craft a Single, Double or Crossguard Hilt, then right-click a placed Saber Workbench. Fit your hilt and kyber in the marked sockets or shift-click them from your inventory. The bench shows the current design and the parts you have. Open Designs, select a compatible model, and return to the bench with that design fitted. Finish consumes one Precision Emitter Coil, one Durasteel Ingot and one Plasma Capacitor Array.

Fit a finished saber to browse appearances for its type. Insert another crystal to see the designs available in its color. Applying a color change returns the old crystal and keeps the saber’s name, wear, repair history and upgrades. Upgrades opens the anvil with native XP and book rules.

## Rules

- Single blade deals 8 base damage at 1.6 attack speed. Double blade deals 7 at 2.0, with a wider spinning throw. Crossguard deals 10 at 1.2.
- Color sets blade appearance. All three types use the shared throw and guard charge rules. Sharpness, Endurance and Recovery follow their existing enchantment rules.
- The library uses the existing authored saber models. Singles cover all eight kyber colors. Doubles use blue, green or red. Crossguards use blue or red. If the combination has no design, the bench lists the colors that fit. Black Kyber and a Single Hilt offer the Darksaber.
- Previously crafted standard sabers convert to a design of the same type and keep their metadata. A saber built with a color that has no design uses an existing appearance of that type and returns its original crystal when a supported one is fitted.
- The first-join training saber keeps 4 base damage. Its appearance is fixed and it accepts upgrades.
- The five old hilt items convert to Single Hilts. Already placed workbenches open the picker in place.
- Closing the picker returns held inputs. A full inventory blocks confirmation when the results cannot fit. Unclaimed Ilum rewards can be recovered with `/crates claim`.
- Workbench use is limited to nearby players out of combat and on foot.

## Ownership and integrations

The workbench owns assembly, style selection and input escrow. The recipe guide displays assembly from the same design definitions. Paper owns enchantment combinations and costs. The crate service rolls and stages Ilum rewards. The named saber models retain their upstream references. The workbench uses the plain inventory interface while the stonecutter design is evaluated. The three hilts use flat sprites derived from the old Straight Hilt art. Each sprite has an empty recess. A shared mask supplies the crystal color when the item display enables it.

## Verification

The Java reactor, saber pack checks and packaged knowledge check passed. A Paper 26.3 fixture passed 61 checks using actual click packets for the library transition, selection, assembly, inventory-full recovery, incompatible colors, migration, crystal swaps, enchantment XP costs and Ilum completion.

## Pause note

The placed block uses the smithing table appearance pending delivery of the custom workbench model.


## Planned hologram workbench

The workbench is two blocks wide. Its two saddles support one hilt lying across the bench. Left- or right-click either half or the active hologram prompt with a valid part in the main hand.

- The idle prompt reads **Fit a hilt**. Fitting a hilt places its visual over the saddles and changes the prompt to **Fit kyber**.
- Fitting kyber colors the inset on the hilt. If that pair has no design, the prompt lists compatible colors and the crystal stays in the player’s hand.
- The hologram shows up to three existing saber designs on each page. Show Previous and Next on the sides when those pages exist. Clicking one design selects it. **Assemble** shows the selected name and missing materials, then confirms the build when the materials are present.
- Click the bench with another hilt or crystal in hand to swap that part and get the old one back. A hilt swap that makes the fitted crystal incompatible also returns that crystal. Fitting a finished saber starts a restyle with its current parts and preserves the saber’s name, wear and upgrades.
- Empty-hand **Remove Hilt**, **Remove Kyber** and **Return All** actions make removal deliberate. The first player to fit a part owns the draft. Walking away or leaving the server releases the workbench and returns parts, with saved delivery for inventories without space.

Use ItemDisplays for the fitted hilt and existing saber previews, TextDisplays for the labels, and separate clickable hitboxes for the prompts and controls. The preview display enables custom model-data flag 0 and supplies the crystal color at color index 0. The final block asset determines the exact saddle positions and display rotation. The first in-world check should fit a Double Hilt with blue kyber, select a design, swap in red kyber, and return all parts without opening an inventory screen.
