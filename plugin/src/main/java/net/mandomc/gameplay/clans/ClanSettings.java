package net.mandomc.gameplay.clans;

import org.bukkit.configuration.ConfigurationSection;

public record ClanSettings(int members, int chunks,
                           long inactiveMillis, long reclamationDelayMillis, int restoreBudget,
                           boolean friendlyFire) {
    public static ClanSettings read(ConfigurationSection config) {
        if(config.getInt("schema-version")!=1)throw new IllegalArgumentException("clans/settings.yml: invalid schema");
        // Respect an explicitly configured legacy delay even when bundled defaults supply the new key.
        String delayKey = !config.contains("reclamation-delay-seconds", true) && config.contains("public-loot-seconds", true)
                ? "public-loot-seconds" : "reclamation-delay-seconds";
        return new ClanSettings(value(config,"max-members",1,100),value(config,"max-claims",1,100),
                value(config,"inactive-seconds",1,31536000)*1000L,value(config,delayKey,1,604800)*1000L,
                value(config,"restore-blocks-per-step",1,256),config.getBoolean("friendly-fire",false));
    }
    private static int value(ConfigurationSection c,String key,int min,int max) {
        int value=c.getInt(key);
        if(value<min||value>max)throw new IllegalArgumentException("clans/settings.yml: invalid "+key);
        return value;
    }
}
