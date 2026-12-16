package model;

/*
 * Contexto simples da aplicação.
 *
 * Guarda as regras atuais da mesa.
 */
public class GameContext {

    private Rules rules;

    public GameContext() {
        /*
         * Regras default:
         * - 6 decks
         * - S17
         * - DAS permitido
         * - surrender desligado
         */
        this.rules = new Rules(6, false, true, false);
    }

    public GameContext(Rules rules) {
        this.rules = rules;
    }

    public Rules getRules() {
        return rules;
    }

    public void setRules(Rules rules) {
        this.rules = rules;
    }
}