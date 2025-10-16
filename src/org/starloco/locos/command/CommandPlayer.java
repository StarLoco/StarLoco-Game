package org.starloco.locos.command;

import org.starloco.locos.auction.AuctionManager;
import org.starloco.locos.area.SubArea;
import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.area.map.MapPathfinder;
import org.starloco.locos.area.map.ScriptMapData;
import org.starloco.locos.bot.BotManager;
import org.starloco.locos.bot.BotManager.FollowerSummonResult;
import org.starloco.locos.bot.BotManager.FollowerSummonStatus;
import org.starloco.locos.bot.SummonedFollowerEntry;
import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.client.other.Party;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.event.EventManager;
import org.starloco.locos.game.action.ExchangeAction;
import org.starloco.locos.game.world.World;
import org.starloco.locos.game.world.ZoneXpBonusManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.FollowerData;
import org.starloco.locos.database.data.login.AccountData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.kernel.Config;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.kernel.Logging;
import org.starloco.locos.object.GameObject;
import org.starloco.locos.util.TimerWaiter;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

public class CommandPlayer {

    private static final int MAX_PARTY_MEMBERS = 8;
    private static final int MAX_STORED_FOLLOWERS = 7;
    private static final short ASTRUB_MAP_ID = 7411;
    private static final int ASTRUB_CELL_ID = 311;
    private static final long ASTRUB_COMMAND_COOLDOWN_MS = TimeUnit.HOURS.toMillis(1);
    public final static String canal = "Général";
    static boolean canalMute = false;

    public static boolean analyse(Player player, String msg) {
        msg = msg.replace("|", "");
        if (msg.charAt(0) == '.') {
            if(command(msg, "help")) {
                return commandHelp(player, msg);
            } else if (command(msg, "all") && msg.length() > 5) {
                return commandAll(player, msg);
            } else if (command(msg, "noall")) {
                return commandNoAll(player, msg);
            } else if (command(msg, "staff") || command(msg, "admin")) {
                return commandStaff(player, msg);
            } else if (command(msg, "deblo")) {
                return commandDeblo(player, msg);
            } else if (command(msg, "infos")) {
                return commandInfos(player, msg);
            } else if (command(msg, "zonebonus") || command(msg, "bonuszone") || command(msg, "xbonus")) {
                return commandZoneBonus(player);
            }else if (command(msg, "master") || command(msg, "maitre") || command(msg, "maître") || command(msg, "maestro")) {
                return commandMaster(player, msg);
            } else if (command(msg, "followers")) {
                return commandFollowers(player);
            } else if (command(msg, "followeradd")) {
                return commandFollowerAdd(player, msg);
            } else if (command(msg, "followerdel")) {
                return commandFollowerDel(player, msg);
            } else if (command(msg, "followerlist")) {
                return commandFollowerList(player);
            } else if (command(msg, "follower")) {
                return commandFollower(player, msg);
            } else if (command(msg, "window")) {
                return commandWindow(player);
            } else if (command(msg, "followmap")) {
                return commandFollowMap(player);
            } else if (command(msg, "moveto")) {
                return commandMoveTo(player, msg);
            } else if (command(msg, "pass")) {
                return commandPass(player, msg);
            } else  if (command(msg, "interval")) {
                return commandInterval(player, msg);
            } else if (command(msg, "ipkamas")) {
                return commandIpKamas(player);
            } else if (command(msg, "ipdrop")) {
                return commandIpDrop(player);
            } else if(command(msg, "start") || command(msg, "astrub")) {
                return commandAstrub(player, msg);
            } else if(command(msg, "walkfast")) {
                player.walkFast = !player.walkFast;
                return true;
            } else  if(command(msg, "vip")) {
                player.sendMessage(player.getLang().trans("command.commandplayer.vip"));
                return true;
            } else if(command(msg, "savepos")) {
                return commandStart(player, msg);
            } else  if (command(msg, "transfert")) {
                return commandTransfert(player, msg);
            }else if (command(msg, "banque")) {
                if (player.isInPrison() || player.getFight() != null || player.getExchangeAction() != null)
                    return true;
                player.openBank();
                return true;
            }else if (command(msg, "groupe")) {
                return commandGroup(player);
            } else if(command(msg, "event")) {
                return player.cantTP() || EventManager.getInstance().subscribe(player) == 1;
            } else if(Config.modeTileman && command(msg, "unlock")) {
                return commandUnlock(player, msg);
            } else if(Config.modeTileman && command(msg, "idunlock")) {
                return commandIdUnlock(player, msg);
            } else if(Config.modeTileman && command(msg, "tilehint")) {
                return commandTilemanHint(player);
            } else if(Config.modeTileman && command(msg, "tileman")) {
                return commandTileman(player, msg);
            } else if(Config.modeTileman && command(msg, "autounlock")) {
                return commandAutoUnlock(player, msg);
            } else if(command(msg, "auction")) {
                if(player.cantTP() || player.isDead() != 0 || player.isGhost() || player.isAway() || player.getFight() != null)
                    return true;
                AuctionManager.getInstance().onPlayerCommand(player, msg.split(" "));
                return true;
            } else {
                player.sendMessage(player.getLang().trans("command.commandplayer.default"));
                return true;
            }
        }
        return false;
    }

    private static boolean commandPass(Player player, String msg) {
        if(player.getParty() != null && player.getParty().getMaster() != null) {
            Party.MasterOption option = player.getParty().getOptionByPlayer(player);
            if(option != null) {
                option.togglePass();
                player.sendMessage(player.getLang().trans("command.commandplayer.pass"));
                return true;
            }
        } else {
            player.sendMessage(player.getLang().trans("command.commandplayer.pass.error"));
        }
        return false;
    }

    private static boolean commandInterval(Player player, String msg) {
        if(player.getParty() != null && player.getParty().getMaster() != null) {
            Party.MasterOption option = player.getParty().getOptionByPlayer(player);
            if(option != null) {
                try {
                    byte second = Byte.parseByte(msg.split(" ")[1]);
                    for(Party.MasterOption opt : player.getParty().getOptions()) {
                        if (opt != null && opt.getSecond() == second) {
                            player.sendMessage(player.getLang().trans("command.commandplayer.interval.error"));
                            return true;
                        }
                    }

                    option.setSecond(second);
                } catch(Exception ignored) {
                    player.sendMessage(player.getLang().trans("command.commandplayer.interval.error"));
                }

                if(option.getSecond() < 1) option.setSecond((byte)1);
                else if(option.getSecond() > 29) option.setSecond((byte)29);

                player.sendMessage(player.getLang().trans("command.commandplayer.interval"));
                return true;
            }
        } else {
            player.sendMessage(player.getLang().trans("command.commandplayer.interval.master"));
        }
        return false;
    }

    private static boolean commandIpDrop(Player player) {
        if (!isPartyMaster(player)) {
            player.sendMessage(player.getLang().trans("command.commandplayer.ip.master"));
            return true;
        }

        if (player.getAccount() == null || !player.getAccount().isSubscribe()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.ip.subscription"));
            return true;
        }

        if (player.isIpDrop()) {
            player.setIpDrop(false);
            player.sendMessage(player.getLang().trans("command.commandplayer.ipdrop.disabled"));
        } else {
            player.setIpDrop(true);
            player.sendMessage(player.getLang().trans("command.commandplayer.ipdrop.enabled"));
            World.world.getOnlinePlayers().stream()
                    .filter(other -> other.getId() != player.getId())
                    .filter(Player::isIpDrop)
                    .filter(other -> other.sharesConnectionWith(player))
                    .forEach(other -> {
                        other.setIpDrop(false);
                        other.sendMessage(other.getLang().trans("command.commandplayer.ipdrop.disabled.other"));
                    });
        }

        return true;
    }

    private static boolean commandIpKamas(Player player) {
        if (!isPartyMaster(player)) {
            player.sendMessage(player.getLang().trans("command.commandplayer.ip.master"));
            return true;
        }

        if (player.getAccount() == null || !player.getAccount().isSubscribe()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.ip.subscription"));
            return true;
        }

        if (player.isIpKamas()) {
            player.setIpKamas(false);
            player.sendMessage(player.getLang().trans("command.commandplayer.ipkamas.disabled"));
        } else {
            player.setIpKamas(true);
            player.sendMessage(player.getLang().trans("command.commandplayer.ipkamas.enabled"));
            World.world.getOnlinePlayers().stream()
                    .filter(other -> other.getId() != player.getId())
                    .filter(Player::isIpKamas)
                    .filter(other -> other.sharesConnectionWith(player))
                    .forEach(other -> {
                        other.setIpKamas(false);
                        other.sendMessage(other.getLang().trans("command.commandplayer.ipkamas.disabled.other"));
                    });
        }

        return true;
    }

    private static boolean isPartyMaster(Player player) {
        return player.getParty() != null && player.getParty().getMaster() != null
                && player.getParty().getMaster().getId() == player.getId();
    }

    private static List<Integer> bannedItemJob = Arrays.asList(491, 493, 494, 495, 496);

    private static boolean commandTransfert(Player player, String msg) {
        if (player.isInPrison() || player.getFight() != null)
            return true;

        if(commandTransfertWithMaster(player, msg)) {
            return true;
        }

        if(player.getExchangeAction() == null || player.getExchangeAction().getType() != ExchangeAction.IN_BANK) {
            player.sendMessage(player.getLang().trans("command.commandplayer.transfer.noinbank"));
            return true;
        }
        String[] info = msg.split(" ");
        int map = player.getCurMap().getId();
        SocketManager.GAME_SEND_EV_PACKET(player.getGameClient());
        player.sendTypeMessage(player.getLang().trans("command.commandplayer.transfer.bank.title"),
                player.getLang().trans("command.commandplayer.transfer.waitting"));
        int count = 0;

        boolean bank = info.length >= 2 && info[1].equalsIgnoreCase("bank");

        for (GameObject object : new ArrayList<>(bank ? player.getAccount().getBank() : player.getItems().values())) {
            if(info.length == 2) {
                if (object == null || object.getTemplate() == null || !object.getTemplate().getStrTemplate().isEmpty())
                    continue;
                if (object.getTemplate().isAnEquipment(true, null))
                    continue;
                switch (object.getTemplate().getType()) {
                    case Constant.ITEM_TYPE_OBJET_VIVANT:
                    case Constant.ITEM_TYPE_PRISME:
                    case Constant.ITEM_TYPE_FILET_CAPTURE:
                    case Constant.ITEM_TYPE_CERTIF_MONTURE:
                    case Constant.ITEM_TYPE_OBJET_UTILISABLE:
                    case Constant.ITEM_TYPE_OBJET_ELEVAGE:
                    case Constant.ITEM_TYPE_CADEAUX:
                    case Constant.ITEM_TYPE_PARCHO_RECHERCHE:
                    case Constant.ITEM_TYPE_PIERRE_AME:
                    case Constant.ITEM_TYPE_BOUCLIER:
                    case Constant.ITEM_TYPE_SAC_DOS:
                    case Constant.ITEM_TYPE_OBJET_MISSION:
                    case Constant.ITEM_TYPE_BOISSON:
                    case Constant.ITEM_TYPE_CERTIFICAT_CHANIL:
                    case Constant.ITEM_TYPE_FEE_ARTIFICE:
                    case Constant.ITEM_TYPE_MAITRISE:
                    case Constant.ITEM_TYPE_POTION_SORT:
                    case Constant.ITEM_TYPE_POTION_METIER:
                    case Constant.ITEM_TYPE_POTION_OUBLIE:
                    case Constant.ITEM_TYPE_BONBON:
                    case Constant.ITEM_TYPE_PERSO_SUIVEUR:
                    case Constant.ITEM_TYPE_RP_BUFF:
                    case Constant.ITEM_TYPE_MALEDICTION:
                    case Constant.ITEM_TYPE_BENEDICTION:
                    case Constant.ITEM_TYPE_TRANSFORM:
                    case Constant.ITEM_TYPE_DOCUMENT:
                    case Constant.ITEM_TYPE_QUETES:
                        continue;
                }
            }
            if(object.getPosition() != -1)
                continue;
            switch (object.getTemplate().getType()) {
                case Constant.ITEM_TYPE_BONBON:
                case Constant.ITEM_TYPE_PERSO_SUIVEUR:
                case Constant.ITEM_TYPE_RP_BUFF:
                case Constant.ITEM_TYPE_MALEDICTION:
                case Constant.ITEM_TYPE_BENEDICTION:
                case Constant.ITEM_TYPE_TRANSFORM:
                case Constant.ITEM_TYPE_DOCUMENT:
                case Constant.ITEM_TYPE_QUETES:
                    continue;
            }
            if (bannedItemJob.contains(object.getTemplate().getId()))
                continue;
            count++;
            if(!bank) {
                player.addInBank(object.getGuid(), object.getQuantity(), false);
            } else {
                player.removeFromBank(object.getGuid(), object.getQuantity());
            }
        }

        player.sendTypeMessage(player.getLang().trans("command.commandplayer.transfer.bank.title"),
                player.getLang().trans("command.commandplayer.transfer.good", count));
        player.setExchangeAction(null);
        if(player.getCurMap().getId() == map)
            player.openBank();
        return true;
    }

    private static boolean commandTransfertWithMaster(Player player, String msg) {
        String[] info = msg.split(" ");
        if(info.length == 1 && player.getParty() != null && player.getParty().getMaster() != null && player.getParty().getMaster().getId() == player.getId()) {
            final List<GameObject> objects = new ArrayList<>();
            player.getParty().getPlayers().stream()
                    .filter(follower -> follower.getFight() == null && follower.getGameClient() != null && player.getParty().isWithTheMaster(follower, false, false))
                    .forEach(follower -> {
                        follower.getGameClient().clearAllPanels(null);
                        for(GameObject object : new ArrayList<>(follower.getItems().values())) {
                            if(object != null) {
                                if (object.getPosition() != -1 || object.getTemplate().isAnEquipment(true, null))
                                    continue;
                                switch (object.getTemplate().getType()) {
                                    case Constant.ITEM_TYPE_OBJET_VIVANT: case Constant.ITEM_TYPE_PRISME:
                                    case Constant.ITEM_TYPE_FILET_CAPTURE: case Constant.ITEM_TYPE_CERTIF_MONTURE:
                                    case Constant.ITEM_TYPE_OBJET_UTILISABLE: case Constant.ITEM_TYPE_OBJET_ELEVAGE:
                                    case Constant.ITEM_TYPE_CADEAUX: case Constant.ITEM_TYPE_PARCHO_RECHERCHE: case Constant.ITEM_TYPE_PIERRE_AME:
                                    case Constant.ITEM_TYPE_BOUCLIER: case Constant.ITEM_TYPE_SAC_DOS: case Constant.ITEM_TYPE_OBJET_MISSION:
                                    case Constant.ITEM_TYPE_BOISSON: case Constant.ITEM_TYPE_CERTIFICAT_CHANIL: case Constant.ITEM_TYPE_FEE_ARTIFICE:
                                    case Constant.ITEM_TYPE_MAITRISE: case Constant.ITEM_TYPE_POTION_SORT:
                                    case Constant.ITEM_TYPE_POTION_METIER: case Constant.ITEM_TYPE_POTION_OUBLIE:
                                    case Constant.ITEM_TYPE_BONBON: case Constant.ITEM_TYPE_PERSO_SUIVEUR:
                                    case Constant.ITEM_TYPE_RP_BUFF: case Constant.ITEM_TYPE_MALEDICTION:
                                    case Constant.ITEM_TYPE_BENEDICTION: case Constant.ITEM_TYPE_TRANSFORM:
                                    case Constant.ITEM_TYPE_DOCUMENT: case Constant.ITEM_TYPE_QUETES:
                                    case Constant.ITEM_TYPE_OUTIL:
                                        continue;
                                }
                                follower.removeItem(object.getGuid(), object.getQuantity(), true, false);
                                objects.add(object);
                            }
                        }
                    });
            TimerWaiter.addNext(() -> {
                for(GameObject object : objects) {
                    if(!player.addItem(object, true, false))
                        World.world.removeGameObject(object.getGuid());
                }
                player.sendTypeMessage(player.getLang().trans("command.commandplayer.transfer.master.title"),
                        player.getLang().trans("command.commandplayer.transfer.master.success",
                                String.valueOf(objects.size())));
            }, 1000);
            return true;
        }
        return false;
    }

    private static boolean commandStart(Player player, String msg) {
        int mapId = player.getCurMap().getId();
        if (player.isInPrison() || player.cantTP() || player.getFight() != null)
            return true;
        player.warpToSavePos();

        final Party party = player.getParty();
        if(party != null && party.getMaster() != null && party.getMaster().getName().equals(player.getName())) {
            for (Player slave : player.getParty().getPlayers()) {
                if (slave.getCurMap().getId() == mapId) {
                    if (!player.isInPrison())
                        if (!player.cantTP())
                            if (player.getFight() == null)
                                slave.warpToSavePos();
                }
            }
            if (player.getCurMap() != null) {
                party.updateLastMasterMapId(player.getCurMap().getId());
            }
        }
        return true;
    }

    private static boolean commandAstrub(Player player, String msg) {
        int mapId = player.getCurMap().getId();
        if (player.isInPrison() || player.cantTP() || player.getFight() != null || Config.gameServerId == 22)
            return true;
        long now = System.currentTimeMillis();
        long remaining = player.getLastAstrubCommand() + ASTRUB_COMMAND_COOLDOWN_MS - now;
        if (remaining > 0) {
            long minutes = TimeUnit.MILLISECONDS.toMinutes(remaining);
            long seconds = TimeUnit.MILLISECONDS.toSeconds(remaining) - TimeUnit.MINUTES.toSeconds(minutes);
            player.sendMessage(player.getLang().trans("command.commandplayer.astrub.cooldown",
                    String.valueOf(minutes),
                    String.valueOf(seconds)));
            return true;
        }
        player.teleport(ASTRUB_MAP_ID, ASTRUB_CELL_ID);
        player.setLastAstrubCommand(now);

        final Party party = player.getParty();
        if(party != null && party.getMaster() != null && party.getMaster().getName().equals(player.getName())) {
            player.getParty().getPlayers().stream().filter(p -> party.isWithTheMaster(p, false, true)).forEach(slave -> {
                if (slave.getCurMap().getId() == mapId) {
                    if (!player.isInPrison() && !player.cantTP())
                        if (player.getFight() == null)
                            slave.teleport(ASTRUB_MAP_ID, ASTRUB_CELL_ID);
                }
            });
            if (player.getCurMap() != null) {
                party.updateLastMasterMapId(player.getCurMap().getId());
            }
        }
        return true;
    }

    private static boolean commandMaster(Player player, String msg) {
        Logging.getInstance().write("CommandMaster", "Player " + player.getName() + " invoked command: '" + msg + "'");
        String[] split = msg.split(" ");

        if(split.length == 2) {
            String name = split[1];
            Logging.getInstance().write("CommandMaster", "Shortcut form detected. Target candidate name='" + name + "'");
            final Player target = World.world.getPlayerByName(name);

            if(target != null && target != player) {
                Logging.getInstance().write("CommandMaster", "Target player found: '" + target.getName() + "'. Checking party alignment");
                if(target.getParty() == player.getParty()) {
                    final Party party = target.getParty();
                    Logging.getInstance().write("CommandMaster", "Target is in the same party. Updating chief and master to '" + target.getName() + "'");
                    party.setChief(target);
                    party.setMaster(target);

                    for(Player member : party.getPlayers()) {
                        Logging.getInstance().write("CommandMaster", "Notifying party member '" + member.getName() + "' of master change to '" + target.getName() + "'");
                        member.send("PL" + target.getId());
                    }
                } else {
                    player.sendMessage(player.getLang().trans("command.commandplayer.master.nogroup.name", name));
                    Logging.getInstance().write("CommandMaster", "Target '" + target.getName() + "' is not in the same party as '" + player.getName() + "'");
                }
            } else if(target == player) {
                Logging.getInstance().write("CommandMaster", "Player attempted to set themselves as target via shortcut form; ignoring to avoid redundant change");
            } else {
                Logging.getInstance().write("CommandMaster", "No online player found with name '" + name + "'");
            }
            return true;
        } else {
            if (player.cantTP()) {
                Logging.getInstance().write("CommandMaster", "Player '" + player.getName() + "' cannot use master command due to cantTP restriction");
                return true;
            }

            if (!ensurePartyForMaster(player)) {
                Logging.getInstance().write("CommandMaster", "Player '" + player.getName() + "' could not auto-create a party for master mode");
                return true;
            }

            final Party party = player.getParty();

            if (party == null) {
                player.sendMessage(player.getLang().trans("command.commandplayer.master.nogroup"));
                Logging.getInstance().write("CommandMaster", "Player '" + player.getName() + "' tried to use master command without being in a party");
                return true;
            }

            final List<Player> players = player.getParty().getPlayers();

            if (!party.getChief().getName().equals(player.getName())) {
                player.sendMessage(player.getLang().trans("command.commandplayer.master.noking"));
                Logging.getInstance().write("CommandMaster", "Player '" + player.getName() + "' is not the party chief. Current chief is '" + party.getChief().getName() + "'");
                return true;
            }

            if (msg.length() <= 8 && party.getMaster() != null) {
                player.sendMessage(player.getLang().trans("command.commandplayer.master.disabled"));
                Logging.getInstance().write("CommandMaster", "Master mode disabled by chief '" + player.getName() + "'. Previous master was '" + party.getMaster().getName() + "'");
                players.stream().filter(follower -> follower != party.getMaster())
                        .forEach(follower -> SocketManager.GAME_SEND_MESSAGE(follower, follower.getLang().trans("command.commandplayer.master.nofollow", party.getMaster().getName())));
                party.setMaster(null);
                Logging.getInstance().write("CommandMaster", "Party master cleared for party led by '" + player.getName() + "'");
                return true;
            }

            Player target = player;

            if (msg.length() > 8) {
                String name = msg.substring(8, msg.length() - 1);
                Logging.getInstance().write("CommandMaster", "Parsed target substring from message: '" + name + "' (raw message length=" + msg.length() + ")");
                target = World.world.getPlayerByName(name);
                Logging.getInstance().write("CommandMaster", "Lookup result for parsed name '" + name + "' => " + (target == null ? "null" : "found player '" + target.getName() + "'"));
            }

            if (target == null) {
                player.sendMessage(player.getLang().trans("command.commandplayer.master.noavailable"));
                Logging.getInstance().write("CommandMaster", "Master command aborted: unable to resolve target from message '" + msg + "'");
                return true;
            }
            if (target.getParty() == null || !target.getParty().getPlayers().contains(player)) {
                player.sendMessage(player.getLang().trans("command.commandplayer.master.nogroup.atuser"));
                Logging.getInstance().write("CommandMaster", "Target '" + target.getName() + "' is not in the same party as chief '" + player.getName() + "'");
                return true;
            }

            party.setMaster(target);
            Logging.getInstance().write("CommandMaster", "Party master set to '" + target.getName() + "' by chief '" + player.getName() + "'");

            final String message = player.getLang().trans("command.commandplayer.master.follow", target.getName());
            for (Player follower : players)
                if (follower != target) {
                    Logging.getInstance().write("CommandMaster", "Notifying follower '" + follower.getName() + "' to follow '" + target.getName() + "'");
                    SocketManager.GAME_SEND_MESSAGE(follower, message);
                }

            party.moveAllPlayersToMaster(null, false);
            Logging.getInstance().write("CommandMaster", "Triggered moveAllPlayersToMaster for party led by '" + player.getName() + "'");
            SocketManager.GAME_SEND_MESSAGE(target, target.getLang().trans("command.commandplayer.master.master"));
            Logging.getInstance().write("CommandMaster", "Target '" + target.getName() + "' notified of master status");
            return true;
        }
    }

    private static boolean commandFollowers(Player player) {
        if (player.getCurMap() == null || player.getCurCell() == null || player.getAccount() == null
                || player.getGameClient() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.invalidstate"));
            return true;
        }

        if (player.getFight() != null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.busy"));
            return true;
        }

        Party existingParty = player.getParty();
        if (existingParty != null && hasOtherPartyMembers(existingParty, player)) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.inparty"));
            return true;
        }

        FollowerData data = getFollowerData();
        if (data == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.storageerror"));
            return true;
        }

        List<SummonedFollowerEntry> storedFollowers = data.loadByMasterId(player.getId());
        if (storedFollowers.isEmpty()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.none"));
            return true;
        }

        int successCount = 0;
        for (SummonedFollowerEntry entry : storedFollowers) {
            Party currentParty = player.getParty();
            if (isFollowerAlreadyInParty(currentParty, entry)) {
                player.sendMessage(player.getLang().trans("command.commandplayer.followers.alreadyingroup", entry.characterName()));
                continue;
            }

            if (getPartySize(player) >= MAX_PARTY_MEMBERS) {
                player.sendMessage(player.getLang().trans("command.commandplayer.followers.partyfull"));
                break;
            }

            if (summonFollowerForPlayer(player, entry.accountName(), entry.characterName(), true)) {
                successCount++;
            }
        }

        player.sendMessage(player.getLang().trans("command.commandplayer.followers.summon.summary",
                successCount, storedFollowers.size()));

        ensureOneWindowEnabled(player);
        return true;
    }

    private static boolean commandFollowerAdd(Player player, String msg) {
        String[] parts = msg.split(" ", 4);
        if (parts.length < 4) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followeradd.usage"));
            return true;
        }

        String rawAccountName = parts[1].trim();
        String password = parts[2].trim();
        String rawCharacterName = parts[3].trim();

        if (rawAccountName.isEmpty() || password.isEmpty() || rawCharacterName.isEmpty()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followeradd.usage"));
            return true;
        }

        FollowerData data = getFollowerData();
        if (data == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.storageerror"));
            return true;
        }

        List<SummonedFollowerEntry> existing = data.loadByMasterId(player.getId());
        if (existing.size() >= MAX_STORED_FOLLOWERS) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followeradd.limit", MAX_STORED_FOLLOWERS));
            return true;
        }

        Account account = findAccountByName(rawAccountName);
        if (account == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.account", rawAccountName));
            return true;
        }

        DatabaseManager.get(PlayerData.class).loadByAccountId(account.getId());
        Player follower = account.getPlayers().values().stream()
                .filter(p -> p.getName().equalsIgnoreCase(rawCharacterName))
                .findFirst()
                .orElse(null);

        if (follower == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followeradd.invalid"));
            return true;
        }

        String normalizedAccount = account.getName();
        boolean alreadyStored = existing.stream()
                .anyMatch(entry -> entry.accountName().equalsIgnoreCase(normalizedAccount));
        if (alreadyStored) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followeradd.exists", normalizedAccount));
            return true;
        }

        SummonedFollowerEntry entry = new SummonedFollowerEntry(0, player.getId(),
                normalizedAccount, password, follower.getName());
        if (data.insert(entry)) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followeradd.success",
                    follower.getName(), normalizedAccount));
        } else {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.storageerror"));
        }
        return true;
    }

    private static boolean commandFollowerDel(Player player, String msg) {
        String[] parts = msg.split(" ", 2);
        if (parts.length < 2) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followerdel.usage"));
            return true;
        }

        String normalizedAccount = parts[1].trim().toLowerCase();
        if (normalizedAccount.isEmpty()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followerdel.usage"));
            return true;
        }

        FollowerData data = getFollowerData();
        if (data == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.storageerror"));
            return true;
        }

        SummonedFollowerEntry entry = data.loadByMasterAndAccount(player.getId(), normalizedAccount);
        if (entry == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followerdel.missing", normalizedAccount));
            return true;
        }

        if (data.deleteById(entry.id())) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followerdel.success", entry.accountName()));
        } else {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.storageerror"));
        }
        return true;
    }

    private static boolean commandFollowerList(Player player) {
        FollowerData data = getFollowerData();
        if (data == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followers.storageerror"));
            return true;
        }

        List<SummonedFollowerEntry> entries = data.loadByMasterId(player.getId());
        if (entries.isEmpty()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followerlist.empty", MAX_STORED_FOLLOWERS));
            return true;
        }

        StringBuilder builder = new StringBuilder(player.getLang().trans(
                "command.commandplayer.followerlist.header", entries.size(), MAX_STORED_FOLLOWERS));
        for (SummonedFollowerEntry entry : entries) {
            builder.append("\n").append(player.getLang().trans(
                    "command.commandplayer.followerlist.entry", entry.characterName(), entry.accountName()));
        }
        player.sendMessage(builder.toString());
        return true;
    }

    private static boolean commandFollower(Player player, String msg) {
        String[] parts = msg.split(" ");
        if (parts.length < 3) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.usage"));
            return true;
        }

        if (player.getCurMap() == null || player.getCurCell() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.invalidstate"));
            return true;
        }

        if (player.getFight() != null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.busy"));
            return true;
        }

        summonFollowerForPlayer(player, parts[1], parts[2], true);
        return true;
    }

    private static boolean summonFollowerForPlayer(Player player, String accountName, String characterName,
                                                   boolean notifyOnSuccess) {
        FollowerSummonResult result = BotManager.summonFollower(accountName, characterName, player);
        if (result == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.character", characterName, accountName));
            return false;
        }

        switch (result.getStatus()) {
            case ACCOUNT_NOT_FOUND:
                player.sendMessage(player.getLang().trans("command.commandplayer.follower.account", accountName));
                return false;
            case CHARACTER_NOT_FOUND:
                player.sendMessage(player.getLang().trans("command.commandplayer.follower.character", characterName, accountName));
                return false;
            case CHARACTER_IN_FIGHT:
                player.sendMessage(player.getLang().trans("command.commandplayer.follower.busy"));
                return false;
            case CHARACTER_ALREADY_ONLINE:
                player.sendMessage(player.getLang().trans("command.commandplayer.follower.online"));
                return false;
            case INVALID_MASTER_STATE:
                player.sendMessage(player.getLang().trans("command.commandplayer.follower.invalidstate"));
                return false;
            case SUCCESS:
                break;
        }

        Player follower = result.getFollower();
        if (follower == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.character", characterName, accountName));
            return false;
        }

        follower.assignBotMaster(player);
        integrateFollowerIntoParty(player, follower);
        if (notifyOnSuccess) {
            player.sendMessage(player.getLang().trans("command.commandplayer.follower.success", follower.getName()));
        }
        return true;
    }

    private static FollowerData getFollowerData() {
        return DatabaseManager.get(FollowerData.class);
    }

    private static Account findAccountByName(String accountName) {
        if (accountName == null || accountName.isEmpty()) {
            return null;
        }

        String normalized = accountName.toLowerCase();

        Account account = World.world.getAccountByName(normalized);
        if (account != null) {
            return account;
        }
        return DatabaseManager.get(AccountData.class).loadByName(normalized);
    }

    private static int getPartySize(Player player) {
        if (player == null) {
            return 0;
        }

        Party party = player.getParty();
        if (party != null) {
            return party.getPlayers().size();
        }
        return 1;
    }

    private static void integrateFollowerIntoParty(Player leader, Player follower) {
        if (leader == null || follower == null) {
            return;
        }

        Party party = leader.getParty();
        if (follower.getParty() != null && follower.getParty() != party) {
            follower.getParty().leave(follower);
        }

        if (party == null) {
            party = new Party(leader, follower);
            party.setChief(leader);
            party.setMaster(leader);
            leader.setParty(party);
            follower.setParty(party);

            if (leader.getGameClient() != null) {
                SocketManager.GAME_SEND_GROUP_CREATE(leader.getGameClient(), party);
                SocketManager.GAME_SEND_PL_PACKET(leader.getGameClient(), party);
                SocketManager.GAME_SEND_ALL_PM_ADD_PACKET(leader.getGameClient(), party);
                SocketManager.GAME_SEND_PR_PACKET(leader);
            }

            if (follower.getGameClient() != null) {
                SocketManager.GAME_SEND_GROUP_CREATE(follower.getGameClient(), party);
                SocketManager.GAME_SEND_PL_PACKET(follower.getGameClient(), party);
                SocketManager.GAME_SEND_ALL_PM_ADD_PACKET(follower.getGameClient(), party);
                SocketManager.GAME_SEND_PR_PACKET(follower);
            }
        } else {
            if (follower.getGameClient() != null) {
                SocketManager.GAME_SEND_GROUP_CREATE(follower.getGameClient(), party);
                SocketManager.GAME_SEND_PL_PACKET(follower.getGameClient(), party);
            }

            SocketManager.GAME_SEND_PM_ADD_PACKET_TO_GROUP(party, follower);
            party.addPlayer(follower);
            follower.setParty(party);

            if (follower.getGameClient() != null) {
                SocketManager.GAME_SEND_ALL_PM_ADD_PACKET(follower.getGameClient(), party);
                SocketManager.GAME_SEND_PR_PACKET(follower);
            }
        }

        enforcePartyLeadership(party, leader);

        party.moveAllPlayersToMaster(null, false);
    }

    private static void enforcePartyLeadership(Party party, Player preferredLeader) {
        if (party == null) {
            return;
        }

        Player designatedLeader = resolveDesignatedLeader(party, preferredLeader);
        if (designatedLeader == null) {
            return;
        }

        if (party.getChief() != designatedLeader) {
            party.setChief(designatedLeader);
        }
        if (party.getMaster() != designatedLeader) {
            party.setMaster(designatedLeader);
        }

        for (Player member : party.getPlayers()) {
            if (member.getGameClient() != null) {
                SocketManager.GAME_SEND_PL_PACKET(member.getGameClient(), party);
            }
        }
    }

    private static Player resolveDesignatedLeader(Party party, Player preferredLeader) {
        if (party == null) {
            return null;
        }

        if (preferredLeader != null
                && party.getPlayers().contains(preferredLeader)
                && !preferredLeader.isBotControlled()) {
            return preferredLeader;
        }

        Player currentChief = party.getChief();
        if (currentChief != null
                && party.getPlayers().contains(currentChief)
                && !currentChief.isBotControlled()) {
            return currentChief;
        }

        return party.getPlayers().stream()
                .filter(player -> player != null && !player.isBotControlled())
                .findFirst()
                .orElseGet(() -> party.getPlayers().stream().findFirst().orElse(null));
    }

    private static boolean hasOtherPartyMembers(Party party, Player player) {
        if (party == null) {
            return false;
        }

        return party.getPlayers().stream()
                .anyMatch(member -> member != null && member != player);
    }

    private static boolean isFollowerAlreadyInParty(Party party, SummonedFollowerEntry entry) {
        if (party == null || entry == null) {
            return false;
        }

        String expectedName = entry.characterName();
        if (expectedName == null || expectedName.isEmpty()) {
            return false;
        }

        return party.getPlayers().stream()
                .filter(member -> member != null && member.getName() != null)
                .anyMatch(member -> member.getName().equalsIgnoreCase(expectedName));
    }

    private static void ensureOneWindowEnabled(Player player) {
        if (player == null) {
            return;
        }

        Party party = player.getParty();
        if (party == null) {
            Logging.getInstance().write("CommandFollowers", "Skipping One Window enable: player '" + player.getName()
                    + "' is not in a party");
            return;
        }

        Player master = party.getMaster();
        if (master == null || master.getId() != player.getId()) {
            Logging.getInstance().write("CommandFollowers", "Skipping One Window enable: player '" + player.getName()
                    + "' is not the active party master");
            return;
        }

        boolean wasPlayerEnabled = player.isOneWindow();
        boolean wasPartyEnabled = party.getOneWindow() == player;

        player.setOneWindow(true);
        if (party.getOneWindow() != player) {
            party.setOneWindow(player);
        }

        if (!wasPlayerEnabled || !wasPartyEnabled) {
            player.sendMessage("Mode One Window activé.");
            Logging.getInstance().write("CommandFollowers", "One window mode automatically enabled for party led by '"
                    + player.getName() + "'");
        } else {
            Logging.getInstance().write("CommandFollowers", "One window mode was already enabled for party led by '"
                    + player.getName() + "'");
        }
    }

    private static boolean commandWindow(Player player) {
        Logging.getInstance().write("CommandWindow", "Player '" + player.getName() + "' invoked .window command");

        if (player.getFight() != null) {
            player.sendMessage("Vous ne pouvez pas utiliser la commande .window pendant un combat.");
            Logging.getInstance().write("CommandWindow", "Command rejected: player is currently in fight");
            return true;
        }

        Party party = player.getParty();
        if (party == null || party.getMaster() == null || party.getMaster().getId() != player.getId()) {
            player.sendMessage("Vous devez être le maître du groupe pour utiliser la commande .window.");
            Logging.getInstance().write("CommandWindow", "Command rejected: player is not the active party master");
            return true;
        }

        boolean enabled = !player.isOneWindow();
        player.setOneWindow(enabled);

        if (enabled) {
            party.setOneWindow(player);
            player.sendMessage("Mode One Window activé.");
            Logging.getInstance().write("CommandWindow", "One window mode enabled for party led by '" + player.getName() + "'");
        } else {
            if (party.getOneWindow() == player) {
                party.setOneWindow(null);
            }
            player.sendMessage("Mode One Window désactivé.");
            Logging.getInstance().write("CommandWindow", "One window mode disabled for party led by '" + player.getName() + "'");
        }

        return true;
    }

    private static boolean commandGroup(Player player) {
        if (player.isInPrison()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.group.inprison"));
            return true;
        }

        if (player.getFight() != null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.group.infight"));
            return true;
        }

        if (player.getCurMap() == null || player.getAccount() == null || player.getGameClient() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.group.invalidstate"));
            return true;
        }

        List<Player> candidates = findGroupCandidates(player);
        Party party = player.getParty();

        if (party == null) {
            int followers = createPartyWithCandidates(player, candidates);
            if (followers == 0) {
                player.sendMessage(player.getLang().trans("command.commandplayer.group.noavailable"));
            } else {
                player.sendMessage(player.getLang().trans("command.commandplayer.group.created", String.valueOf(followers)));
            }
            return true;
        }

        int availableSlots = MAX_PARTY_MEMBERS - party.getPlayers().size();
        if (availableSlots <= 0) {
            player.sendMessage(player.getLang().trans("command.commandplayer.group.full"));
            return true;
        }

        int added = addPlayersToExistingParty(party, player, candidates, availableSlots);
        if (added == 0) {
            player.sendMessage(player.getLang().trans("command.commandplayer.group.noavailable"));
        } else {
            player.sendMessage(player.getLang().trans("command.commandplayer.group.added", String.valueOf(added)));
        }
        return true;
    }

    private static boolean ensurePartyForMaster(Player player) {
        Party party = player.getParty();
        if (party != null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.master.autogroup.exists", String.valueOf(party.getPlayers().size())));
            return true;
        }

        if (player.getCurMap() == null || player.getAccount() == null || player.getGameClient() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.master.autogroup.invalidstate"));
            return false;
        }

        List<Player> candidates = findGroupCandidates(player);
        int followers = createPartyWithCandidates(player, candidates);
        if (followers == 0) {
            player.sendMessage(player.getLang().trans("command.commandplayer.master.autogroup.none"));
            return false;
        }

        player.sendMessage(player.getLang().trans("command.commandplayer.master.autogroup.created", String.valueOf(followers)));
        return true;
    }

    private static List<Player> findGroupCandidates(Player player) {
        List<Player> candidates = new ArrayList<>();
        GameMap map = player.getCurMap();
        String currentIp = player.getAccount() != null ? player.getAccount().getCurrentIp() : null;

        if (map == null || currentIp == null) {
            return candidates;
        }

        for (Player candidate : World.world.getOnlinePlayers()) {
            if (candidates.size() >= MAX_PARTY_MEMBERS - 1) {
                break;
            }
            if (!isEligibleForGroup(player, candidate)) {
                continue;
            }
            candidates.add(candidate);
        }
        return candidates;
    }

    private static int createPartyWithCandidates(Player leader, List<Player> candidates) {
        if (candidates.isEmpty() || leader.getGameClient() == null) {
            return 0;
        }

        Iterator<Player> iterator = candidates.iterator();
        Player first = null;
        while (iterator.hasNext()) {
            Player candidate = iterator.next();
            if (isEligibleForGroup(leader, candidate)) {
                first = candidate;
                iterator.remove();
                break;
            }
        }

        if (first == null) {
            return 0;
        }

        Party party = new Party(leader, first);
        SocketManager.GAME_SEND_GROUP_CREATE(leader.getGameClient(), party);
        SocketManager.GAME_SEND_PL_PACKET(leader.getGameClient(), party);
        SocketManager.GAME_SEND_GROUP_CREATE(first.getGameClient(), party);
        SocketManager.GAME_SEND_PL_PACKET(first.getGameClient(), party);
        leader.setParty(party);
        first.setParty(party);
        SocketManager.GAME_SEND_ALL_PM_ADD_PACKET(leader.getGameClient(), party);
        SocketManager.GAME_SEND_ALL_PM_ADD_PACKET(first.getGameClient(), party);
        notifyJoinedParty(first, leader);

        int added = 1;
        added += addPlayersToExistingParty(party, leader, candidates, MAX_PARTY_MEMBERS - 2);
        return added;
    }

    private static int addPlayersToExistingParty(Party party, Player leader, List<Player> candidates, int maxToAdd) {
        if (maxToAdd <= 0) {
            return 0;
        }

        int added = 0;
        Iterator<Player> iterator = candidates.iterator();
        while (iterator.hasNext() && added < maxToAdd) {
            Player candidate = iterator.next();
            if (!isEligibleForGroup(leader, candidate)) {
                continue;
            }

            SocketManager.GAME_SEND_GROUP_CREATE(candidate.getGameClient(), party);
            SocketManager.GAME_SEND_PL_PACKET(candidate.getGameClient(), party);
            SocketManager.GAME_SEND_PM_ADD_PACKET_TO_GROUP(party, candidate);
            party.addPlayer(candidate);
            candidate.setParty(party);
            SocketManager.GAME_SEND_ALL_PM_ADD_PACKET(candidate.getGameClient(), party);
            SocketManager.GAME_SEND_PR_PACKET(candidate);
            notifyJoinedParty(candidate, leader);

            iterator.remove();
            added++;
        }
        return added;
    }

    private static boolean isEligibleForGroup(Player leader, Player candidate) {
        if (candidate == null || leader == null || candidate == leader) {
            return false;
        }
        if (candidate.isInPrison() || candidate.getFight() != null) {
            return false;
        }
        if (candidate.getParty() != null) {
            return false;
        }
        if (candidate.getCurMap() == null || leader.getCurMap() == null) {
            return false;
        }
        if (candidate.getCurMap().getId() != leader.getCurMap().getId()) {
            return false;
        }
        if (candidate.getAccount() == null || leader.getAccount() == null) {
            return false;
        }
        if (!candidate.sharesConnectionWith(leader)) {
            return false;
        }
        return candidate.getGameClient() != null && leader.getGameClient() != null;
    }

    private static void notifyJoinedParty(Player candidate, Player leader) {
        if (candidate == null || leader == null) {
            return;
        }
        if (candidate.getLang() != null) {
            candidate.sendMessage(candidate.getLang().trans("command.commandplayer.group.joined", leader.getName()));
        }
    }

    private static boolean commandFollowMap(Player player) {
        final Party party = player.getParty();

        if (party == null || party.getMaster() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followmap.nomaster"));
            return true;
        }

        if (party.getMaster() != player) {
            player.sendMessage(player.getLang().trans("command.commandplayer.followmap.notmaster", party.getMaster().getName()));
            return true;
        }

        final boolean enabled = party.toggleFollowSameMap();
        final String key = enabled ? "command.commandplayer.followmap.on" : "command.commandplayer.followmap.off";
        player.sendMessage(player.getLang().trans(key));
        return true;
    }

    private static boolean commandMoveTo(Player player, String msg) {
        String[] parts = msg.split(" ");
        if (parts.length < 2) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.usage"));
            return true;
        }

        int targetMapId;
        try {
            targetMapId = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.invalid", parts[1]));
            return true;
        }

        startMoveto(player, targetMapId);
        return true;
    }

    public static boolean startMoveto(Player player, int targetMapId) {
        if (player == null) {
            return false;
        }

        if (player.getCurMap() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.current.unknown"));
            return false;
        }

        if (player.isInPrison() || player.cantTP() || player.getFight() != null || player.isDead() != 0
                || player.isGhost() || player.getExchangeAction() != null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.travel.unavailable"));
            return false;
        }

        Optional<ScriptMapData> destinationData = World.world.getMapData(targetMapId);
        if (!destinationData.isPresent()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.map.unknown", String.valueOf(targetMapId)));
            return false;
        }

        Optional<MapPathfinder.MapPath> pathOptional = MapPathfinder.findPath(player, targetMapId);
        if (!pathOptional.isPresent()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.path.unavailable", String.valueOf(targetMapId)));
            return false;
        }

        MapPathfinder.MapPath path = pathOptional.get();
        if (path.isEmpty()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.already", String.valueOf(targetMapId)));
            return false;
        }

        long totalZaapCost = path.estimateZaapCost(player);
        if (totalZaapCost > player.getKamas()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.moveto.zaap.required", String.valueOf(totalZaapCost)));
            return false;
        }

        int stepCount = path.getSteps().size();
        int zaapCount = path.getZaapStepCount();
        StringBuilder summary = new StringBuilder();
        String stepWord = player.getLang().trans(stepCount == 1
                ? "command.commandplayer.moveto.word.step"
                : "command.commandplayer.moveto.word.steps");
        summary.append(player.getLang().trans("command.commandplayer.moveto.summary", String.valueOf(targetMapId),
                String.valueOf(stepCount), stepWord));
        if (zaapCount > 0) {
            String zaapWord = player.getLang().trans(zaapCount == 1
                    ? "command.commandplayer.moveto.word.zaap"
                    : "command.commandplayer.moveto.word.zaaps");
            summary.append(" ")
                    .append(player.getLang().trans("command.commandplayer.moveto.summary.zaap", String.valueOf(zaapCount), zaapWord));
        }
        if (totalZaapCost > 0) {
            summary.append(" ")
                    .append(player.getLang().trans("command.commandplayer.moveto.summary.cost", String.valueOf(totalZaapCost)));
        }
        summary.append(".");

        player.sendMessage(summary.toString());

        ScriptMapData destinationInfo = destinationData.get();
        boolean restoreAggro = player.canAggro();
        if (restoreAggro) {
            player.setCanAggro(false);
        }

        MapPathfinder.executePath(player, path).whenComplete((success, throwable) -> {
            if (restoreAggro) {
                player.setCanAggro(true);
            }
            if (throwable != null) {
                player.sendMessage(player.getLang().trans("command.commandplayer.moveto.interrupted", String.valueOf(targetMapId)));
                return;
            }

            if (Boolean.TRUE.equals(success)) {
                player.sendMessage(player.getLang().trans("command.commandplayer.moveto.arrived",
                        String.valueOf(targetMapId), String.valueOf(destinationInfo.x), String.valueOf(destinationInfo.y)));
            }
        });
        return true;
    }

    private static boolean commandHelp(Player player, String msg) {
        player.sendMessage(player.getLang().trans("command.commandplayer.default"));
        return true;
    }

    //region Commands

    private static boolean commandAll(Player player, String msg) {
        if (player.isInPrison())
            return true;
        if(canalMute && player.getGroup() == null) {
            player.sendMessage(player.getLang().trans("command.commandplayer.commandall.unvailable"));
            return true;
        }
        if (player.noall) {
            player.sendMessage(player.getLang().trans("command.commandplayer.noall"));
            return true;
        }
        if (player.getGroup() == null && System.currentTimeMillis() - player.getGameClient().timeLastTaverne < 10000) {
            player.sendMessage(player.getLang().trans("command.commandplayer.allwait").replace("#1", String.valueOf(10 - ((System.currentTimeMillis() - player.getGameClient().timeLastTaverne) / 1000))));
            return true;
        }

        player.getGameClient().timeLastTaverne = System.currentTimeMillis();

        String prefix = "<font color='#C35617'>[" + (new SimpleDateFormat("HH:mm").format(new Date(System.currentTimeMillis()))) + "] (" + canal + ") (" + (Config.gameServerKey.isEmpty() ? getNameServerById(Config.gameServerId) : Config.gameServerKey) + ") <b><a href='asfunction:onHref,ShowPlayerPopupMenu," + player.getName() + "'>" + player.getName() + "</a></b>";

        Logging.getInstance().write("AllMessage", "[" + (new SimpleDateFormat("HH:mm").format(new Date(System.currentTimeMillis()))) + "] : " + player.getName() + " : " + msg.substring(5, msg.length() - 1));

        final String message = "Im116;" + prefix + "~" + msg.substring(5, msg.length()).replace(";", ":").replace("~", "").replace("|", "").replace("<", "").replace(">", "") + "</font>";

        World.world.getOnlinePlayers().stream().filter(p -> !p.noall).forEach(p -> p.send(message));
        Config.exchangeClient.send("DM" + player.getName() + ";" + getNameServerById(Config.gameServerId) + ";" + msg.substring(5, msg.length()).replace("\n", "").replace("\r", "").replace(";", ":").replace("~", "").replace("|", "").replace("<", "").replace(">", ""));
        return true;
    }

    private static boolean commandNoAll(Player player, String msg) {
        if (player.noall) {
            player.noall = false;
            player.sendMessage(player.getLang().trans("command.commandplayer.all.on"));
        } else {
            player.noall = true;
            player.sendMessage(player.getLang().trans("command.commandplayer.all.off"));
        }
        return true;
    }

    private static boolean commandUnlock(Player player, String msg) {
        String title = player.getLang().trans("command.commandplayer.tileman.title");
        GameMap current = player.getCurMap();
        if (current == null) {
            return true;
        }
        String[] parts = msg.split(" ");
        if (parts.length < 2) {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.usage.direction",
                    player.getName()));
            return true;
        }

        int x = current.getX();
        int y = current.getY();
        switch (parts[1].toLowerCase()) {
            case "up":
                y--;
                break;
            case "down":
                y++;
                break;
            case "left":
                x--;
                break;
            case "right":
                x++;
                break;
            default:
                player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.direction.unknown",
                        player.getName()));
                return true;
        }

        ArrayList<GameMap> maps = World.world.getMapByPosInArray(x, y);
        if (maps.isEmpty()) {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.nomap",
                    String.valueOf(x), String.valueOf(y), player.getName()));
            return true;
        }

        int mapId = maps.get(0).getId();

        if (player.hasUnlocked(mapId)) {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.already",
                    String.valueOf(mapId), player.getName()));
            return true;
        }

        if (player.getTilemanCredits() < 1) {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.notenough",
                    player.getName()));
            return true;
        }

        player.unlockMap(mapId);
        player.setTilemanCredits(player.getTilemanCredits() - 1);
        ((PlayerData) DatabaseManager.get(PlayerData.class)).update(player);
        player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.success",
                String.valueOf(mapId), String.valueOf(player.getTilemanCredits()), player.getName()));
        return true;
    }

    private static boolean commandIdUnlock(Player player, String msg) {
        String title = player.getLang().trans("command.commandplayer.tileman.title");
        String[] parts = msg.split(" ");
        if (parts.length < 2) {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlockid.usage",
                    player.getName()));
            return true;
        }
        try {
            int mapId = Integer.parseInt(parts[1]);
            GameMap map = World.world.getMap(mapId);
            if (map == null) {
                player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.unknown.map",
                        String.valueOf(mapId), player.getName()));
                return true;
            }

            if (player.hasUnlocked(mapId)) {
                player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.already",
                        String.valueOf(mapId), player.getName()));
                return true;
            }

            if (player.getTilemanCredits() < 1) {
                player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.notenough",
                        player.getName()));
                return true;
            }

            player.unlockMap(mapId);
            player.setTilemanCredits(player.getTilemanCredits() - 1);
            ((PlayerData) DatabaseManager.get(PlayerData.class)).update(player);
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlock.success",
                    String.valueOf(mapId), String.valueOf(player.getTilemanCredits()), player.getName()));
        } catch (NumberFormatException e) {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.unlockid.usage.format",
                    player.getName()));
        }
        return true;
    }

    private static boolean commandAutoUnlock(Player player, String msg) {
        String title = player.getLang().trans("command.commandplayer.tileman.title");
        player.setAutoUnlock(!player.isAutoUnlock());
        if (player.isAutoUnlock()) {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.autounlock.enabled"));
        } else {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.autounlock.disabled"));
        }
        return true;
    }


    private static boolean commandTilemanHint(Player player) {
        String title = player.getLang().trans("command.commandplayer.tileman.title");
        boolean enabled = player.toggleTilemanTeleportHints();
        if (enabled) {
            boolean hasMarkers = player.refreshTilemanTeleportMarkers();
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.tilehint.enabled"));
            if (!hasMarkers) {
                player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.tilehint.none"));
            }
        } else {
            player.sendTypeMessage(title, player.getLang().trans("command.commandplayer.tilehint.disabled"));
        }
        return true;
    }


    private static boolean commandTileman(Player player, String msg) {
        int requirement = player.getXpForNextCredit();
        player.sendTypeMessage(player.getLang().trans("command.commandplayer.tileman.title"),
                player.getLang().trans("command.commandplayer.tileman.message",
                        String.valueOf(player.getTilemanCredits()),
                        String.valueOf(player.getTilemanCreditXp()),
                        String.valueOf(requirement),
                        player.getName()));
        return true;
    }

    private static boolean commandDeblo(Player player, String msg) {
        if (player.cantTP())
            return true;
        if (player.getFight() != null)
            return true;
        if (player.getCurCell().isWalkable(false)) {
            player.sendMessage(player.getLang().trans("command.commandplayer.deblo.no"));
            return true;
        }
        player.teleport(player.getCurMap().getId(), player.getCurMap().getRandomFreeCellId());
        return true;
    }

    private static boolean commandInfos(Player player, String msg) {
        long uptime = System.currentTimeMillis()
                - Config.startTime;
        int jour = (int) (uptime / (1000 * 3600 * 24));
        uptime %= (1000 * 3600 * 24);
        int hour = (int) (uptime / (1000 * 3600));
        uptime %= (1000 * 3600);
        int min = (int) (uptime / (1000 * 60));
        uptime %= (1000 * 60);
        int sec = (int) (uptime / (1000));
        int nbPlayer = (int) Config.gameServer.getClients().stream().filter(gc -> gc != null && gc.getPlayer() != null).count();

        String mess = player.getLang().trans("command.commandplayer.info.uptime", String.valueOf(jour), String.valueOf(hour), String.valueOf(min), String.valueOf(sec));
        if (nbPlayer > 0)
            mess += player.getLang().trans("command.commandplayer.info.online", String.valueOf(nbPlayer));
        player.sendMessage(mess);
        return true;
    }

    private static boolean commandZoneBonus(Player player) {
        ZoneXpBonusManager manager = World.world.getZoneXpBonusManager();
        if (manager == null) {
            return true;
        }

        long remainingMs = Math.max(0L, manager.getRotationEndsAt() - System.currentTimeMillis());
        long minutes = TimeUnit.MILLISECONDS.toMinutes(remainingMs);
        long seconds = TimeUnit.MILLISECONDS.toSeconds(remainingMs) - TimeUnit.MINUTES.toSeconds(minutes);

        List<ZoneXpBonusManager.ZoneXpBonus> bonuses = new ArrayList<>();
        for (ZoneXpBonusManager.ZoneXpBonus bonus : manager.getActiveBonuses().values()) {
            if (!bonus.isExpired()) {
                bonuses.add(bonus);
            }
        }

        if (bonuses.isEmpty()) {
            player.sendMessage(player.getLang().trans("command.commandplayer.zonebonus.none",
                    String.valueOf(minutes), String.valueOf(seconds)));
            return true;
        }

        bonuses.sort(Comparator.comparing(bonus -> {
            SubArea subArea = World.world.getSubArea(bonus.getSubAreaId());
            return subArea != null ? subArea.getName() : "";
        }, String.CASE_INSENSITIVE_ORDER));

        player.sendMessage(player.getLang().trans("command.commandplayer.zonebonus.header",
                String.valueOf(minutes), String.valueOf(seconds)));

        for (ZoneXpBonusManager.ZoneXpBonus bonus : bonuses) {
            SubArea subArea = World.world.getSubArea(bonus.getSubAreaId());
            if (subArea == null) {
                continue;
            }
            int percent = (int) Math.round((bonus.getMultiplier() - 1d) * 100d);
            if (percent < 0) {
                percent = 0;
            }
            player.sendMessage(player.getLang().trans("command.commandplayer.zonebonus.entry",
                    subArea.getName(), String.valueOf(percent)));
        }

        return true;
    }

    private static boolean commandStaff(Player player, String msg) {
        String message = player.getLang().trans("command.commandplayer.staff");
        boolean vide = true;
        for (Player target : World.world.getOnlinePlayers()) {
            if (target == null)
                continue;
            if (target.getGroup() == null || target.isInvisible())
                continue;

            message += "\n- <b><a href='asfunction:onHref,ShowPlayerPopupMenu," + target.getName() + "'>[" + target.getGroup().getName() + "] " + target.getName() + "</a></b>";
            vide = false;
        }
        if (vide)
            message = player.getLang().trans("command.commandplayer.staff.none");
        player.sendMessage(message);
        return true;
    }

    private static boolean command(String msg, String command) {
        return msg.length() > command.length() && msg.substring(1, command.length() + 1).equalsIgnoreCase(command);
    }
    //endregion

    private static String getNameServerById(int id) {
        switch (id) {
            case 13:
                return "Silouate";
            case 19:
                return "Allister";
            case 22:
                return "Oto Mustam";
            case 1:
                return "Jiva";
            case 2:
                return "Zeus";
            case 37:
                return "Nostalgy";

            case 4001:
                return "Alma";
            case 4002:
                return "Aguabrial";
            case 4005:
                return "Bolgrot";
        }
        return "Unknown";
    }
}