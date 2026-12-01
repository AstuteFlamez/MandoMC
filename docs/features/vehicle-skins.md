# Vehicle skins

## Player experience

Right-click a deployed vehicle to open Vehicle controls. The bottom-right vehicle item shows hull health, rhydonium, top speed, seat count, hyperdrive capability, and the equipped skin. Owners with skin access can click that item to open the picker. A seated pilot can also open the controls with `/vehicle menu` and use the bottom-left **Hyperdrive** compass on supported ships. Each skin choice previews the vehicle and marks the equipped paint. Select **Factory** to return to the original paint.

## Rules

The `mandomc.vehicles.skins` permission is opt-in. The owner and permission are checked again when a player clicks a choice. The menu works within the standard Vehicle controls range. The selection is free and applies to the current vehicle. That vehicle keeps its paint when packed, transferred, redeployed, or restored after a restart. Older vehicles start in Factory paint.

## Skins

- **Scout White** gives the 74-Z speederbike off-white panels with cool gray shadows. Its painted wear and dark hardware carry over from the original pixel art. [The Mandalorian scout speeder reference](https://www.sideshow.com/collectibles/star-wars-scout-trooper-and-speeder-bike-hot-toys-906340)
- **Blue Squadron** gives the X-wing deep blue fuselage and wing markings. The palette comes from the in-game U-wing and the livery is based on Antoc Merrick's fighter in *Rogue One*. [Blue Leader reference](https://www.hasbropulse.com/uk/product/star-wars-the-vintage-collection-antoc-merricks-xwing-fighter/F28855L00) · [Lucasfilm's U-wing reference](https://www.starwars.com/news/ships-of-the-galaxy-u-wing)
- **Mining Guild** gives the TIE Fighter a yellow cockpit, charcoal solar panels, and an open V-shaped cut in the forward edge of each stabilizer. The gold ribs, aligned Guild crests and octagonal gray hubs are painted directly onto the wings. The preview uses the same wing profile. It uses the standard TIE's controls and stats. [The Call concept art](https://www.starwars.com/series/star-wars-rebels/the-call-concept-art-gallery?image_id=56bb8d89304989b492264fb6)

## Ownership and integration

The vehicle lifecycle journal stores the skin ID alongside the vehicle identity. Factory paint uses the original ModelEngine models. ModelEngine swaps the item models on the existing render bones, including animated wings and landing gear. Mining Guild replaces the geometry on both wing bones and reuses the TIE's attachment points. Regenerate its authored pixel atlas, wing meshes and item preview with `python3 scripts/build-mining-guild-tie.py` in an environment with Pillow.

## Verification

`VehicleSkinProbe` checks both menu entry points, owner and permission boundaries, stale clicks, Factory restoration, packing and redeployment, ModelEngine render items and a full Paper restart. The tooling suite checks the skin routes and shared model geometry.
