package persistence;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;
import java.util.UUID;

/*
 * Histórico de bancas: um ficheiro por banca em ~/.blackjack-advisor/bancas/.
 * Um ficheiro que não se consiga ler é ignorado, mas nunca apagado.
 */
public class BankArchiveRepository {

    private static final Path DIRECTORY = AppStateRepository.getFile().resolveSibling("bancas");
    private static final String EXTENSION = ".properties";

    public static Path getDirectory() {
        return DIRECTORY;
    }

    /*
     * Da mais recente para a mais antiga.
     */
    public List<BankArchive> getAll() {
        List<BankArchive> archives = new ArrayList<>();
        if (!Files.isDirectory(DIRECTORY)) {
            return archives;
        }
        try (DirectoryStream<Path> files = Files.newDirectoryStream(DIRECTORY, "*" + EXTENSION)) {
            for (Path file : files) {
                try {
                    archives.add(read(file));
                } catch (IOException | RuntimeException unreadable) {
                    System.err.println("Banca ignorada (" + file + "): " + unreadable);
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
        archives.sort(Comparator.comparing(BankArchive::archivedAt).reversed());
        return archives;
    }

    public boolean isNameTaken(String name, String exceptId) {
        for (BankArchive archive : getAll()) {
            if (archive.name().equalsIgnoreCase(name) && !archive.id().equals(exceptId)) {
                return true;
            }
        }
        return false;
    }

    public void archive(String name, AppState state) throws IOException {
        save(new BankArchive(UUID.randomUUID().toString(), name, LocalDateTime.now(), state));
    }

    public void save(BankArchive archive) throws IOException {
        Properties p = AppStateRepository.toProperties(archive.state());
        p.setProperty("archive.name", archive.name());
        p.setProperty("archive.date", archive.archivedAt().toString());
        AppStateRepository.writeAtomically(p, fileOf(archive.id()), "Blackjack Advisor archived bankroll");
    }

    public void delete(String id) throws IOException {
        Files.deleteIfExists(fileOf(id));
    }

    private static Path fileOf(String id) {
        return DIRECTORY.resolve(id + EXTENSION);
    }

    private static BankArchive read(Path file) throws IOException {
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            p.load(in);
        }
        String fileName = file.getFileName().toString();
        return new BankArchive(
                fileName.substring(0, fileName.length() - EXTENSION.length()),
                p.getProperty("archive.name", "Banca sem nome"),
                LocalDateTime.parse(p.getProperty("archive.date")),
                AppStateRepository.fromProperties(p));
    }
}
