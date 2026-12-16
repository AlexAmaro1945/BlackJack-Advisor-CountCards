package persistence;

import model.CasinoProfile;
import model.DoubleRule;
import model.HoleCardRule;
import model.Rules;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/*
 * Perfis de casino do utilizador, gravados em ~/.blackjack-advisor/profiles.properties
 * (ao lado do estado da sessão). Cada alteração é escrita logo em disco; se a
 * escrita falhar, a lista em memória fica como estava e o erro é devolvido a
 * quem chamou.
 */
public class CasinoProfileRepository {

    private static final Path FILE = AppStateRepository.getFile().resolveSibling("profiles.properties");

    private List<CasinoProfile> profiles;

    public CasinoProfileRepository() {
        profiles = load();
    }

    public List<CasinoProfile> getAll() {
        return List.copyOf(profiles);
    }

    public CasinoProfile findById(String id) {
        for (CasinoProfile profile : profiles) {
            if (profile.id().equals(id)) {
                return profile;
            }
        }
        return null;
    }

    public boolean isNameTaken(String name, String exceptId) {
        for (CasinoProfile profile : profiles) {
            if (profile.name().equalsIgnoreCase(name) && !profile.id().equals(exceptId)) {
                return true;
            }
        }
        return false;
    }

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    /*
     * Cria o perfil, ou substitui o que tem o mesmo id.
     */
    public void save(CasinoProfile profile) throws IOException {
        List<CasinoProfile> updated = new ArrayList<>(profiles);
        boolean replaced = false;
        for (int i = 0; i < updated.size(); i++) {
            if (updated.get(i).id().equals(profile.id())) {
                updated.set(i, profile);
                replaced = true;
            }
        }
        if (!replaced) {
            updated.add(profile);
        }
        updated.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        write(updated);
        profiles = updated;
    }

    public void delete(String id) throws IOException {
        List<CasinoProfile> updated = new ArrayList<>(profiles);
        updated.removeIf(profile -> profile.id().equals(id));
        write(updated);
        profiles = updated;
    }

    private static void write(List<CasinoProfile> list) throws IOException {
        Properties p = new Properties();
        p.setProperty("count", String.valueOf(list.size()));

        for (int i = 0; i < list.size(); i++) {
            CasinoProfile profile = list.get(i);
            Rules rules = profile.rules();
            String key = "profile." + i + ".";

            p.setProperty(key + "id", profile.id());
            p.setProperty(key + "name", profile.name());
            p.setProperty(key + "totalDecks", String.valueOf(rules.getNumberOfDecks()));
            p.setProperty(key + "dealerHitsSoft17", String.valueOf(rules.isDealerHitsSoft17()));
            p.setProperty(key + "doubleAfterSplitAllowed", String.valueOf(rules.isDoubleAfterSplitAllowed()));
            p.setProperty(key + "surrenderAllowed", String.valueOf(rules.isSurrenderAllowed()));
            p.setProperty(key + "surrenderVsAceAllowed", String.valueOf(rules.isSurrenderVsAceAllowed()));
            p.setProperty(key + "blackjackPayout", String.valueOf(rules.getBlackjackPayout()));
            p.setProperty(key + "holeCardRule", rules.getHoleCardRule().name());
            p.setProperty(key + "doubleRule", rules.getDoubleRule().name());
            p.setProperty(key + "maxSplitHands", String.valueOf(rules.getMaxSplitHands()));
            p.setProperty(key + "resplitAcesAllowed", String.valueOf(rules.isResplitAcesAllowed()));
            p.setProperty(key + "hitSplitAcesAllowed", String.valueOf(rules.isHitSplitAcesAllowed()));
            p.setProperty(key + "insuranceAllowed", String.valueOf(rules.isInsuranceAllowed()));
            p.setProperty(key + "minBet", String.valueOf(profile.minBet()));
            p.setProperty(key + "maxBet", String.valueOf(profile.maxBet()));
            p.setProperty(key + "chipStep", String.valueOf(profile.chipStep()));
            p.setProperty(key + "cashOutEnabled", String.valueOf(profile.cashOutEnabled()));
        }

        Files.createDirectories(FILE.getParent());
        // Ficheiro temporário primeiro: se a app morrer a meio, os perfis anteriores ficam intactos
        Path tmp = FILE.resolveSibling("profiles.properties.tmp");
        try (Writer out = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            p.store(out, "Blackjack Advisor casino profiles");
        }
        try {
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicNotSupported) {
            Files.move(tmp, FILE, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static List<CasinoProfile> load() {
        List<CasinoProfile> list = new ArrayList<>();
        if (!Files.exists(FILE)) {
            return list;
        }

        boolean damaged = false;
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(FILE, StandardCharsets.UTF_8)) {
            p.load(in);
            int count = Integer.parseInt(p.getProperty("count"));
            for (int i = 0; i < count; i++) {
                try {
                    list.add(read(p, "profile." + i + "."));
                } catch (RuntimeException invalidProfile) {
                    damaged = true;
                }
            }
        } catch (IOException | RuntimeException unreadable) {
            damaged = true;
        }

        if (damaged) {
            // Guarda uma cópia antes de a próxima gravação substituir o ficheiro
            try {
                Files.copy(FILE, FILE.resolveSibling("profiles.properties.bak"), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
        return list;
    }

    private static CasinoProfile read(Properties p, String key) {
        Rules rules = new Rules(
                Integer.parseInt(required(p, key + "totalDecks")),
                Boolean.parseBoolean(required(p, key + "dealerHitsSoft17")),
                Boolean.parseBoolean(required(p, key + "doubleAfterSplitAllowed")),
                Boolean.parseBoolean(required(p, key + "surrenderAllowed"))
        );
        rules.setSurrenderVsAceAllowed(Boolean.parseBoolean(required(p, key + "surrenderVsAceAllowed")));
        rules.setBlackjackPayout(Double.parseDouble(required(p, key + "blackjackPayout")));
        rules.setHoleCardRule(HoleCardRule.valueOf(required(p, key + "holeCardRule")));
        rules.setDoubleRule(DoubleRule.valueOf(required(p, key + "doubleRule")));
        rules.setMaxSplitHands(Integer.parseInt(required(p, key + "maxSplitHands")));
        rules.setResplitAcesAllowed(Boolean.parseBoolean(required(p, key + "resplitAcesAllowed")));
        rules.setHitSplitAcesAllowed(Boolean.parseBoolean(required(p, key + "hitSplitAcesAllowed")));
        // Os perfis criados antes de existir esta opção contavam com seguro
        rules.setInsuranceAllowed(Boolean.parseBoolean(p.getProperty(key + "insuranceAllowed", "true")));

        return new CasinoProfile(
                required(p, key + "id"),
                required(p, key + "name"),
                rules,
                Double.parseDouble(required(p, key + "minBet")),
                Double.parseDouble(required(p, key + "maxBet")),
                Double.parseDouble(required(p, key + "chipStep")),
                Boolean.parseBoolean(required(p, key + "cashOutEnabled"))
        );
    }

    private static String required(Properties p, String key) {
        String value = p.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("Falta " + key);
        }
        return value;
    }
}
