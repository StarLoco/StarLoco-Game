package org.starloco.locos.game.world;

import org.starloco.locos.area.map.GameMap;
import org.starloco.locos.entity.map.House;
import org.starloco.locos.entity.map.Trunk;
import org.starloco.locos.client.Account;
import org.starloco.locos.client.Player;
import org.starloco.locos.common.SocketManager;
import org.starloco.locos.database.DatabaseManager;
import org.starloco.locos.database.data.game.HouseData;
import org.starloco.locos.database.data.game.TrunkData;
import org.starloco.locos.database.data.login.AccountData;
import org.starloco.locos.database.data.login.PlayerData;
import org.starloco.locos.game.action.ExchangeAction;
import org.starloco.locos.kernel.Constant;
import org.starloco.locos.guild.Guild;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Created by Locos on 30/10/2016.
 */
public class HouseManager {

    public House getHouseIdByCoord(int map_id, int cell_id) {
        for (Map.Entry<Integer, House> house : World.world.getHouses().entrySet())
            if (house.getValue().getMapId() == map_id
                    && house.getValue().getCellId() == cell_id)
                return house.getValue();
        return null;
    }

    public void load(Player player, int newMapID) {
        Map<Integer, List<House>> housesByBaseId = new TreeMap<>();
        for (House house : World.world.getHouses().values()) {
            if (house.getMapId() != newMapID) {
                continue;
            }
            housesByBaseId.computeIfAbsent(house.getId(), ignored -> new ArrayList<>()).add(house);
        }

        House activeHouse = resolveIndoorHouse(player, newMapID);

        if (housesByBaseId.isEmpty()) {
            SocketManager.GAME_SEND_hOUSE(player, "P");
            sendPersonalInfo(player, activeHouse);
            return;
        }

        for (Map.Entry<Integer, List<House>> entry : housesByBaseId.entrySet()) {
            StringBuilder packet = new StringBuilder("P");
            packet.append(entry.getKey()).append("|");

            boolean firstInstance = true;
            for (House house : entry.getValue()) {
                if (!firstInstance) {
                    packet.append("|");
                }
                firstInstance = false;

                packet.append(house.getHouseMapId()).append(";");

                String ownerName = "";
                if (house.getOwnerId() > 0) {
                    Account account = World.world.ensureAccountLoaded(house.getOwnerId());
                    ownerName = account == null ? "" : account.getPseudo();
                }
                packet.append(ownerName).append(";");

                packet.append(house.getSale()).append(";");

                String guildName = "";
                String guildEmblem = "";
                if (house.getGuildId() > 0) {
                    Guild guild = World.world.getGuild(house.getGuildId());
                    if (guild != null) {
                        if (guild.getPlayers().size() < 10 && guild.getId() > 2) {
                            ((HouseData) DatabaseManager.get(HouseData.class)).updateGuild(house, 0, 0);
                        } else {
                            boolean showGuild = house.canDo(Constant.H_OBLASON)
                                    || (player.getGuild() != null && player.getGuild().getId() == house.getGuildId()
                                    && house.canDo(Constant.H_GBLASON));
                            if (showGuild) {
                                guildName = guild.getName();
                                guildEmblem = guild.getEmblem();
                            }
                        }
                    }
                }

                packet.append(guildName).append(";")
                        .append(guildEmblem).append(";")
                        .append("0;")
                        .append(house.getAccess() > 0 ? "1" : "0");

            }

            SocketManager.GAME_SEND_hOUSE(player, packet.toString());
        }

        sendPersonalInfo(player, activeHouse);
    }

    private House resolveIndoorHouse(Player player, int mapId) {
        if (player == null || player.getCurMap() == null || player.getCurMap().getId() != mapId) {
            return null;
        }

        House current = player.getInHouse();
        if (current != null && current.getHouseMapId() == mapId) {
            return current;
        }

        for (House house : World.world.getHouses().values()) {
            if (house.getHouseMapId() == mapId && house.getOwnerId() == player.getAccID()) {
                player.setInHouse(house);
                return house;
            }
        }

        return current;
    }

    private void sendPersonalInfo(Player player, House house) {
        if (player == null || house == null) {
            return;
        }
        if (house.getOwnerId() != player.getAccID()) {
            return;
        }
        if (player.getCurMap() == null || player.getCurMap().getId() != house.getHouseMapId()) {
            return;
        }
        StringBuilder personal = new StringBuilder("I");
        personal.append(house.getId()).append(";")
                .append(house.getHouseMapId()).append(";")
                .append(house.getSale() > 0 ? "1" : "0").append(";")
                .append(house.getAccess() > 0 ? "1" : "0").append(";")
                .append(house.getGuildId() > 0 ? "1" : "0");
        SocketManager.GAME_SEND_hOUSE(player, personal.toString());
    }

    public void buy(Player player, int offeredPrice)//Acheter une maison
    {
        House house = player.getInHouse();

        if (house == null) {
            return;
        }

        if (World.world.getHouseManager().alreadyHaveHouse(player)) {
            sendPurchaseAck(player, house, false, house.getSale());
            SocketManager.GAME_SEND_Im_PACKET(player, "132;1");
            return;
        }

        if (house.getSale() <= 0 || offeredPrice != house.getSale()) {
            sendPurchaseAck(player, house, false, house.getSale());
            return;

        }

        if (player.getKamas() < house.getSale()) {
            sendPurchaseAck(player, house, false, house.getSale());
            return;
        }

        player.setKamas(player.getKamas() - house.getSale());

        long kamas = Trunk.getTrunksByHouse(house).mapToLong(trunk -> {
            if (house.getOwnerId() > 0)
                trunk.moveTrunkToBank(World.world.ensureAccountLoaded(house.getOwnerId()));//D�placement des items vers la banque

            long trunkKamas = trunk.getKamas();
            trunk.setKamas(0);//Retrait kamas
            trunk.setKey("-");//ResetPass
            trunk.setOwnerId(player.getAccID());//ResetOwner
            ((TrunkData) DatabaseManager.get(TrunkData.class)).update(trunk);
            return trunkKamas;
        }).sum();

        //Ajoute des kamas dans la banque du vendeur
        if (house.getOwnerId() > 0) {
            Account seller = World.world.ensureAccountLoaded(house.getOwnerId());
            seller.setBankKamas(seller.getBankKamas() + house.getSale() + kamas);

            if (seller.getCurrentPlayer() != null)//FIXME: change the packet (Im)
                SocketManager.GAME_SEND_MESSAGE(seller.getCurrentPlayer(), seller.getCurrentPlayer().getLang().trans("game.game.world.housemanager.sell"));
            ((AccountData) DatabaseManager.get(AccountData.class)).update(seller);
        }

        closeBuy(player);
        sendPurchaseAck(player, house, true, 0);
        SocketManager.GAME_SEND_STATS_PACKET(player);
        ((HouseData) DatabaseManager.get(HouseData.class)).buy(player, house);

        sendPersonalInfo(player, house);
        refreshHouseListings(player);

        ((PlayerData) DatabaseManager.get(PlayerData.class)).update(player);
    }

    private void sendPurchaseAck(Player player, House house, boolean success, int price) {
        StringBuilder packet = new StringBuilder("B");
        packet.append(success ? 'K' : 'E').append(house.getId()).append("|")
                .append(house.getHouseMapId()).append("|")
                .append(price >= 0 ? price : house.getSale());
        SocketManager.GAME_SEND_hOUSE(player, packet.toString());
    }

    public void sell(Player P, String packet)//Vendre une maison
    {
        House h = P.getInHouse();
        if (h == null) {
            return;
        }

        int price;
        try {
            price = Integer.parseInt(packet);
        } catch (NumberFormatException e) {
            sendSaleAck(P, h, false, h.getSale());
            return;
        }

        if (price < 0) {
            sendSaleAck(P, h, false, h.getSale());
            return;
        }

        if (!h.isHouse(P, h)) {
            sendSaleAck(P, h, false, h.getSale());
            return;
        }

        ((HouseData) DatabaseManager.get(HouseData.class)).sell(h, price);
        sendSaleAck(P, h, true, price);

        sendPersonalInfo(P, h);
        refreshHouseListings(P);
    }

    private void sendSaleAck(Player player, House house, boolean success, int price) {
        StringBuilder packet = new StringBuilder("S");
        packet.append(success ? 'K' : 'E').append(house.getId()).append("|")
                .append(house.getHouseMapId()).append("|")
                .append(price);
        SocketManager.GAME_SEND_hOUSE(player, packet.toString());
    }

    public void closeCode(Player player) {
        SocketManager.GAME_SEND_KODE(player, "V");
        player.setExchangeAction(null);
    }

    public void closeBuy(Player P) {
        SocketManager.GAME_SEND_hOUSE(P, "V");
    }

    public void lockIt(Player player, String packet) {
        ExchangeAction<?> action = player.getExchangeAction();

        if(action != null && action.getType() == ExchangeAction.LOCK_HOUSE) {
            House house = (House) player.getExchangeAction().getValue();
            if (house != null && house.isHouse(player, house)) {
                ((HouseData) DatabaseManager.get(HouseData.class)).updateCode(player, house, packet);
            }
            closeCode(player);
        }
    }

    public String parseHouseToGuild(Player P) {
        boolean isFirst = true;
        String packet = "+";
        for (Map.Entry<Integer, House> house : World.world.getHouses().entrySet()) {
            if (house.getValue().getGuildId() == P.getGuild().getId()
                    && house.getValue().getGuildRights() > 0) {
                String name = "";
                int id = house.getValue().getOwnerId();
                if (id != -1) {
                    Account a = World.world.ensureAccountLoaded(id);
                    if (a != null) {
                        name = a.getPseudo();
                    }
                }
                if (isFirst) {
                    packet += house.getKey() + ";";
                    if (World.world.getPlayer(house.getValue().getOwnerId()) == null)
                        packet += name + ";";
                    else
                        packet += World.world.getPlayer(house.getValue().getOwnerId()).getAccount().getPseudo()
                                + ";";
                    packet += World.world.getMap( house.getValue().getHouseMapId()).getX()
                            + ","
                            + World.world.getMap( house.getValue().getHouseMapId()).getY()
                            + ";";
                    packet += "0;";
                    packet += house.getValue().getGuildRights();
                    isFirst = false;
                } else {
                    packet += "|";
                    packet += house.getKey() + ";";
                    if (World.world.getPlayer(house.getValue().getOwnerId()) == null)
                        packet += name + ";";
                    else
                        packet += World.world.getPlayer(house.getValue().getOwnerId()).getAccount().getPseudo()
                                + ";";
                    packet += World.world.getMap( house.getValue().getHouseMapId()).getX()
                            + ","
                            + World.world.getMap( house.getValue().getHouseMapId()).getY()
                            + ";";
                    packet += "0;";
                    packet += house.getValue().getGuildRights();
                }
            }
        }
        return packet;
    }

    public boolean alreadyHaveHouse(Player P) {
        for (Map.Entry<Integer, House> house : World.world.getHouses().entrySet())
            if (house.getValue().getOwnerId() == P.getAccID())
                return true;
        return false;
    }

    public void parseHG(Player P, String packet) {
        House h = P.getInHouse();
        if (P.getGuild() == null)
            return;
        if (packet != null) {
            if (packet.charAt(0) == '+') {
                //Ajoute en guilde
                byte HouseMaxOnGuild = (byte) Math.floor(P.getGuild().getLvl() / 10);
                if (houseOnGuild(P.getGuild().getId()) >= HouseMaxOnGuild && P.getGuild().getId() > 2) {
                    P.send("Im1151");
                    sendGuildInfo(P, h);
                    return;
                }
                if (P.getGuild().getPlayers().size() < 10 && P.getGuild().getId() > 2) {
                    sendGuildInfo(P, h);
                    return;
                }
                ((HouseData) DatabaseManager.get(HouseData.class)).updateGuild(h, P.getGuild().getId(), 0);
                h.parseIntToRight(0);
                sendGuildInfo(P, h);
                sendPersonalInfo(P, h);
                refreshHouseListings(P);
            } else if (packet.charAt(0) == '-') {
                //Retire de la guilde
                ((HouseData) DatabaseManager.get(HouseData.class)).updateGuild(h, 0, 0);
                h.parseIntToRight(0);
                sendGuildInfo(P, h);
                sendPersonalInfo(P, h);
                refreshHouseListings(P);
            } else {
                try {
                    int rights = Integer.parseInt(packet);
                    ((HouseData) DatabaseManager.get(HouseData.class)).updateGuild(h, h.getGuildId(), rights);
                    h.parseIntToRight(rights);
                    sendGuildInfo(P, h);
                    if (h.isHouse(P, h)) {
                        sendPersonalInfo(P, h);
                    }
                    refreshHouseListings(P);
                } catch (NumberFormatException e) {
                    sendGuildInfo(P, h);
                }
            }
        } else {
            sendGuildInfo(P, h);
        }
    }

    private void sendGuildInfo(Player player, House house) {
        String guildName = "";
        String guildEmblem = "";
        if (house.getGuildId() > 0) {
            Guild guild = World.world.getGuild(house.getGuildId());
            if (guild != null) {
                guildName = guild.getName();
                guildEmblem = guild.getEmblem();
            }
        }
        StringBuilder packet = new StringBuilder("G");
        packet.append(house.getId()).append(";")
                .append(house.getHouseMapId()).append(";")
                .append(guildName).append(";")
                .append(guildEmblem).append(";");
        if (house.getGuildId() > 0) {
            packet.append(house.getGuildRights());
        }
        SocketManager.GAME_SEND_hOUSE(player, packet.toString());
    }

    public byte houseOnGuild(int GuildID) {
        byte i = 0;
        for (Map.Entry<Integer, House> house : World.world.getHouses().entrySet())
            if (house.getValue().getGuildId() == GuildID)
                i++;
        return i;
    }

    public void leave(Player player, String packet) {
        House h = player.getInHouse();
        if (h == null || !h.isHouse(player, h))
            return;
        int Pguid;
        try {
            Pguid = Integer.parseInt(packet);
        } catch (NumberFormatException e) {
            return;
        }
        Player Target = World.world.getPlayer(Pguid);
        if (Target == null || !Target.isOnline() || Target.getFight() != null
                || Target.getCurMap().getId() != player.getCurMap().getId())
            return;
        Target.teleport(h.getMapId(), h.getCellId());
        SocketManager.GAME_SEND_Im_PACKET(Target, "018;" + player.getName());
    }

    public House getHouseByPerso(Player player)  {
        for (Map.Entry<Integer, House> house : World.world.getHouses().entrySet())
            if (house.getValue().getOwnerId() == player.getAccID())
                return house.getValue();
        return null;
    }

    public void removeHouseGuild(int guildId) {
        World.world.getHouses().entrySet().stream().filter(h -> h.getValue().getGuildId() == guildId).forEach(h -> {
            h.getValue().setGuildRights(0);
            h.getValue().setGuildId(0);
        });
        ((HouseData) DatabaseManager.get(HouseData.class)).removeGuild(guildId); //Supprime les maisons de guilde
    }

    private void refreshHouseListings(Player reference) {
        if (reference == null) {
            return;
        }

        House house = reference.getInHouse();
        GameMap map;
        int mapId;

        if (house != null) {
            mapId = house.getMapId();
            map = World.world.getMap(mapId);
        } else if (reference.getCurMap() != null) {
            map = reference.getCurMap();
            mapId = map.getId();
        } else {
            return;
        }

        if (map == null) {
            return;
        }

        for (Player viewer : map.getPlayers()) {
            load(viewer, mapId);
        }
    }
}
