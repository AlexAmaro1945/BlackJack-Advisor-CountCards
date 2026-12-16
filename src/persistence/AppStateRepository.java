package persistence;

import model.BetCheck;
import model.BetComparison;
import model.HandLogEntry;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Properties;

public class AppStateRepository {

    /*
     * O ficheiro fica na pasta do utilizador (~/.blackjack-advisor/), e não na
     * pasta de onde a app é lançada: assim as regras e a banca aparecem sempre,
     * quer se corra pelo IntelliJ, por um .jar ou pela linha de comandos.
     *
     * O ficheiro antigo (blackjack-advisor-session.properties na pasta atual)
     * é lido uma vez, se ainda não existir o novo.
     */
    private static final Path DIRECTORY = Path.of(System.getProperty("user.home"), ".blackjack-advisor");
    private static final Path FILE = DIRECTORY.resolve("session.properties");
    private static final Path LEGACY_FILE = Path.of("blackjack-advisor-session.properties");

    public static Path getFile() {
        return FILE;
    }

    public void save(AppState state) {
        try {
            writeAtomically(toProperties(state), FILE, "Blackjack Advisor session state");
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    static Properties toProperties(AppState state) {
        Properties p = new Properties();

        put(p, "calculationMode", state.getCalculationMode());

        p.setProperty("runningCount", String.valueOf(state.getRunningCount()));
        p.setProperty("manualDecksRemaining", String.valueOf(state.getManualDecksRemaining()));

        p.setProperty("totalDecks", String.valueOf(state.getTotalDecks()));
        p.setProperty("dealerHitsSoft17", String.valueOf(state.isDealerHitsSoft17()));
        p.setProperty("surrenderAllowed", String.valueOf(state.isSurrenderAllowed()));
        p.setProperty("doubleAfterSplitAllowed", String.valueOf(state.isDoubleAfterSplitAllowed()));
        put(p, "holeCardRule", state.getHoleCardRule());
        p.setProperty("blackjackPayout", String.valueOf(state.getBlackjackPayout()));
        put(p, "doubleRule", state.getDoubleRule());
        p.setProperty("maxSplitHands", String.valueOf(state.getMaxSplitHands()));
        p.setProperty("resplitAcesAllowed", String.valueOf(state.isResplitAcesAllowed()));
        p.setProperty("hitSplitAcesAllowed", String.valueOf(state.isHitSplitAcesAllowed()));
        p.setProperty("surrenderVsAceAllowed", String.valueOf(state.isSurrenderVsAceAllowed()));
        p.setProperty("insuranceAllowed", String.valueOf(state.isInsuranceAllowed()));

        put(p, "currentPlayerHandInput", state.getCurrentPlayerHandInput());
        put(p, "currentDealerCardInput", state.getCurrentDealerCardInput());
        put(p, "knownCards", state.getKnownCards());
        p.setProperty("cashOutEnabled", String.valueOf(state.isCashOutEnabled()));

        p.setProperty("configInitialBankroll", String.valueOf(state.getConfigInitialBankroll()));
        p.setProperty("configCurrentBankroll", String.valueOf(state.getConfigCurrentBankroll()));
        p.setProperty("configMinBet", String.valueOf(state.getConfigMinBet()));
        p.setProperty("configMaxBet", String.valueOf(state.getConfigMaxBet()));
        p.setProperty("configChipStep", String.valueOf(state.getConfigChipStep()));
        p.setProperty("configMinEdgeToPlay", String.valueOf(state.getConfigMinEdgeToPlay()));
        p.setProperty("configMaxBetPercentOfBankroll", String.valueOf(state.getConfigMaxBetPercentOfBankroll()));
        put(p, "configBettingMethod", state.getConfigBettingMethod());
        p.setProperty("configOwnMinBet", String.valueOf(state.getConfigOwnMinBet()));
        p.setProperty("configOwnMaxBet", String.valueOf(state.getConfigOwnMaxBet()));

        p.setProperty("statsInitialBankroll", String.valueOf(state.getStatsInitialBankroll()));
        p.setProperty("statsCurrentBankroll", String.valueOf(state.getStatsCurrentBankroll()));
        p.setProperty("roundsResolved", String.valueOf(state.getRoundsResolved()));
        p.setProperty("handsResolved", String.valueOf(state.getHandsResolved()));
        p.setProperty("wins", String.valueOf(state.getWins()));
        p.setProperty("losses", String.valueOf(state.getLosses()));
        p.setProperty("pushes", String.valueOf(state.getPushes()));
        p.setProperty("blackjacks", String.valueOf(state.getBlackjacks()));
        p.setProperty("doubleWins", String.valueOf(state.getDoubleWins()));
        p.setProperty("doubleLosses", String.valueOf(state.getDoubleLosses()));
        p.setProperty("doublePushes", String.valueOf(state.getDoublePushes()));
        p.setProperty("splitRounds", String.valueOf(state.getSplitRounds()));

        put(p, "activeProfileId", state.getActiveProfileId());
        BetComparison comparison = state.getBetComparison();
        putSide(p, "method.", comparison.getMethod());
        putSide(p, "deviation.", comparison.getDeviation());
        for (BetCheck check : BetCheck.values()) {
            p.setProperty("check." + check.name(), String.valueOf(comparison.getCount(check)));
        }
        p.setProperty("alwaysMethodProfit", String.valueOf(comparison.getAlwaysMethodProfit()));

        BetComparison.Insurance insurance = comparison.getInsurance();
        p.setProperty("insurance.good", String.valueOf(insurance.getGood()));
        p.setProperty("insurance.bad", String.valueOf(insurance.getBad()));
        p.setProperty("insurance.missed", String.valueOf(insurance.getMissed()));
        p.setProperty("insurance.profit", String.valueOf(insurance.getProfit()));

        List<HandLogEntry> hands = state.getHandLog();
        p.setProperty("hand.count", String.valueOf(hands.size()));
        for (int i = 0; i < hands.size(); i++) {
            p.setProperty("hand." + i, hands.get(i).toLine());
        }
        return p;
    }

    /*
     * Escreve para um ficheiro temporário e só depois substitui:
     * se a app morrer a meio da escrita, o ficheiro anterior fica intacto.
     */
    static void writeAtomically(Properties p, Path file, String comment) throws IOException {
        Files.createDirectories(file.getParent());
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try (OutputStream out = Files.newOutputStream(tmp)) {
            p.store(out, comment);
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicNotSupported) {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
    public AppState load() {
        Path source = Files.exists(FILE) ? FILE : (Files.exists(LEGACY_FILE) ? LEGACY_FILE : null);
        if (source == null) {
            return null;
        }

        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(source)) {
            p.load(in);
        } catch (IOException e) {
            e.printStackTrace();
            return null;
        }
        return fromProperties(p);
    }

    static AppState fromProperties(Properties p) {
        AppState state = new AppState();

        state.setCalculationMode(p.getProperty("calculationMode", ""));

        state.setRunningCount(readInt(p, "runningCount", 0));
        state.setManualDecksRemaining(readDouble(p, "manualDecksRemaining", 6.0));

        state.setTotalDecks(readInt(p, "totalDecks", 6));
        state.setDealerHitsSoft17(readBoolean(p, "dealerHitsSoft17", false));
        state.setSurrenderAllowed(readBoolean(p, "surrenderAllowed", false));
        state.setDoubleAfterSplitAllowed(readBoolean(p, "doubleAfterSplitAllowed", true));
        state.setHoleCardRule(p.getProperty("holeCardRule", "PEEK"));
        state.setBlackjackPayout(readDouble(p, "blackjackPayout", 1.5));
        state.setDoubleRule(p.getProperty("doubleRule", "ANY_TWO"));
        state.setMaxSplitHands(readInt(p, "maxSplitHands", 4));
        state.setResplitAcesAllowed(readBoolean(p, "resplitAcesAllowed", false));
        state.setHitSplitAcesAllowed(readBoolean(p, "hitSplitAcesAllowed", false));
        state.setSurrenderVsAceAllowed(readBoolean(p, "surrenderVsAceAllowed", true));
        state.setInsuranceAllowed(readBoolean(p, "insuranceAllowed", true));

        state.setCurrentPlayerHandInput(p.getProperty("currentPlayerHandInput", ""));
        state.setCurrentDealerCardInput(p.getProperty("currentDealerCardInput", ""));
        state.setKnownCards(p.getProperty("knownCards", ""));
        state.setCashOutEnabled(readBoolean(p, "cashOutEnabled", false));

        state.setConfigInitialBankroll(readDouble(p, "configInitialBankroll", 50.0));
        state.setConfigCurrentBankroll(readDouble(p, "configCurrentBankroll", 50.0));
        state.setConfigMinBet(readDouble(p, "configMinBet", 1.0));
        state.setConfigMaxBet(readDouble(p, "configMaxBet", 2500.0));
        state.setConfigChipStep(readDouble(p, "configChipStep", 0.20));
        state.setConfigMinEdgeToPlay(readDouble(p, "configMinEdgeToPlay", 0.50));
        state.setConfigMaxBetPercentOfBankroll(readDouble(p, "configMaxBetPercentOfBankroll", 0.04));
        state.setConfigBettingMethod(p.getProperty("configBettingMethod", ""));
        state.setConfigOwnMinBet(readDouble(p, "configOwnMinBet", 0.0));
        state.setConfigOwnMaxBet(readDouble(p, "configOwnMaxBet", 0.0));

        state.setStatsInitialBankroll(readDouble(p, "statsInitialBankroll", 50.0));
        state.setStatsCurrentBankroll(readDouble(p, "statsCurrentBankroll", 50.0));
        state.setRoundsResolved(readInt(p, "roundsResolved", 0));
        state.setHandsResolved(readInt(p, "handsResolved", 0));
        state.setWins(readInt(p, "wins", 0));
        state.setLosses(readInt(p, "losses", 0));
        state.setPushes(readInt(p, "pushes", 0));
        state.setBlackjacks(readInt(p, "blackjacks", 0));
        state.setDoubleWins(readInt(p, "doubleWins", 0));
        state.setDoubleLosses(readInt(p, "doubleLosses", 0));
        state.setDoublePushes(readInt(p, "doublePushes", 0));
        state.setSplitRounds(readInt(p, "splitRounds", 0));

        state.setActiveProfileId(p.getProperty("activeProfileId", ""));

        int handCount = readInt(p, "hand.count", 0);
        for (int i = 0; i < handCount; i++) {
            try {
                state.getHandLog().add(HandLogEntry.fromLine(p.getProperty("hand." + i, "")));
            } catch (RuntimeException invalidLine) {
                // Uma linha estragada não impede de ler as outras
            }
        }

        if (p.containsKey("method.bets")) {
            BetComparison comparison = state.getBetComparison();
            readSide(p, "method.", comparison.getMethod());
            readSide(p, "deviation.", comparison.getDeviation());
            for (BetCheck check : BetCheck.values()) {
                comparison.setCount(check, readInt(p, "check." + check.name(), 0));
            }
            comparison.setAlwaysMethodProfit(readDouble(p, "alwaysMethodProfit", 0.0));
            comparison.getInsurance().restore(
                    readInt(p, "insurance.good", 0),
                    readInt(p, "insurance.bad", 0),
                    readInt(p, "insurance.missed", 0),
                    readDouble(p, "insurance.profit", 0.0));
        } else {
            convertOldComparison(p, state);
        }

        return state;
    }

    /*
     * Ficheiros de versões anteriores, que separavam as mãos pela indicação da
     * app (withSignal / withoutSignal) e não pelo que foi apostado.
     *
     * As jogadas que estão na lista classificam-se uma a uma. Das restantes só
     * há totais: as apostadas com indicação para apostar contam como segundo o
     * método, e as apostadas com indicação para esperar contam como desvio.
     */
    private static void convertOldComparison(Properties p, AppState state) {
        BetComparison comparison = state.getBetComparison();

        if (!p.containsKey("withSignal.rounds")) {
            // Primeira versão: só se podia registar com a aposta recomendada
            double profit = state.getStatsCurrentBankroll() - state.getStatsInitialBankroll();
            comparison.getMethod().restore(state.getRoundsResolved(),
                    state.getWins(), state.getLosses(), state.getPushes(), profit);
            comparison.setCount(BetCheck.FOLLOWED, state.getRoundsResolved());
            comparison.setAlwaysMethodProfit(profit);
            return;
        }

        comparison.setAlwaysMethodProfit(readDouble(p, "withSignal.theoreticalProfit", 0.0));
        convertOldGroup(p, "withSignal.", true, state.getHandLog(), comparison.getMethod(), comparison);
        convertOldGroup(p, "withoutSignal.", false, state.getHandLog(), comparison.getDeviation(), comparison);

        for (HandLogEntry hand : state.getHandLog()) {
            BetCheck check = hand.check();
            comparison.setCount(check, comparison.getCount(check) + 1);
            if (hand.stake() != null) {
                BetComparison.Side side = check == BetCheck.FOLLOWED ? comparison.getMethod() : comparison.getDeviation();
                side.restore(side.getBets() + 1,
                        side.getWins() + (hand.netProfit() > 0 ? 1 : 0),
                        side.getLosses() + (hand.netProfit() < 0 ? 1 : 0),
                        side.getPushes() + (hand.netProfit() == 0 ? 1 : 0),
                        side.getProfit() + hand.netProfit());
            }
        }
    }

    /*
     * Totais do grupo antigo que não estão na lista de jogadas.
     */
    private static void convertOldGroup(Properties p, String prefix, boolean signal, List<HandLogEntry> log,
                                        BetComparison.Side side, BetComparison comparison) {
        int rounds = readInt(p, prefix + "rounds", 0);
        int bets = readInt(p, prefix + "betRounds", 0);
        int wins = readInt(p, prefix + "wins", 0);
        int losses = readInt(p, prefix + "losses", 0);
        int pushes = readInt(p, prefix + "pushes", 0);
        double profit = readDouble(p, prefix + "realProfit", 0.0);

        for (HandLogEntry hand : log) {
            if (hand.signalToBet() == signal) {
                rounds--;
                wins -= hand.referenceProfit() > 0 ? 1 : 0;
                losses -= hand.referenceProfit() < 0 ? 1 : 0;
                pushes -= hand.referenceProfit() == 0 ? 1 : 0;
                if (hand.stake() != null) {
                    bets--;
                    profit -= hand.netProfit();
                }
            }
        }

        bets = Math.max(0, bets);
        int withoutBet = Math.max(0, rounds - bets);
        if (bets > 0) {
            side.restore(bets, Math.max(0, wins), Math.max(0, losses), Math.max(0, pushes), profit);
        }
        BetCheck betCheck = signal ? BetCheck.FOLLOWED : BetCheck.SHOULD_WAIT;
        BetCheck noBetCheck = signal ? BetCheck.SKIPPED : BetCheck.FOLLOWED;
        comparison.setCount(betCheck, comparison.getCount(betCheck) + bets);
        comparison.setCount(noBetCheck, comparison.getCount(noBetCheck) + withoutBet);
    }

    private static void putSide(Properties p, String prefix, BetComparison.Side side) {
        p.setProperty(prefix + "bets", String.valueOf(side.getBets()));
        p.setProperty(prefix + "wins", String.valueOf(side.getWins()));
        p.setProperty(prefix + "losses", String.valueOf(side.getLosses()));
        p.setProperty(prefix + "pushes", String.valueOf(side.getPushes()));
        p.setProperty(prefix + "profit", String.valueOf(side.getProfit()));
    }

    private static void readSide(Properties p, String prefix, BetComparison.Side side) {
        side.restore(
                readInt(p, prefix + "bets", 0),
                readInt(p, prefix + "wins", 0),
                readInt(p, prefix + "losses", 0),
                readInt(p, prefix + "pushes", 0),
                readDouble(p, prefix + "profit", 0.0));
    }

    private static void put(Properties p, String key, String value) {
        p.setProperty(key, value == null ? "" : value);
    }

    private static int readInt(Properties p, String key, int defaultValue) {
        try {
            return Integer.parseInt(p.getProperty(key, String.valueOf(defaultValue)));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static double readDouble(Properties p, String key, double defaultValue) {
        try {
            return Double.parseDouble(p.getProperty(key, String.valueOf(defaultValue)));
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static boolean readBoolean(Properties p, String key, boolean defaultValue) {
        try {
            return Boolean.parseBoolean(p.getProperty(key, String.valueOf(defaultValue)));
        } catch (Exception e) {
            return defaultValue;
        }
    }
}