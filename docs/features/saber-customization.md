# Saber customization
Status: live on local dev
Branch: bilal/hologram-saber-workbench

## Player experience

Completing Ilum awards a random kyber crystal once per rolling 24 hours. Existing Kyber Crate keys still open the crate on Batuu. Black Kyber is one of Ilum’s rare results.

Craft a Single, Double or Crossguard Hilt. Hold it and click either half of the workbench or its Fit Hilt hologram. Left- and right-click both fit parts from the main hand. The hilt sits across the workbench, with an empty recess until you click with compatible kyber.

Browse three existing designs at a time with Previous and Next. Design names, navigation and part controls each have their own row, with transparent backgrounds and text shadows. Click a design to select it, then Assemble. Assembly uses one fitted hilt and its compatible kyber crystal. A finished saber can be fitted and restyled. Its name, wear, repair history and upgrades carry over, and applying a crystal change returns the old crystal. Apply enchantment books at an ordinary anvil.

## Rules

- Single blade deals 8 base damage at 1.6 attack speed. Double blade deals 7 at 2.0, with a wider spinning throw. Crossguard deals 10 at 1.2.
- Color sets blade appearance. All three types use the shared throw and guard charge rules. Sharpness, Endurance and Recovery follow their existing enchantment rules.
- The library uses the existing authored saber models. Singles cover all eight kyber colors. Doubles use blue, green or red. Crossguards use blue or red. If the combination has no design, the bench lists the colors that fit, with each name tinted to match its crystal. Black Kyber and a Single Hilt offer the Darksaber.
- Previously crafted standard sabers convert to a design of the same type and keep their metadata. A saber built with a color that has no design uses an existing appearance of that type and returns its original crystal when a supported one is fitted.
- The first-join training saber keeps 4 base damage and can use enchantment books at an anvil.
- The five old hilt items convert to Single Hilts. Already placed benches accept hologram interactions. Newly placed benches use two supported cells.
- Hold a replacement and click the bench to swap a part. An incompatible hilt swap returns the previous crystal. Empty-hand Remove Hilt, Remove Kyber and Return All release deposited parts.
- One player owns a draft. Walking away, quitting or changing worlds releases it. If inventory is full, returned parts stay in the player’s saved data until storage is available. Staff Mode has its own fitting inventory and returns. Confirmation requires space for the saber and any returned crystal. Unclaimed Ilum rewards can be recovered with `/crates claim`.
- Workbench use is limited to nearby players out of combat and on foot.

## Ownership and integrations

The workbench owns assembly, style selection and input escrow. The recipe guide displays assembly from the same design definitions. Paper owns enchantment combinations and costs. The crate service rolls and stages Ilum rewards. The named saber models retain their upstream references. ItemDisplays render the hilt and previews. TextDisplays label separate clickable hitboxes. The three hilts use flat sprites derived from the old Straight Hilt art. Each sprite has an empty recess. A shared mask supplies the crystal color when the item display enables it.

## Verification

The exact dev candidate passed 49 Paper checks covering two-block placement and breaking, native hologram clicks, ownership, compatibility, tinting, pagination, confirmation, swaps, restyling and returning player escrow. The resource pack retains the existing saber models and supplies a shared tint for the fitted hilt.

## Pause note

Two smithing tables form the interim stand-in. The commissioned model will provide the final mounts and display offsets.
