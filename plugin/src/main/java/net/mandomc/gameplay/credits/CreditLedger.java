package net.mandomc.gameplay.credits;

import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import org.bukkit.configuration.file.YamlConfiguration;

/** Integer cents, atomic transfers and replace-on-success persistence. Call mutations on one IO executor. */
public final class CreditLedger {
    public static final long MAX = 9_000_000_000_000_000L;
    private final Path file;
    private volatile Set<UUID> tutorialRewards = Set.of();
    private volatile Set<UUID> discordRewards = Set.of();
    private volatile Set<String> tutorialSections = Set.of();
    private volatile Map<UUID, Long> balances;
    private volatile Map<UUID, Integer> drillLevels = Map.of();
    private volatile net.mandomc.gameplay.auction.AuctionBook auctions = net.mandomc.gameplay.auction.AuctionBook.empty();
    public net.mandomc.gameplay.auction.AuctionBook auctions() { return auctions; }
    public CreditLedger(Path file) throws Exception {
        this.file = file;
        if (!Files.exists(file)) { balances = Map.of(); return; }
        var yaml = new YamlConfiguration(); yaml.load(file.toFile());
        if (yaml.getInt("schema-version", -1) != 1 || !yaml.isConfigurationSection("balances"))
            throw new IllegalArgumentException("credits-data.yml: invalid schema");
        var result = new HashMap<UUID, Long>();
        for (String id : yaml.getConfigurationSection("balances").getKeys(false)) {
            Object raw = yaml.get("balances." + id);
            if (!(raw instanceof Long || raw instanceof Integer)) throw new IllegalArgumentException("credits-data.yml: invalid cents for " + id);
            long cents = ((Number) raw).longValue();
            validate(cents); result.put(UUID.fromString(id), cents);
        }
        tutorialSections = Set.copyOf(yaml.getStringList("tutorial-section-rewards"));
        discordRewards = yaml.getStringList("discord-link-rewards").stream().map(UUID::fromString)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        tutorialRewards = yaml.getStringList("tutorial-rewards").stream().map(UUID::fromString)
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
        var drills = yaml.getConfigurationSection("drill-upgrades");
        if (drills != null) {
            var levels = new HashMap<UUID, Integer>();
            for (String id : drills.getKeys(false)) {
                int level = drills.getInt(id);
                if (level < 2) throw new IllegalArgumentException("Invalid paid drill level for " + id);
                levels.put(UUID.fromString(id), level);
            }
            drillLevels = Map.copyOf(levels);
        }
        balances = Map.copyOf(result);
        auctions = net.mandomc.gameplay.auction.AuctionBook.read(yaml.getConfigurationSection("auction-house"));
    }
    public static long amount(String input) {
        if (!input.matches("[0-9]{1,14}(?:\\.[0-9]{1,2})?")) throw new IllegalArgumentException("amount");
        try { long cents = new BigDecimal(input).movePointRight(2).longValueExact(); validate(cents); return cents; }
        catch (ArithmeticException error) { throw new IllegalArgumentException("amount"); }
    }
    private static void validate(long cents) { if (cents < 0 || cents > MAX) throw new IllegalArgumentException("amount"); }
    public static String format(long cents) { return String.format(Locale.US, "%,d.%02d", cents / 100, cents % 100); }
    public static String formatPrice(long cents) {
        return cents % 100 == 0 ? String.format(Locale.US, "%,d", cents / 100) : format(cents);
    }
    public long balance(UUID id) { return balances.getOrDefault(id, 0L); }
    public int drillLevel(UUID serial, int legacyLevel) {
        return serial == null ? legacyLevel : Math.max(legacyLevel, drillLevels.getOrDefault(serial, 1));
    }

    /** The drill keeps its serial through pickup. Its paid level and the buyer's debit commit together. */
    public synchronized boolean buyDrillUpgrade(UUID payer, UUID serial, int legacyLevel, int expectedLevel, long cents) throws Exception {
        Objects.requireNonNull(serial);
        validate(cents);
        if (cents == 0 || expectedLevel < 1) throw new IllegalArgumentException("amount");
        if (drillLevel(serial, legacyLevel) != expectedLevel) return false;
        if (balance(payer) < cents) throw new IllegalArgumentException("insufficient");
        var updated = new HashMap<>(balances);
        updated.put(payer, balance(payer) - cents);
        var levels = new HashMap<>(drillLevels);
        levels.put(serial, Math.incrementExact(expectedLevel));
        save(updated, auctions, tutorialRewards, tutorialSections, discordRewards, levels);
        return true;
    }

    /** First login only: an existing account, including a zero balance, is never replaced. */
    public synchronized boolean initializeAccount(UUID id, boolean newPlayer, long initialCents) throws Exception {
        validate(initialCents);
        if (balances.containsKey(id)) return false;
        var updated = new HashMap<>(balances);
        updated.put(id, newPlayer ? initialCents : 0L);
        save(updated);
        return newPlayer;
    }
    public List<Map.Entry<UUID, Long>> top(int limit) {
        return balances.entrySet().stream().sorted(Map.Entry.<UUID, Long>comparingByValue().reversed()
                .thenComparing(e -> e.getKey().toString())).limit(limit).toList();
    }
    public synchronized void transfer(UUID from, UUID to, long cents) throws Exception {
        validate(cents);
        if (cents == 0) throw new IllegalArgumentException("amount");
        if (from.equals(to)) throw new IllegalArgumentException("self-pay");
        if (balance(from) < cents) throw new IllegalArgumentException("insufficient");
        if (balance(to) > MAX - cents) throw new IllegalArgumentException("limit");
        var next = new HashMap<>(balances);
        next.put(from, balance(from) - cents); next.put(to, balance(to) + cents);
        save(next);
    }
    public synchronized void adjust(UUID id, String operation, long cents) throws Exception {
        validate(cents);
        long next = switch (operation) {
            case "set" -> cents;
            case "give" -> Math.addExact(balance(id), cents);
            case "take" -> balance(id) - cents;
            default -> throw new IllegalArgumentException("usage");
        };
        if (next < 0) throw new IllegalArgumentException("insufficient");
        if (next > MAX) throw new IllegalArgumentException("limit");
        var updated = new HashMap<>(balances); updated.put(id, next); save(updated);
    }
    /** Shop credit and inventory claims share the same atomic snapshot and receipt namespace as auctions. */
    public synchronized void supply(UUID transaction, UUID owner, String item, long price, boolean buying) throws Exception {
        validate(price);
        if (price == 0 || auctions.accepted().contains(transaction)) throw new IllegalArgumentException("stale");
        long balance = balance(owner);
        if (buying && balance < price) throw new IllegalArgumentException("insufficient");
        if (!buying && balance > MAX - price) throw new IllegalArgumentException("limit");
        var updated = new HashMap<>(balances);
        updated.put(owner, buying ? balance - price : balance + price);
        var accepted = new HashSet<>(auctions.accepted()); accepted.add(transaction);
        var claims = new HashMap<>(auctions.claims());
        if (buying) {
            if (item == null || Base64.getDecoder().decode(item).length == 0) throw new IllegalArgumentException("amount");
            claims.put(transaction, new net.mandomc.gameplay.auction.AuctionBook.Claim(transaction, owner, item));
        }
        save(updated, new net.mandomc.gameplay.auction.AuctionBook(auctions.listings(), claims, accepted));
    }
    /** Every deposited stack is accepted in the same durable snapshot as the one total payout. */
    public synchronized void sellSupplies(UUID owner, Set<UUID> receipts, long price) throws Exception {
        validate(price);
        if(price==0 || receipts.isEmpty() || !Collections.disjoint(auctions.accepted(),receipts))throw new IllegalArgumentException("stale");
        if(balance(owner)>MAX-price)throw new IllegalArgumentException("limit");
        var updated=new HashMap<>(balances);updated.put(owner,balance(owner)+price);
        var accepted=new HashSet<>(auctions.accepted());accepted.addAll(receipts);
        save(updated,new net.mandomc.gameplay.auction.AuctionBook(auctions.listings(),auctions.claims(),accepted));
    }
    public synchronized void listAuction(net.mandomc.gameplay.auction.AuctionBook.Listing row, int limit, long now) throws Exception {
        validate(row.price());
        if (row.price() == 0 || row.expires() <= now) throw new IllegalArgumentException("amount");
        save(balances, auctions.expire(now).list(row, limit, now));
    }
    public synchronized void buyAuction(UUID buyer, UUID id, long price, long now) throws Exception {
        var row = auctions.listings().get(id);
        if (row == null || row.price() != price || row.expires() <= now) throw new IllegalArgumentException("stale");
        if (row.seller().equals(buyer)) throw new IllegalArgumentException("self-buy");
        if (balance(buyer) < price) throw new IllegalArgumentException("insufficient");
        if (balance(row.seller()) > MAX - price) throw new IllegalArgumentException("limit");
        var updated = new HashMap<>(balances); updated.put(buyer, balance(buyer) - price);
        updated.put(row.seller(), balance(row.seller()) + price);
        save(updated, auctions.move(id, buyer));
    }
    public synchronized void cancelAuction(UUID seller, UUID id) throws Exception {
        var row = auctions.listings().get(id);
        if (row == null || !row.seller().equals(seller)) throw new IllegalArgumentException("stale");
        save(balances, auctions.move(id, seller));
    }
    public synchronized void expireAuctions(long now) throws Exception {
        var next = auctions.expire(now); if (next != auctions) save(balances, next);
    }
    public synchronized void completeAuctionClaims(UUID owner, Set<UUID> ids) throws Exception {
        save(balances, auctions.complete(owner, ids));
    }
    public boolean tutorialRewarded(UUID owner) { return tutorialRewards.contains(owner); }
    /** Balance and link receipt commit together; repeated bridge deliveries cannot mint credits twice. */
    public synchronized boolean rewardDiscord(UUID owner, long cents) throws Exception {
        validate(cents);
        if (cents == 0 || discordRewards.contains(owner) || !balances.containsKey(owner)) return false;
        if (balance(owner) > MAX - cents) throw new IllegalArgumentException("limit");
        var updated = new HashMap<>(balances); updated.put(owner, balance(owner) + cents);
        var receipts = new HashSet<>(discordRewards); receipts.add(owner);
        save(updated, auctions, tutorialRewards, tutorialSections, Set.copyOf(receipts));
        return true;
    }
    public synchronized boolean rewardTutorial(UUID owner, long cents) throws Exception {
        validate(cents);
        if (tutorialRewards.contains(owner)) return false;
        if (balance(owner) > MAX - cents) throw new IllegalArgumentException("limit");
        var updated = new HashMap<>(balances); updated.put(owner, balance(owner) + cents);
        var receipts = new HashSet<>(tutorialRewards); receipts.add(owner);
        save(updated, auctions, Set.copyOf(receipts));
        return true;
    }
    public synchronized boolean rewardTutorialSection(UUID owner, String section, long cents) throws Exception {
        if (!Set.of("SURVIVAL", "CLANS", "COMBAT", "SHOPS", "VEHICLES", "SABER").contains(section)) throw new IllegalArgumentException("section");
        validate(cents);
        String receipt = owner + ":" + section;
        if (tutorialSections.contains(receipt)) return false;
        if (balance(owner) > MAX - cents) throw new IllegalArgumentException("limit");
        var updated = new HashMap<>(balances); updated.put(owner, balance(owner) + cents);
        var receipts = new HashSet<>(tutorialSections); receipts.add(receipt);
        save(updated, auctions, tutorialRewards, Set.copyOf(receipts));
        return true;
    }
    private void save(Map<UUID, Long> updated) throws Exception { save(updated, auctions); }
    private void save(Map<UUID, Long> updated, net.mandomc.gameplay.auction.AuctionBook market) throws Exception {
        save(updated, market, tutorialRewards);
    }
    private void save(Map<UUID, Long> updated, net.mandomc.gameplay.auction.AuctionBook market, Set<UUID> rewards) throws Exception {
        save(updated, market, rewards, tutorialSections);
    }
    private void save(Map<UUID, Long> updated, net.mandomc.gameplay.auction.AuctionBook market, Set<UUID> rewards, Set<String> sections) throws Exception {
        save(updated, market, rewards, sections, discordRewards);
    }
    private void save(Map<UUID, Long> updated, net.mandomc.gameplay.auction.AuctionBook market, Set<UUID> rewards, Set<String> sections, Set<UUID> linkedRewards) throws Exception {
        save(updated, market, rewards, sections, linkedRewards, drillLevels);
    }
    private void save(Map<UUID, Long> updated, net.mandomc.gameplay.auction.AuctionBook market, Set<UUID> rewards,
                      Set<String> sections, Set<UUID> linkedRewards, Map<UUID, Integer> levels) throws Exception {
        var yaml = new YamlConfiguration(); yaml.set("schema-version", 1); yaml.createSection("balances");
        levels.forEach((id, level) -> yaml.set("drill-upgrades." + id, level));
        yaml.set("discord-link-rewards", linkedRewards.stream().map(UUID::toString).sorted().toList());
        yaml.set("tutorial-section-rewards", sections.stream().sorted().toList());
        yaml.set("tutorial-rewards", rewards.stream().map(UUID::toString).sorted().toList());
        updated.forEach((id, cents) -> yaml.set("balances." + id, cents));
        market.write(yaml);
        net.mandomc.config.AtomicData.write(file, yaml.saveToString());
        balances = Map.copyOf(updated);
        auctions = market;
        tutorialRewards = rewards;
        tutorialSections = sections;
        discordRewards = linkedRewards;
        drillLevels = Map.copyOf(levels);
    }
}
