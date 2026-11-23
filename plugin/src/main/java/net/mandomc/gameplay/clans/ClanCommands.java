package net.mandomc.gameplay.clans;

import java.util.*;
import net.mandomc.gameplay.travel.TeleportService;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class ClanCommands implements CommandExecutor, TabCompleter, AutoCloseable {
    private static final long INVITE_MILLIS = 300_000;
    private record Invitation(UUID clan, long expires) {}
    private record AllianceRequest(UUID target, UUID leader, long expires) {}
    private final ClanService clans;
    private final JavaPlugin plugin;
    private final Map<UUID,Invitation> invites=new HashMap<>();
    private final Map<UUID,AllianceRequest> allianceRequests = new HashMap<>();
    private final CommandExecutor map;
    private final ClanMenu menu;
    public ClanCommands(JavaPlugin plugin,ClanService clans,TeleportService travel) {
        this.clans=clans;this.plugin=plugin;menu=new ClanMenu(plugin,clans,p->help(p));
        var command=Objects.requireNonNull(plugin.getCommand("c"));map=command.getExecutor();
        command.setExecutor(this);command.setTabCompleter(this);
    }
    @Override public boolean onCommand(CommandSender sender,Command cmd,String label,String[] args) {
        if(args.length==1&&args[0].equalsIgnoreCase("help")){help(sender);return true;}
        if(args.length==1&&args[0].equalsIgnoreCase("map"))return map.onCommand(sender,cmd,label,args);
        if(!(sender instanceof Player p)){sender.sendMessage(clans.message("players-only"));return true;}
        try {
            if(!clans.available())throw new IllegalArgumentException("failed");
            if(args.length==0){menu.open(p);return true;}
            String action=args[0].toLowerCase(Locale.ROOT);
            var state=clans.state(); var clan=clans.member(p);long now=System.currentTimeMillis();
            if(action.equals("create")) {
                length(args,2);var created=state.create(args[1],p.getUniqueId(),now);
                clans.saved(p,"created","clan",created.name);return true;
            }
            if(action.equals("join")) {
                length(args,2);var target=state.named(args[1]);if(target==null)throw new IllegalArgumentException("unknown-clan");
                var invite=invites.get(p.getUniqueId());
                if(invite==null||!invite.clan.equals(target.id)||invite.expires<now)throw new IllegalArgumentException("no-invite");
                state.join(target,p.getUniqueId(),clans.settings().members(),now);invites.remove(p.getUniqueId());
                clans.saved(p,"joined","clan",target.name);return true;
            }
            if(action.equals("info")) {
                if(args.length>2)throw new IllegalArgumentException("usage");
                var target=args.length==2?state.named(args[1]):clan;
                if(target==null)throw new IllegalArgumentException(args.length == 2 ? "unknown-clan" : "not-member");
                menu.open(p, target == clan ? null : target.id);
                return true;
            }
            if(clan==null)throw new IllegalArgumentException("not-member");
            if(action.equals("warpoints")) {
                length(args,2);var target=state.named(args[1]);if(target==null)throw new IllegalArgumentException("unknown-clan");
                p.sendMessage(clans.message("warpoints","clan",clan.name,"rival",target.name,"score",""+state.score(clan.id,target.id),
                        "raid",state.canRaid(clan.id,target.id,now,clans.settings().raidThreshold())?"Eligible":"Locked"));return true;
            }
            if(clan.abandonedAt!=0)throw new IllegalArgumentException("abandoned");
            if(action.equals("home")) {
                length(args,1);if(clans.home(clan)==null)throw new IllegalArgumentException("no-home");
                var loc = clans.home(clan);
                p.sendMessage("Clan home • " + loc.getWorld().getKey() + " • " + loc.getBlockX() + ", " + loc.getBlockY() + ", " + loc.getBlockZ());
                p.sendMessage("Choose Clan Home in your ship’s Hyperspace menu. Leaders can mark a nearby pad with /c setlanding.");
                return true;
            }
            if(action.equals("leave")) {
                length(args,1);if(clan.leader.equals(p.getUniqueId()))throw new IllegalArgumentException("leader-leave");
                clan.members.remove(p.getUniqueId());clan.roles.remove(p.getUniqueId());clans.saved(p,"left");return true;
            }
            var role=state.role(clan,p.getUniqueId());
            if(Set.of("invite","kick","claim","unclaim","unclaimall").contains(action)) {
                if(role==null||!role.manages())throw new IllegalArgumentException("not-manager");
            }else if(Set.of("leader","disband","sethome","setlanding","promote","demote","ally","unally").contains(action)) {
                if(role!=ClanRole.LEADER)throw new IllegalArgumentException("not-leader");
            }else throw new IllegalArgumentException("usage");
            switch(action) {
                case "invite" -> {
                    length(args,2);var target=Bukkit.getPlayerExact(args[1]);
                    if(target==null||!p.canSee(target))throw new IllegalArgumentException("unknown-player");
                    if(clans.member(target)!=null)throw new IllegalArgumentException("already-member");
                    state.checkRecruitment(clan, clans.settings().members());
                    invites.put(target.getUniqueId(),new Invitation(clan.id,now+INVITE_MILLIS));
                    target.sendMessage(clans.message("invitation","clan",clan.name));
                    p.sendMessage(clans.message("invited","player",target.getName(),"clan",clan.name));
                }
                case "ally", "unally" -> {
                    length(args, 2);
                    var target = state.named(args[1]);
                    if (target == null) throw new IllegalArgumentException("unknown-clan");
                    if (action.equals("ally")) ally(p, clan, target, now);
                    else {
                        if (!state.endAlliance(clan, target)) throw new IllegalArgumentException("not-allies");
                        allianceChanged(p, clan, target, "alliance-ended");
                    }
                }
                case "kick", "leader", "promote", "demote" -> {
                    length(args,2);
                    UUID target=clan.members.stream().filter(id->(args[1].equalsIgnoreCase(menu.playerName(id))||args[1].equalsIgnoreCase(id.toString())))
                            .findFirst().orElseThrow(()->new IllegalArgumentException("not-clanmate"));
                    if(target.equals(p.getUniqueId()))throw new IllegalArgumentException("not-clanmate");
                    if(action.equals("kick"))state.kick(clan,p.getUniqueId(),target);
                    else if(action.equals("leader"))state.transfer(clan,p.getUniqueId(),target);
                    else state.changeRole(clan,p.getUniqueId(),target,action.equals("promote"));
                    clans.saved(p,action.equals("kick")?"kicked":action.equals("leader")?"leader":"role-changed",
                            "player",args[1],"role",action.equals("kick")?"Removed":state.role(clan,target).label());
                }
                case "claim" -> {
                    length(args,1);var chunk=LandRestoration.chunk(p.getLocation());
                    // Validate without allocating or refreshing a terrain snapshot.
                    state.claim(clan,chunk,clans.settings().chunks(),clans::wilderness);state.claims.remove(chunk);
                    if(!clans.land().supported(chunk)||!clans.land().ready(chunk))throw new IllegalArgumentException("unprepared");
                    state.claim(clan,chunk,clans.settings().chunks(),clans::wilderness);
                    clans.saved(p,"claimed","clan",clan.name);
                }
                case "unclaim" -> {
                    length(args,1);var chunk=LandRestoration.chunk(p.getLocation());
                    state.checkUnclaim(clan,chunk);
                    clans.land().release(chunk,false);state.unclaim(clan,chunk);
                    if(clan.home!=null&&chunk.equals(new ClanState.Chunk(clan.home.world(),((int)Math.floor(clan.home.x()))>>4,
                            ((int)Math.floor(clan.home.z()))>>4)))clan.home=null;
                    clans.saved(p,"unclaimed");
                }
                case "unclaimall" -> {
                    length(args,1);
                    var owned=state.claims.entrySet().stream().filter(entry->entry.getValue().equals(clan.id))
                            .map(Map.Entry::getKey).toList();
                    for(var chunk:owned)if(!clans.land().hasBaseline(chunk))throw new IllegalArgumentException("failed");
                    for(var chunk:owned){clans.land().release(chunk,false);state.claims.remove(chunk);}
                    clan.home=null;clan.landing=null;clans.saved(p,"unclaimed-all");
                }
                case "setlanding" -> {
                    length(args,1);
                    var home=clans.home(clan); var l=p.getLocation();
                    if (home==null || l.getWorld()!=home.getWorld() || l.distanceSquared(home)>64*64 || clans.owner(l)!=clan)
                        throw new IllegalArgumentException("no-home");
                    l.setX(l.getBlockX()+.5); l.setZ(l.getBlockZ()+.5); l.setYaw(Math.round(l.getYaw()/90)*90);
                    if (!((net.mandomc.bootstrap.MandoPlugin)plugin).vehicles().navigation().portWorld(l.getWorld())
                            || !net.mandomc.gameplay.vehicles.Hyperspace.clear(l)) {
                        p.sendMessage("Choose open, level ground with a clear approach behind you."); return true;
                    }
                    clan.landing=new ClanState.Home(l.getWorld().getKey().toString(),l.getX(),l.getY(),l.getZ(),l.getYaw(),0);
                    clans.saved(p,"landing-set");
                }
                case "sethome" -> {
                    length(args,1);if(clans.owner(p.getLocation())!=clan)throw new IllegalArgumentException("not-owner");
                    var l=p.getLocation();var old=clan.home;
                    clan.home=new ClanState.Home(p.getWorld().getKey().toString(),l.getX(),l.getY(),l.getZ(),l.getYaw(),l.getPitch());
                    if(clans.home(clan)==null){clan.home=old;throw new IllegalArgumentException("no-home");}
                    clan.landing=null;clans.saved(p,"home-set");
                }
                case "disband" -> {
                    length(args,1);
                    for(var e:List.copyOf(state.claims.entrySet()))if(e.getValue().equals(clan.id))clans.land().release(e.getKey(),false);
                    state.remove(clan);allianceRequests.remove(clan.id);clans.saved(p,"disbanded","clan",clan.name);
                }
                default -> throw new IllegalArgumentException("usage");
            }
        }catch(IllegalArgumentException error){p.sendMessage(clans.message(error.getMessage()));}
        return true;
    }
    private void ally(Player player, ClanState.Clan own, ClanState.Clan target, long now) {
        var state = clans.state();
        state.checkAlliance(own, target, now);
        allianceRequests.values().removeIf(request -> request.expires() <= now);
        var reciprocal = allianceRequests.get(target.id);
        if (reciprocal != null && reciprocal.target().equals(own.id) && reciprocal.leader().equals(target.leader)) {
            state.formAlliance(own, target, now);
            allianceRequests.remove(own.id);
            allianceRequests.remove(target.id);
            allianceChanged(player, own, target, "alliance-formed");
            return;
        }
        allianceRequests.put(own.id, new AllianceRequest(target.id, own.leader, now + INVITE_MILLIS));
        player.sendMessage(clans.message("alliance-requested", "clan", target.name));
        var leader = Bukkit.getPlayer(target.leader);
        if (leader != null) leader.sendMessage(clans.message("alliance-request", "clan", own.name));
    }

    private void allianceChanged(Player player, ClanState.Clan own, ClanState.Clan target, String message) {
        clans.save().whenComplete((ignored, error) -> {
            var plugin = JavaPlugin.getProvidingPlugin(ClanCommands.class);
            if (!plugin.isEnabled()) return;
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (error != null) {
                    player.sendMessage(clans.message("failed"));
                    return;
                }
                for (var member : own.members) {
                    var online = Bukkit.getPlayer(member);
                    if (online != null) online.sendMessage(clans.message(message, "clan", target.name));
                }
                for (var member : target.members) {
                    var online = Bukkit.getPlayer(member);
                    if (online != null) online.sendMessage(clans.message(message, "clan", own.name));
                }
            });
        });
    }

    private void help(CommandSender sender){clans.help().forEach(sender::sendMessage);}
    @Override public void close(){menu.close();}
    private static void length(String[] args,int count){if(args.length!=count)throw new IllegalArgumentException("usage");}
    @Override public List<String> onTabComplete(CommandSender sender,Command cmd,String label,String[] args) {
        List<String> choices=args.length==1?List.of("help","map","create","invite","join","leave","kick","leader","promote","demote","disband",
                "claim","unclaim","unclaimall","sethome","setlanding","home","info","warpoints","ally","unally"):args.length==2?
                Set.of("join","info","warpoints","ally","unally").contains(args[0].toLowerCase(Locale.ROOT))?
                        clans.state().clans.values().stream().map(c->c.name).toList():
                        Bukkit.getOnlinePlayers().stream().filter(p->!(sender instanceof Player viewer)||viewer.canSee(p)).map(Player::getName).toList():List.of();
        return choices.stream().filter(s->s.toLowerCase(Locale.ROOT).startsWith(args[args.length-1].toLowerCase(Locale.ROOT))).toList();
    }
}
