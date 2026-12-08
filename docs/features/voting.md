# Voting and the Camtono Crate

Players use `/vote` for the server listings. Every accepted vote awards 500 native credits and one physical Camtono Crate Key. When inventory space runs out, use `/crates claim` to collect queued keys and redeem older virtual balances. VotingPlugin queues offline votes until the player joins; unjoined names and unknown services are rejected. Rewards use MandoMC commands, with no second currency store. The configured services are Minecraft-MP, Minecraft Server List, MinecraftServers.org, Planet Minecraft and Minecraft.Buzz.

An operator uses `/setcrate camtono`, aims the private hologram at the floor, and right-clicks to place it. Left-click exits placement. The placed crate advertises its key and click controls. Players left-click to preview or right-click to open, and can also use `/crates preview camtono`, `/crates open camtono`, and `/crates keys`. The crate records its location, including facing, in server-owned data. Opening saves the fixed result with the consumed key before the crate shakes and displays the reward roulette. Uncollected rewards are available through `/crates claim`.

The initial reward table is configurable: 40% eight agrinium scraps, 30% eight electrum scraps, 20% four durasteel scraps, 8% one beskar scrap, 2% one white kyber. Each opening consumes one key.

NuVotifier listens on the allocated TCP port 19132. Private RSA keys and the V2 token belong only in the ignored runtime or encrypted secret store. Public voting sites use the public key from `plugins/Votifier/rsa/public.key`; never upload `private.key`. The migration preserves the existing RSA identity so registered public keys remain valid. Production host is 142.4.206.185. Website endpoint changes and their test-vote acknowledgements must be verified separately from listener startup.

Plugin artifacts are hash-pinned in `server/plugins.lock.json`. Reviewed `VoteSites.yml` and the credential-free presentation/storage policy in `Config.yml` are deployed from Git; listener configuration, credentials, vote databases and crate placement are excluded. The secret scanner checks Git history before CI builds. Four exact historical false positives (asset hashes and a public Figma ID) are documented in `.gitleaksignore`.

For a disposable full-runtime check, compile `VotingProbe.java` alongside `NativeProbePlayers.java` using the candidate and Paper library classpath, install only into a loopback fixture, then run `scripts/test-vote-listener.py --runtime <fixture>`. The probe requires one encrypted TCP vote to produce exactly 500 credits and one key. Probe plugins must never enter a production image.

## Development parity (2026-11-13)
Development uses the same pinned voting plugins, five site links, 500-credit reward and native
Voting Crate definition as production. Its NuVotifier listener binds to loopback with its own
private identity. Public websites retain the production endpoint. Only the vote crate's saved
block binding is mirrored; player balances, vote history and existing Kyber/KOTH placements
remain owned by each server. New feature deployments and restarts happen on development first.
