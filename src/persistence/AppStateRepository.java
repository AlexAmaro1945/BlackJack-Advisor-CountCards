package persistence;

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
        putGroup(p, "withSignal.", state.getBetComparison().getWithSignal());
        putGroup(p, "withoutSignal.", state.getBetComparison().getWithoutSignal());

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

        if (p.containsKey("withSignal.rounds")) {
            readGroup(p, "withSignal.", state.getBetComparison().getWithSignal());
            readGroup(p, "withoutSignal.", state.getBetComparison().getWithoutSignal());
        } else {
            // Ficheiro de uma versão anterior: só se podia registar com a aposta
            // recomendada, por isso tudo o que está guardado foi segundo as regras
            double profit = state.getStatsCurrentBankroll() - state.getStatsInitialBankroll();
            state.getBetComparison().getWithSignal().restore(
                    state.getRoundsResolved(), state.getRoundsResolved(),
                    state.getWins(), state.getLosses(), state.getPushes(),
                    profit, profit);
        }

        int handCount = readInt(p, "hand.count", 0);
        for (int i = 0; i < handCount; i++) {
            try {
                state.getHandLog().add(HandLogEntry.fromLine(p.getProperty("hand." + i, "")));
            } catch (RuntimeException invalidLine) {
                // Uma linha estragada não impede de ler as outras
            }
        }

        return state;
    }

    private static void putGroup(Properties p, String prefix, BetComparison.Group group) {
        p.setProperty(prefix + "rounds", String.valueOf(group.getRounds()));
        p.setProperty(prefix + "betRounds", String.valueOf(group.getBetRounds()));
        p.setProperty(prefix + "wins", String.valueOf(group.getWins()));
        p.setProperty(prefix + "losses", String.valueOf(group.getLosses()));
        p.setProperty(prefix + "pushes", String.valueOf(group.getPushes()));
        p.setProperty(prefix + "theoreticalProfit", String.valueOf(group.getTheoreticalProfit()));
        p.setProperty(prefix + "realProfit", String.valueOf(group.getRealProfit()));
    }

    private static void readGroup(Properties p, String prefix, BetComparison.Group group) {
        group.restore(
                readInt(p, prefix + "rounds", 0),
                readInt(p, prefix + "betRounds", 0),
                readInt(p, prefix + "wins", 0),
                readInt(p, prefix + "losses", 0),
                readInt(p, prefix + "pushes", 0),
                readDouble(p, prefix + "theoreticalProfit", 0.0),
                readDouble(p, prefix + "realProfit", 0.0));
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