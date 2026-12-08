# Vehicle skins

## Player experience

Right-click a deployed vehicle to open Vehicle controls. The bottom-right vehicle item shows hull health, rhydonium, top speed, seat count, hyperdrive capability, and the equipped skin. Owners with skin access can click that item to open the picker. A seated pilot can also open the controls with `/vehicle menu` and use the bottom-left **Hyperdrive** compass on supported ships. Each skin choice previews the vehicle and marks the equipped paint. Select **Factory** to return to the original paint.

Packed vehicles show their selected paint in inventory and in both held views. The item tooltip lists **[Selected Skin]** next to the vehicle's stats. Previously packed vehicles pick up the new display when a player logs in, opens their container, or collects the item from the ground.

## Rules

The `mandomc.vehicles.skins` permission is opt-in. The owner and permission are checked again when a player clicks a choice. The menu works within the standard Vehicle controls range. The selection is free and applies to the current vehicle. That vehicle keeps its paint when packed, transferred, redeployed, or restored after a restart. Older vehicles start in Factory paint.

## Skins

- **Scout White** gives the 74-Z speederbike off-white panels with cool gray shadows. Its painted wear and dark hardware carry over from the original pixel art. [The Mandalorian scout speeder reference](https://www.sideshow.com/collectibles/star-wars-scout-trooper-and-speeder-bike-hot-toys-906340)
- **Blue Squadron** gives the X-wing deep blue fuselage and wing markings. The palette comes from the in-game U-wing and the livery is based on Antoc Merrick's fighter in *Rogue One*. [Blue Leader reference](https://www.hasbropulse.com/uk/product/star-wars-the-vintage-collection-antoc-merricks-xwing-fighter/F28855L00) · [Lucasfilm's U-wing reference](https://www.starwars.com/news/ships-of-the-galaxy-u-wing)
- **Partisan** gives the X-wing and U-wing the charcoal hulls and white markings of Saw Gerrera's fighters. The X-wing carries Cavern Angels wing bands. The U-wing has pale canopy panels and lengthwise wing stripes. [Licensed paint reference](https://www.rekreationgames.com/copy-of-star-wars-x-wing-tie-reaper.html) · [Star Wars Rebels U-wing production art](https://www.starwars.com/series/star-wars-rebels/in-the-name-of-the-rebellion-behind-the-scenes-gallery)
- **Carson Teva** gives the X-wing the pale gray hull, dark burgundy bands and ochre markings of the New Republic patrol fighter from *The Mandalorian*. The paint uses the existing X-wing's meshes in flight and as a packed item. [Revell’s licensed paint reference](https://blog.revell.com/en/2025/modellbau/carson-tevas-x-wing-fighter-in-157-a-galactic-modelbuilding-experience/) · [New Republic X-wings](https://www.starwars.com/databank/new-republic-x-wings)
- **Sabine Wren** gives the TIE Fighter orange and yellow inner wing panels, checkerboard pylons, and a gold Rebel starbird under the cockpit. [Lucasfilm’s Sabine Wren art feature](https://www.starwars.com/news/5-inspirational-works-of-art-from-sabine-wren) · [Production paint sheet](https://vignette1.wikia.nocookie.net/starwarsrebels/images/b/ba/Fire_Across_the_Galaxy_Concept_Art_23.jpg/revision/latest?cb=20150303060646)

## Ownership and integration

The vehicle lifecycle journal stores the skin ID alongside the vehicle identity. Factory paint uses the original ModelEngine models. The other paints reuse the existing geometry with separate native pixel textures. ModelEngine swaps the item models on the existing render bones, including animated wings and landing gear.

The packed stack stores its visual model and tooltip. The lifecycle journal remains authoritative for the deployed skin, and the packed vehicle ID and token tie the two together.

Sabine’s TIE maps the inward face of each wing to its own painted tile. Regenerate the Partisan and Sabine assets with `python3 scripts/build-partisan-skins.py` and `python3 scripts/build-sabine-wren-skin.py` in an environment with Pillow.

## Verification

`VehicleSkinProbe` checks both menu entry points, owner and permission boundaries, stale clicks, Factory restoration, packing and redeployment, ModelEngine render items and a full Paper restart. The tooling suite checks the skin routes and shared model geometry.
