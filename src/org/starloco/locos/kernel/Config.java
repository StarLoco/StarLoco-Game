package org.starloco.locos.kernel;

import org.starloco.locos.exchange.ExchangeClient;
import org.starloco.locos.game.GameServer;

import java.io.*;
import java.time.DayOfWeek;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;

public class Config {

    public static final long startTime = System.currentTimeMillis();
    public static boolean isRunning = false, isSaving = false,
            encryption, debug, logs, subscription, autoReboot, resetLimit, maxPets,
            allZaap, allEmotes, allowMulePvp, modeChristmas, modeHalloween, modeHeroic, modeTileman, modeEvent,
            auctionHousesShared;

    private static final Set<DayOfWeek> ALL_DAYS = Collections.unmodifiableSet(EnumSet.allOf(DayOfWeek.class));
    public static Set<DayOfWeek> autoRebootDays = ALL_DAYS;

    public static GameServer gameServer;
    public static ExchangeClient exchangeClient;

    //database
    public static String databaseLoginHost, databaseLoginUser, databaseLoginPass, databaseGameHost, databaseGameUser, databaseGamePass;
    public static int databaseLoginPort, databaseGamePort;
    public static String databaseLoginName, databaseGameName;

    //network
    public static String gameIp, exchangeIp, exchangeKey, version, gameServerKey, startMessage;
    public static int gameServerId, gamePort, exchangePort, startMap, startCell, startKamas, startLevel, limitByIp, timeBetweenEvent;
    public static short rateXp, rateDrop, rateHonor, rateJob, rateKamas, rateFm;
    public static int rateDropRolls;
    public static double rateProspectThreshold;
    public static int gatherBaseDuration;
    public static double gatherQuantityMultiplier;
    public static double ahbotPriceRate;
    public static double ahbotRestockPriceIncrease;
    public static double ahbotStackChanceSingle;
    public static double ahbotStackChanceTen;
    public static double ahbotStackChanceHundred;
    public static int ahbotStackSoftCapSingle;
    public static int ahbotStackSoftCapTen;
    public static int ahbotStackSoftCapHundred;
    public static int ahbotStackHardCapSingle;
    public static int ahbotStackHardCapTen;
    public static int ahbotStackHardCapHundred;
    public static int ahbotBuyBackPointsSingle;
    public static int ahbotBuyBackPointsTen;
    public static int ahbotBuyBackPointsHundred;
    public static boolean zoneXpBonusEnabled;
    public static int zoneXpBonusCount;
    public static double zoneXpBonusMinMultiplier;
    public static double zoneXpBonusMaxMultiplier;
    public static int zoneXpBonusRotationMinutes;
    public static Set<Integer> zoneXpBonusWhitelist = Collections.emptySet();

    public static boolean botEnabled;

    public static void verify(String name) {
        if(new File(name).exists()) load(name);
        else create(name);
    }

    private static void load(String name) {
        Properties properties = new Properties();
        FileInputStream fileInputStream;

        try { fileInputStream = new FileInputStream(name);
        } catch(Exception e) {
            Main.logger.error(" > Config : file not found !");
            verify(name);
            return;
        }
        try { properties.load(fileInputStream);
        } catch(Exception e) {
            Main.logger.error(" > Config : can't load file !");
            verify(name);
            return;
        }
        try { fileInputStream.close();
        } catch (IOException e) {
            Main.logger.error(" > Config : can't close file !");
            verify(name);
            return;
        }

        int i = 5;
        try {
            Config.exchangeIp = properties.getProperty(Params.EXCHANGE_IP.toString()); i++;
            Config.exchangePort = Integer.parseInt(properties.getProperty(Params.EXCHANGE_PORT.toString())); i++;
            Config.exchangeKey = properties.getProperty(Params.EXCHANGE_KEY.toString()); i++;
            Config.encryption = Boolean.parseBoolean(properties.getProperty(Params.ENCRYPTION.toString())); i++;
            Config.debug = Boolean.parseBoolean(properties.getProperty(Params.DEBUG.toString())); i++;
            Config.logs = Boolean.parseBoolean(properties.getProperty(Params.LOGS.toString())); i = 12;

            Config.databaseLoginHost = properties.getProperty(Params.LOGIN_DB_HOST.toString()); i++;
            Config.databaseLoginPort = Integer.parseInt(properties.getProperty(Params.LOGIN_DB_PORT.toString())); i++;
            Config.databaseLoginUser = properties.getProperty(Params.LOGIN_DB_USER.toString()); i++;
            Config.databaseLoginPass = properties.getProperty(Params.LOGIN_DB_PASS.toString()); i++;
            Config.databaseLoginName = properties.getProperty(Params.LOGIN_DB_NAME.toString()); i = 18;

            Config.databaseGameHost = properties.getProperty(Params.GAME_DB_HOST.toString()); i++;
            Config.databaseGamePort = Integer.parseInt(properties.getProperty(Params.GAME_DB_PORT.toString())); i++;
            Config.databaseGameUser = properties.getProperty(Params.GAME_DB_USER.toString()); i++;
            Config.databaseGamePass = properties.getProperty(Params.GAME_DB_PASS.toString()); i++;
            Config.databaseGameName = properties.getProperty(Params.GAME_DB_NAME.toString()); i = 25;

            Config.gameIp = properties.getProperty(Params.GAME_IP.toString()); i++;
            Config.gamePort = Integer.parseInt(properties.getProperty(Params.GAME_PORT.toString())); i++;
            Config.gameServerId = Integer.parseInt(properties.getProperty(Params.GAME_SERVER_ID.toString())); i++;
            Config.gameServerKey = properties.getProperty(Params.GAME_SERVER_KEY.toString()); i++;
            Config.version = properties.getProperty(Params.VERSION.toString()); i++;
            Config.rateXp = Short.parseShort(properties.getProperty(Params.RATE_XP.toString())); i++;
            Config.rateDrop = Short.parseShort(properties.getProperty(Params.RATE_DROP.toString())); i++;
            Config.rateDropRolls = Integer.parseInt(properties.getProperty(Params.RATE_DROP_ROLLS.toString())); i++;
            Config.rateProspectThreshold = Double.parseDouble(properties.getProperty(Params.RATE_PROSPECT_THRESHOLD.toString())); i++;
            Config.rateHonor = Short.parseShort(properties.getProperty(Params.RATE_HONOR.toString())); i++;
            Config.rateKamas = Short.parseShort(properties.getProperty(Params.RATE_KAMAS.toString())); i++;
            Config.rateJob = Short.parseShort(properties.getProperty(Params.RATE_JOB.toString())); i++;
            Config.rateFm = Short.parseShort(properties.getProperty(Params.RATE_FM.toString())); i++;
            Config.gatherBaseDuration = Integer.parseInt(properties.getProperty(Params.GATHER_BASE_DURATION.toString())); i++;
            Config.gatherQuantityMultiplier = Double.parseDouble(properties.getProperty(Params.GATHER_QUANTITY_MULTIPLIER.toString())); i++;
            Config.ahbotPriceRate = Double.parseDouble(properties.getProperty(Params.AHBOT_PRICE_RATE.toString())); i++;
            Config.ahbotRestockPriceIncrease = Double.parseDouble(properties.getProperty(Params.AHBOT_RESTOCK_PRICE_INCREASE.toString())); i++;
            Config.ahbotStackChanceSingle = Double.parseDouble(properties.getProperty(Params.AHBOT_STACK_CHANCE_SINGLE.toString())); i++;
            Config.ahbotStackChanceTen = Double.parseDouble(properties.getProperty(Params.AHBOT_STACK_CHANCE_TEN.toString())); i++;
            Config.ahbotStackChanceHundred = Double.parseDouble(properties.getProperty(Params.AHBOT_STACK_CHANCE_HUNDRED.toString())); i++;
            Config.ahbotStackSoftCapSingle = Integer.parseInt(properties.getProperty(Params.AHBOT_STACK_SOFT_CAP_SINGLE.toString())); i++;
            Config.ahbotStackSoftCapTen = Integer.parseInt(properties.getProperty(Params.AHBOT_STACK_SOFT_CAP_TEN.toString())); i++;
            Config.ahbotStackSoftCapHundred = Integer.parseInt(properties.getProperty(Params.AHBOT_STACK_SOFT_CAP_HUNDRED.toString())); i++;
            Config.ahbotStackHardCapSingle = Integer.parseInt(properties.getProperty(Params.AHBOT_STACK_HARD_CAP_SINGLE.toString())); i++;
            Config.ahbotStackHardCapTen = Integer.parseInt(properties.getProperty(Params.AHBOT_STACK_HARD_CAP_TEN.toString())); i++;
            Config.ahbotStackHardCapHundred = Integer.parseInt(properties.getProperty(Params.AHBOT_STACK_HARD_CAP_HUNDRED.toString())); i++;
            Config.ahbotBuyBackPointsSingle = Integer.parseInt(properties.getProperty(Params.AHBOT_BUYBACK_POINTS_SINGLE.toString())); i++;
            Config.ahbotBuyBackPointsTen = Integer.parseInt(properties.getProperty(Params.AHBOT_BUYBACK_POINTS_TEN.toString())); i++;
            Config.ahbotBuyBackPointsHundred = Integer.parseInt(properties.getProperty(Params.AHBOT_BUYBACK_POINTS_HUNDRED.toString())); i++;
            Config.auctionHousesShared = Boolean.parseBoolean(properties.getProperty(Params.AUCTION_HOUSES_SHARED.toString(), "false")); i++;
            Config.startMessage = properties.getProperty(Params.START_MESSAGE.toString()); i++;
            Config.startLevel = Integer.parseInt(properties.getProperty(Params.START_LEVEL.toString())); i++;
            Config.startKamas = Integer.parseInt(properties.getProperty(Params.START_KAMAS.toString())); i++;
            Config.startMap = Integer.parseInt(properties.getProperty(Params.START_MAP.toString())); i++;
            Config.startCell = Integer.parseInt(properties.getProperty(Params.START_CELL.toString())); i++;
            Config.limitByIp = Integer.parseInt(properties.getProperty(Params.LIMIT_BY_IP.toString())); i++;
            Config.subscription = Boolean.parseBoolean(properties.getProperty(Params.SUBSCRIPTION.toString())); i++;
            Config.autoReboot = Boolean.parseBoolean(properties.getProperty(Params.AUTO_REBOOT.toString())); i++;
            Config.autoRebootDays = parseAutoRebootDays(properties.getProperty(Params.AUTO_REBOOT_DAYS.toString())); i++;
            Config.resetLimit = Boolean.parseBoolean(properties.getProperty(Params.RESET_LIMIT.toString())); i++;
            Config.maxPets = Boolean.parseBoolean(properties.getProperty(Params.MAX_PETS.toString())); i++;
            Config.allZaap = Boolean.parseBoolean(properties.getProperty(Params.ALL_ZAAP.toString())); i++;
            Config.allEmotes = Boolean.parseBoolean(properties.getProperty(Params.ALL_EMOTES.toString())); i++;
            Config.allowMulePvp = Boolean.parseBoolean(properties.getProperty(Params.ALLOW_MULE_PVP.toString())); i++;
            Constant.TIME_BY_TURN = Integer.parseInt(properties.getProperty(Params.TIME_BY_TURN.toString())) * 1000; i++;
            Config.modeChristmas = Boolean.parseBoolean(properties.getProperty(Params.MODE_CHRISTMAS.toString())); i++;
            Config.modeHalloween = Boolean.parseBoolean(properties.getProperty(Params.MODE_HALLOWEEN.toString())); i++;
            Config.modeHeroic = Boolean.parseBoolean(properties.getProperty(Params.MODE_HEROIC.toString())); i++;
            Config.modeTileman = Boolean.parseBoolean(properties.getProperty(Params.MODE_TILEMAN.toString())); i++;
            Config.modeEvent = Boolean.parseBoolean(properties.getProperty(Params.MODE_EVENT.toString())); i++;
            Config.timeBetweenEvent = Integer.parseInt(properties.getProperty(Params.TIME_BETWEEN_EVENT.toString())); i++;
            Config.zoneXpBonusEnabled = Boolean.parseBoolean(properties.getProperty(Params.ZONE_BONUS_ENABLED.toString())); i++;
            Config.zoneXpBonusCount = Integer.parseInt(properties.getProperty(Params.ZONE_BONUS_COUNT.toString())); i++;
            Config.zoneXpBonusMinMultiplier = Double.parseDouble(properties.getProperty(Params.ZONE_BONUS_MIN_MULTIPLIER.toString())); i++;
            Config.zoneXpBonusMaxMultiplier = Double.parseDouble(properties.getProperty(Params.ZONE_BONUS_MAX_MULTIPLIER.toString())); i++;
            Config.zoneXpBonusRotationMinutes = Integer.parseInt(properties.getProperty(Params.ZONE_BONUS_ROTATION_MINUTES.toString())); i++;
            String whitelistRaw = properties.getProperty(Params.ZONE_BONUS_SUBAREA_WHITELIST.toString(), ""); i++;
            Config.zoneXpBonusWhitelist = parseZoneBonusWhitelist(whitelistRaw); i++;
            Config.botEnabled = Boolean.parseBoolean(properties.getProperty(Params.BOT_ENABLED.toString(), "false")); i++;
        } catch(Exception e) {
            Main.logger.error(" > Config : not found or invalid parameters! (line " + i + ")");
            verify(name);
            return;
        }

        Main.logger.info(" > Config : config loaded with success !");
    }

    private static Set<Integer> parseZoneBonusWhitelist(String raw) {
        if (raw == null) {
            return Collections.emptySet();
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Integer> ids = new HashSet<>();
        String[] parts = trimmed.split("[;,\\s]+");
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            try {
                ids.add(Integer.parseInt(part));
            } catch (NumberFormatException e) {
                Main.logger.warn(" > Config : ignoring invalid sub-area id '{}' in zone bonus whitelist", part);
            }
        }
        if (ids.isEmpty()) {
            return Collections.emptySet();
        }
        return Collections.unmodifiableSet(ids);
    }

    private static Set<DayOfWeek> parseAutoRebootDays(String raw) {
        if (raw == null) {
            return ALL_DAYS;
        }

        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return ALL_DAYS;
        }

        EnumSet<DayOfWeek> allowed = EnumSet.noneOf(DayOfWeek.class);
        String[] parts = trimmed.split("[;,\\s]+");
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            try {
                allowed.add(DayOfWeek.valueOf(part.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                Main.logger.warn(" > Config : ignoring invalid day '{}' in auto reboot schedule", part);
            }
        }

        if (allowed.isEmpty()) {
            return ALL_DAYS;
        }

        return Collections.unmodifiableSet(allowed);
    }

    private static void create(String name) {
        Main.logger.info(" > Config : the configuration file don't exist !");
        BufferedWriter config;

        try {
            config = new BufferedWriter(new FileWriter(name, true));
        } catch (IOException e) {
            Main.logger.error(" > Config : can't create file " + name + " !");
            verify(name);
            return;
        }

        Main.logger.info(" > Config : the configuration file was created with successful !");
        write(name, config);
    }

    private static void write(String name, BufferedWriter config) {
        if(config == null) {
            Main.logger.error(" > Config : config is null !");
            verify(name);
            return;
        }

        StringBuilder sb = new StringBuilder();

        sb
                .append("# StarLoco - Game. By Locos.")
                .append("#Auto-Generated Config File\n")
                .append("\n")
                .append("#System\n")
                .append(Params.EXCHANGE_IP).append(" 127.0.0.1\n")
                .append(Params.EXCHANGE_PORT).append(" 666\n")
                .append(Params.EXCHANGE_KEY).append(" ChangeMeYn2kjibddFAWtnPJ2AFlL8WXmohJMCvigQggaEypa5E=\n")
                .append(Params.ENCRYPTION).append(" false\n")
                .append(Params.DEBUG).append(" true\n")
                .append(Params.LOGS).append(" true\n")
                .append("\n")
                .append("#Login database\n")
                .append(Params.LOGIN_DB_HOST).append(" 127.0.0.1\n")
                .append(Params.LOGIN_DB_PORT).append(" 3306\n")
                .append(Params.LOGIN_DB_USER).append(" root\n")
                .append(Params.LOGIN_DB_PASS).append(" \n")
                .append(Params.LOGIN_DB_NAME).append(" starloco_login\n")
                .append("#Game database\n")
                .append(Params.GAME_DB_HOST).append(" 127.0.0.1\n")
                .append(Params.GAME_DB_PORT).append(" 3306\n")
                .append(Params.GAME_DB_USER).append(" root\n")
                .append(Params.GAME_DB_PASS).append(" \n")
                .append(Params.GAME_DB_NAME).append(" starloco_game\n")
                .append("\n")
                .append("#Game server\n")
                .append(Params.GAME_IP).append(" 127.0.0.1\n")
                .append(Params.GAME_PORT).append(" 5555\n")
                .append(Params.GAME_SERVER_ID).append(" 601\n")
                .append(Params.GAME_SERVER_KEY).append(" eratz\n")
                .append(Params.VERSION).append(" 1.39.9e\n")
                .append(Params.RATE_XP).append(" 1\n")
                .append(Params.RATE_DROP).append(" 1\n")
                .append(Params.RATE_DROP_ROLLS).append(" 1\n")
                .append(Params.RATE_PROSPECT_THRESHOLD).append(" 1\n")
                .append(Params.RATE_HONOR).append(" 1\n")
                .append(Params.RATE_KAMAS).append(" 1\n")
                .append(Params.RATE_JOB).append(" 1\n")
                .append(Params.RATE_FM).append(" 1\n")
                .append(Params.GATHER_BASE_DURATION).append(" 12000\n")
                .append(Params.GATHER_QUANTITY_MULTIPLIER).append(" 1\n")
                .append(Params.AHBOT_PRICE_RATE).append(" 1.0\n")
                .append(Params.AHBOT_RESTOCK_PRICE_INCREASE).append(" 0.05\n")
                .append(Params.AHBOT_STACK_CHANCE_SINGLE).append(" 1.0\n")
                .append(Params.AHBOT_STACK_CHANCE_TEN).append(" 1.0\n")
                .append(Params.AHBOT_STACK_CHANCE_HUNDRED).append(" 1.0\n")
                .append(Params.AHBOT_STACK_SOFT_CAP_SINGLE).append(" 5\n")
                .append(Params.AHBOT_STACK_SOFT_CAP_TEN).append(" 5\n")
                .append(Params.AHBOT_STACK_SOFT_CAP_HUNDRED).append(" 5\n")
                .append(Params.AHBOT_STACK_HARD_CAP_SINGLE).append(" 10\n")
                .append(Params.AHBOT_STACK_HARD_CAP_TEN).append(" 10\n")
                .append(Params.AHBOT_STACK_HARD_CAP_HUNDRED).append(" 10\n")
                .append(Params.AHBOT_BUYBACK_POINTS_SINGLE).append(" 1\n")
                .append(Params.AHBOT_BUYBACK_POINTS_TEN).append(" 1\n")
                .append(Params.AHBOT_BUYBACK_POINTS_HUNDRED).append(" 1\n")
                .append(Params.AUCTION_HOUSES_SHARED).append(" false\n")
                .append(Params.START_MESSAGE).append(" \n")
                .append(Params.START_LEVEL).append(" 1\n")
                .append(Params.START_KAMAS).append(" 0\n")
                .append(Params.START_MAP).append(" -1\n")
                .append(Params.START_CELL).append(" -1\n")
                .append(Params.LIMIT_BY_IP).append(" 8\n")
                .append(Params.SUBSCRIPTION).append(" false\n")
                .append(Params.AUTO_REBOOT).append(" false\n")
                .append(Params.AUTO_REBOOT_DAYS).append(" MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY,SUNDAY\n")
                .append(Params.RESET_LIMIT).append(" true\n")
                .append(Params.MAX_PETS).append(" false\n")
                .append(Params.ALL_ZAAP).append(" false\n")
                .append(Params.ALL_EMOTES).append(" false\n")
                .append(Params.ALLOW_MULE_PVP).append(" false\n")
                .append(Params.TIME_BY_TURN).append(" 30\n")
                .append(Params.MODE_CHRISTMAS).append(" false\n")
                .append(Params.MODE_HALLOWEEN).append(" false\n")
                .append(Params.MODE_HEROIC).append(" false\n")
                .append(Params.MODE_TILEMAN).append(" false\n")
                .append(Params.MODE_EVENT).append(" false\n")
                .append(Params.TIME_BETWEEN_EVENT).append(" 60\n")
                .append(Params.ZONE_BONUS_ENABLED).append(" true\n")
                .append(Params.ZONE_BONUS_COUNT).append(" 3\n")
                .append(Params.ZONE_BONUS_MIN_MULTIPLIER).append(" 1.25\n")
                .append(Params.ZONE_BONUS_MAX_MULTIPLIER).append(" 1.75\n")
                .append(Params.ZONE_BONUS_ROTATION_MINUTES).append(" 90\n")
                .append(Params.ZONE_BONUS_SUBAREA_WHITELIST).append(" \n")
                .append(Params.BOT_ENABLED).append(" false\n");

        try {
            config.write(sb.toString());
            config.flush();
            config.close();
        } catch (IOException e) {
            Main.logger.error(" > Config : error on writing !");
            verify(name);
            return;
        }

        waiting(name);
    }

    private static void waiting(String name) {
        for(int i = 0; i < 10; i++) {
            Main.logger.info(" > Config : please, set the config properties, reloading into " + (10 - i) + "s.");
            try { Thread.sleep(1000);
            } catch (InterruptedException e) { e.printStackTrace(); }
        }
        verify(name);
    }

    public static boolean isVersionGreaterThan(String version) {
        return Config.version.compareTo(version) >= 0;
    }

    private enum Params {
        EXCHANGE_IP("system.server.exchange.ip"),
        EXCHANGE_PORT("system.server.exchange.port"),
        EXCHANGE_KEY("system.server.exchange.key"),
        GAME_IP("system.server.game.ip"),
        GAME_PORT("system.server.game.port"),
        GAME_SERVER_ID("system.server.game.id"),
        GAME_SERVER_KEY("system.server.game.key"),
        VERSION("system.server.game.version"),
        RATE_XP("system.server.game.rate.xp"),
        RATE_DROP("system.server.game.rate.drop"),
        RATE_DROP_ROLLS("system.server.game.rate.dropRolls"),
        RATE_PROSPECT_THRESHOLD("system.server.game.rate.dropThreshold"),
        RATE_HONOR("system.server.game.rate.honor"),
        RATE_JOB("system.server.game.rate.job"),
        RATE_KAMAS("system.server.game.rate.kamas"),
        RATE_FM("system.server.game.rate.fm"),
        GATHER_BASE_DURATION("system.server.game.gather.baseDuration"),
        GATHER_QUANTITY_MULTIPLIER("system.server.game.gather.quantityMultiplier"),
        AHBOT_PRICE_RATE("system.server.game.ahbot.priceRate"),
        AHBOT_RESTOCK_PRICE_INCREASE("system.server.game.ahbot.restockPriceIncrease"),
        AHBOT_STACK_CHANCE_SINGLE("system.server.game.ahbot.stackChance.single"),
        AHBOT_STACK_CHANCE_TEN("system.server.game.ahbot.stackChance.ten"),
        AHBOT_STACK_CHANCE_HUNDRED("system.server.game.ahbot.stackChance.hundred"),
        AHBOT_STACK_SOFT_CAP_SINGLE("system.server.game.ahbot.stackCap.soft.single"),
        AHBOT_STACK_SOFT_CAP_TEN("system.server.game.ahbot.stackCap.soft.ten"),
        AHBOT_STACK_SOFT_CAP_HUNDRED("system.server.game.ahbot.stackCap.soft.hundred"),
        AHBOT_STACK_HARD_CAP_SINGLE("system.server.game.ahbot.stackCap.hard.single"),
        AHBOT_STACK_HARD_CAP_TEN("system.server.game.ahbot.stackCap.hard.ten"),
        AHBOT_STACK_HARD_CAP_HUNDRED("system.server.game.ahbot.stackCap.hard.hundred"),
        AHBOT_BUYBACK_POINTS_SINGLE("system.server.game.ahbot.buyBackPoints.single"),
        AHBOT_BUYBACK_POINTS_TEN("system.server.game.ahbot.buyBackPoints.ten"),
        AHBOT_BUYBACK_POINTS_HUNDRED("system.server.game.ahbot.buyBackPoints.hundred"),
        AUCTION_HOUSES_SHARED("system.server.game.auction.shared"),
        START_MESSAGE("system.server.game.start.message"),
        START_KAMAS("system.server.game.start.kamas"),
        START_LEVEL("system.server.game.start.level"),
        START_MAP("system.server.game.start.map"),
        START_CELL("system.server.game.start.cell"),
        LIMIT_BY_IP("system.server.game.limitByIp"),
        ENCRYPTION("system.server.encyption"),
        DEBUG("system.server.debug"),
        LOGS("system.server.logs"),
        SUBSCRIPTION("system.server.game.subscription"),
        AUTO_REBOOT("system.server.game.autoReboot"),
        AUTO_REBOOT_DAYS("system.server.game.autoRebootDays"),
        RESET_LIMIT("system.server.game.resetLimit"),
        MAX_PETS("system.server.game.maxPets"),
        ALL_ZAAP("system.server.game.allZaap"),
        ALL_EMOTES("system.server.game.allEmotes"),
        ALLOW_MULE_PVP("system.server.game.allowMulePvp"),
        TIME_BY_TURN("system.server.game.timeByTurn"),
        MODE_CHRISTMAS("system.server.game.mode.christmas"),
        MODE_HALLOWEEN("system.server.game.mode.halloween"),
        MODE_HEROIC("system.server.game.mode.heroic"),
        MODE_TILEMAN("system.server.game.mode.tileman"),
        MODE_EVENT("system.server.game.mode.event"),
        TIME_BETWEEN_EVENT("system.server.game.timeBetweenEvent"),
        ZONE_BONUS_ENABLED("system.server.game.zoneBonus.enabled"),
        ZONE_BONUS_COUNT("system.server.game.zoneBonus.count"),
        ZONE_BONUS_MIN_MULTIPLIER("system.server.game.zoneBonus.minMultiplier"),
        ZONE_BONUS_MAX_MULTIPLIER("system.server.game.zoneBonus.maxMultiplier"),
        ZONE_BONUS_ROTATION_MINUTES("system.server.game.zoneBonus.rotationMinutes"),
        ZONE_BONUS_SUBAREA_WHITELIST("system.server.game.zoneBonus.subAreaWhitelist"),
        BOT_ENABLED("system.server.bot.enabled"),
        GAME_DB_HOST("database.game.host"),
        GAME_DB_PORT("database.game.port"),
        GAME_DB_USER("database.game.user"),
        GAME_DB_PASS("database.game.pass"),
        GAME_DB_NAME("database.game.name"),
        LOGIN_DB_HOST("database.login.host"),
        LOGIN_DB_PORT("database.login.port"),
        LOGIN_DB_USER("database.login.user"),
        LOGIN_DB_PASS("database.login.pass"),
        LOGIN_DB_NAME("database.login.name");

        private final String params;

        Params(String params){
            this.params = params;
        }

        public String toString(){
            return params;
        }
    }
}