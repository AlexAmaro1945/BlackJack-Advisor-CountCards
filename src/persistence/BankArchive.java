package persistence;

import java.time.LocalDateTime;

/*
 * Uma banca guardada no histórico: o estado completo da app no momento em que
 * foi arquivada (lucro, estatísticas, comparação, jogadas e regras).
 */
public record BankArchive(String id, String name, LocalDateTime archivedAt, AppState state) {

    public BankArchive withName(String newName) {
        return new BankArchive(id, newName, archivedAt, state);
    }
}
