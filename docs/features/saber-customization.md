# Saber customization
Status: verified in a disposable Paper 26.3 server
Branch: bilal/saber-customization

## Player experience

Completing Ilum awards a random kyber crystal once per rolling 24 hours. Existing Kyber Crate keys still open the crate on Batuu. Black Kyber is one of Ilum’s rare results.

Craft a Single, Double or Crossguard Hilt, then right-click a placed Saber Workbench. Shift-click the hilt and crystal into the picker, or place them in the marked slots. Browse matching designs with the arrows. The preview shows the finished saber, its base stats and the remaining parts. Confirm to assemble it with a Precision Emitter Coil, a Durasteel Ingot and a Plasma Capacitor Array from your inventory.

Insert a finished saber to browse appearances of its hilt type. Insert a different crystal to browse its color. Confirming a color change returns the old crystal and keeps the saber’s name, damage value, repair history and enchantments. The Upgrades button opens the anvil for applying and combining books at native XP costs.

## Rules

- Single blade deals 8 base damage at 1.6 attack speed. Double blade deals 7 at 2.0, with a wider spinning throw. Crossguard deals 10 at 1.2.
- Color sets blade appearance. All three types use the shared throw and guard charge rules. Sharpness, Endurance and Recovery follow their existing enchantment rules.
- One standard design covers every hilt and crystal combination alongside compatible named designs. Black Kyber and a Single Hilt offer the Darksaber.
- The first-join training saber keeps 4 base damage. Its appearance is fixed and it accepts upgrades.
- The five old hilt items convert to Single Hilts. Already placed workbenches open the picker in place.
- Closing the picker returns held inputs. A full inventory blocks confirmation when the results cannot fit. Unclaimed Ilum rewards can be recovered with `/crates claim`.
- Workbench use is limited to nearby players out of combat and on foot.

## Ownership and integrations

The workbench owns assembly, style selection and input escrow. The recipe guide displays assembly from the same design definitions. Paper owns enchantment combinations and costs. The crate service rolls and stages Ilum rewards. The named saber models retain their upstream references. The pack includes distinct local hilt models and standard saber models.

## Verification

The Java reactor, saber pack checks and packaged knowledge check passed. A Paper 26.3 fixture passed 49 checks using actual click packets for browsing, assembly, inventory-full recovery, crystal swaps, enchantment XP costs and Ilum completion.

## Pause note

The placed block uses the smithing table appearance pending delivery of the custom workbench model.
