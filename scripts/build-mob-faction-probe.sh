#!/usr/bin/env bash
# Build a probe for an isolated copy of the configured development server.
set -euo pipefail
source "$(dirname "$0")/java-env.sh"
runtime="${MANDOMC_RUNTIME:?Set MANDOMC_RUNTIME to an isolated Paper runtime}"
probe="$MANDOMC_ROOT/.local/mob-faction-probe"
mkdir -p "$probe/classes"
classpath="$MANDOMC_ROOT/plugin/target/MandoMC.jar:$runtime/plugins/*"
while IFS= read -r -d '' library; do
    classpath="$classpath:$library"
done < <(find "$runtime/libraries" -name '*.jar' -print0)
javac --release 25 -cp "$classpath" -d "$probe/classes" "$MANDOMC_ROOT/scripts/integration/MobFactionCombatProbe.java"
cat > "$probe/classes/plugin.yml" <<'YAML'
name: MobFactionCombatProbe
version: '1'
main: net.mandomc.verification.MobFactionCombatProbe
api-version: '26.3'
depend: [MandoMC, MythicMobs, WeaponMechanics, ModelEngine]
YAML
jar --create --file "$probe/MobFactionCombatProbe.jar" -C "$probe/classes" .
echo "Built $probe/MobFactionCombatProbe.jar. The probe creates arenas and stops the isolated server after testing."
